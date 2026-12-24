package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.RealtimeClient
import com.echinese.core.data.api.RealtimeConnectionState
import com.echinese.core.data.api.RealtimeEvent
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 真实后端单路 SSE 客户端实现（GET /v1/events/stream，REQ-019）：
 *
 * - 使用 Ktor `prepareGet` + `ByteReadChannel.readUTF8Line()` 流式读取事件帧；
 * - 鉴权仅带 `Authorization: Bearer <token>` 与 `Accept: text/event-stream`；
 * - 指数退避重连（1s → 2s → 4s → … 上限 30s）；遇到 `401`/`403`、`SessionRevoked` 或 `disconnect()` 立即停止重连。
 */
class HttpRealtimeClient(
    private val config: ApiConfig,
    private val client: HttpClient,
    private val scope: CoroutineScope,
    private val baseReconnectDelayMs: Long = DEFAULT_BASE_RECONNECT_MS,
    private val maxReconnectDelayMs: Long = DEFAULT_MAX_RECONNECT_MS,
    private val delayFn: suspend (Long) -> Unit = { delay(it) },
) : RealtimeClient {

    constructor(
        config: ApiConfig,
        engine: HttpClientEngine,
        scope: CoroutineScope,
        baseReconnectDelayMs: Long = DEFAULT_BASE_RECONNECT_MS,
        maxReconnectDelayMs: Long = DEFAULT_MAX_RECONNECT_MS,
        delayFn: suspend (Long) -> Unit = { delay(it) },
    ) : this(
        config = config,
        client = sseApiClient(config, engine),
        scope = scope,
        baseReconnectDelayMs = baseReconnectDelayMs,
        maxReconnectDelayMs = maxReconnectDelayMs,
        delayFn = delayFn,
    )

    private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = EVENT_BUFFER_CAPACITY)
    private val _state = MutableStateFlow(RealtimeConnectionState.Disconnected)

    override val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()
    override val state: StateFlow<RealtimeConnectionState> = _state.asStateFlow()

    private var connectionJob: Job? = null
    private var activeToken: String? = null
    private var closed = false

    override fun connect(session: Session) {
        if (closed || !config.enabled) return
        val token = ApiAuth.bearerToken(session) ?: run {
            disconnect()
            return
        }
        val existing = connectionJob
        if (activeToken == token && existing != null && existing.isActive) return
        existing?.cancel()
        activeToken = token
        connectionJob = scope.launch { runLoop(session) }
    }

    override fun disconnect() {
        activeToken = null
        connectionJob?.cancel()
        connectionJob = null
        _state.value = RealtimeConnectionState.Disconnected
    }

    override fun close() {
        if (closed) return
        closed = true
        disconnect()
        client.close()
    }

    private suspend fun runLoop(session: Session) {
        var attempt = 0
        val endpoint = "${config.baseUrl.trimEnd('/')}/v1/events/stream"
        try {
            while (scope.isActive && !closed) {
                _state.value = RealtimeConnectionState.Connecting
                val outcome = try {
                    streamOnce(endpoint, session)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    StreamOutcome.Failed(retryAfterMs = null)
                }
                if (closed || !scope.isActive) break
                when (outcome) {
                    StreamOutcome.StopPermanently -> {
                        _state.value = RealtimeConnectionState.Disconnected
                        activeToken = null
                        return
                    }
                    is StreamOutcome.ReconnectRequested -> {
                        _state.value = RealtimeConnectionState.Disconnected
                        attempt = 0
                        val waitMs = outcome.retryMs
                            ?.coerceIn(0L, maxReconnectDelayMs)
                            ?: baseReconnectDelayMs
                        delayFn(waitMs)
                    }
                    is StreamOutcome.Failed -> {
                        _state.value = RealtimeConnectionState.Disconnected
                        if (outcome.wasConnected) attempt = 0
                        val backoff = computeRealtimeBackoffMs(attempt, baseReconnectDelayMs, maxReconnectDelayMs)
                        val waitMs = outcome.retryAfterMs
                            ?.coerceIn(0L, maxReconnectDelayMs)
                            ?.let { maxOf(it, backoff) }
                            ?: backoff
                        attempt++
                        delayFn(waitMs)
                    }
                }
            }
        } finally {
            _state.value = RealtimeConnectionState.Disconnected
        }
    }

    private suspend fun streamOnce(endpoint: String, session: Session): StreamOutcome {
        var wasConnected = false
        var stopPermanently = false
        var reconnectRequested = false
        var reconnectRetryMs: Long? = null
        var serverRetryAfterMs: Long? = null

        client.prepareGet(endpoint) {
            bearer(session)
            header(HttpHeaders.Accept, SSE_CONTENT_TYPE)
            header(HttpHeaders.CacheControl, "no-cache")
        }.execute { response ->
            val status = response.status.value
            if (status == HTTP_UNAUTHORIZED || status == HTTP_FORBIDDEN) {
                stopPermanently = true
                return@execute
            }
            if (!response.status.isSuccess()) {
                serverRetryAfterMs = parseRetryAfterMs(response.headers[HttpHeaders.RetryAfter])
                return@execute
            }

            val parser = SseParser()
            val channel = response.bodyAsChannel()
            while (scope.isActive && !closed) {
                val line = channel.readLine() ?: break
                val frame = parser.feedLine(line) ?: continue
                val event = frame.toRealtimeEvent() ?: continue
                when (event) {
                    RealtimeEvent.Connected -> {
                        wasConnected = true
                        _state.value = RealtimeConnectionState.Connected
                        _events.emit(event)
                    }
                    is RealtimeEvent.SessionRevoked -> {
                        _events.emit(event)
                        stopPermanently = true
                        return@execute
                    }
                    is RealtimeEvent.Reconnect -> {
                        reconnectRequested = true
                        reconnectRetryMs = event.retryMs ?: parser.lastRetryMs
                        _events.emit(event)
                    }
                    RealtimeEvent.ServerShutdown -> {
                        _events.emit(event)
                    }
                    is RealtimeEvent.Signal -> {
                        _events.emit(event)
                    }
                }
            }
            parser.finish()?.toRealtimeEvent()?.let { tail ->
                when (tail) {
                    RealtimeEvent.Connected -> {
                        wasConnected = true
                        _state.value = RealtimeConnectionState.Connected
                        _events.emit(tail)
                    }
                    is RealtimeEvent.SessionRevoked -> {
                        _events.emit(tail)
                        stopPermanently = true
                    }
                    is RealtimeEvent.Reconnect -> {
                        reconnectRequested = true
                        reconnectRetryMs = tail.retryMs ?: parser.lastRetryMs
                        _events.emit(tail)
                    }
                    else -> _events.emit(tail)
                }
            }
        }

        return when {
            stopPermanently -> StreamOutcome.StopPermanently
            reconnectRequested -> StreamOutcome.ReconnectRequested(reconnectRetryMs)
            else -> StreamOutcome.Failed(wasConnected = wasConnected, retryAfterMs = serverRetryAfterMs)
        }
    }

    private sealed interface StreamOutcome {
        data object StopPermanently : StreamOutcome
        data class ReconnectRequested(val retryMs: Long?) : StreamOutcome
        data class Failed(val wasConnected: Boolean = false, val retryAfterMs: Long? = null) : StreamOutcome
    }

    private companion object {
        const val SSE_CONTENT_TYPE = "text/event-stream"
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        const val EVENT_BUFFER_CAPACITY = 64
        const val DEFAULT_BASE_RECONNECT_MS = 1_000L
        const val DEFAULT_MAX_RECONNECT_MS = 30_000L
    }
}

/** 指数退避计算（1s → 2s → 4s → … 上限 30s）；独立纯函数方便单测。 */
internal fun computeRealtimeBackoffMs(
    attempt: Int,
    baseMs: Long = 1_000L,
    maxMs: Long = 30_000L,
): Long {
    val safeBase = baseMs.coerceAtLeast(0L)
    val safeMax = maxMs.coerceAtLeast(safeBase)
    val shift = attempt.coerceIn(0, 10)
    val scaled = safeBase * (1L shl shift)
    return scaled.coerceAtMost(safeMax)
}

/** 解析 `Retry-After` 头（整数秒 -> 毫秒）。 */
internal fun parseRetryAfterMs(header: String?): Long? {
    val seconds = header?.trim()?.toLongOrNull() ?: return null
    return if (seconds >= 0L) seconds * 1_000L else null
}

/** SSE 专用 HttpClient：建连保持 15s 超时，请求与 socket 读取无限超时，避免长连接被误掐断。 */
fun sseApiClient(config: ApiConfig, engine: HttpClientEngine): HttpClient = HttpClient(engine) {
    expectSuccess = false
    install(ContentNegotiation) {
        json(EJson)
    }
    install(HttpTimeout) {
        connectTimeoutMillis = API_TIMEOUT_MS
        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
        socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
    }
}

/** 壳层工厂函数：Ktor 类型留在 core:data 内部。 */
fun createRealtimeClient(config: ApiConfig, scope: CoroutineScope): RealtimeClient =
    HttpRealtimeClient(config, sseApiClient(config, defaultApiEngine()), scope)
