package com.echinese.core.data.net

import com.echinese.core.model.EJson
import io.ktor.client.call.save
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.URLBuilder
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Clock
import kotlin.time.TimeSource

/**
 * 单条脱敏网络请求诊断记录（REQ-026）：
 *
 * - 绝不包含 Authorization、Cookie、密码、验证码或任何请求/响应正文；
 * - [path] 仅保留路径与非敏感查询参数，用于单行 Logcat 输出与 App 内调试面板定位问题。
 */
data class NetLogEntry(
    val atMs: Long,
    val method: String,
    val path: String,
    val status: Int,
    val durationMs: Long,
    val errorCode: String? = null,
    val requestId: String? = null,
)

/**
 * 跨平台、线程安全的网络诊断环形缓冲与脱敏日志出口（REQ-026）。
 *
 * - 仅在内存中保留最近 [MAX_ENTRIES]（50）条请求，使用 [MutableStateFlow.update] 实现跨平台原子更新；
 * - [sink] 默认为 null（Release 零日志开销）；Android Debug 壳通过 `AndroidNetLog.install()` 注入
 *   `Log.i("EchineseNet", line)` 输出单行脱敏日志。
 */
object NetDiagnostics {
    const val MAX_ENTRIES: Int = 50
    private const val MAX_FIELD_LEN = 80
    private const val MAX_ERROR_BODY_BYTES = 16_384

    private val _entries = MutableStateFlow<List<NetLogEntry>>(emptyList())
    val entries: StateFlow<List<NetLogEntry>> = _entries.asStateFlow()

    private val _sink = MutableStateFlow<((String) -> Unit)?>(null)
    var sink: ((String) -> Unit)?
        get() = _sink.value
        set(value) {
            _sink.value = value
        }

    fun record(entry: NetLogEntry) {
        val clean = entry.copy(
            method = (cleanField(entry.method) ?: "REQ").uppercase(),
            path = sanitizePath(entry.path),
            durationMs = entry.durationMs.coerceAtLeast(0L),
            errorCode = entry.errorCode?.let { cleanField(it) },
            requestId = entry.requestId?.let { cleanField(it) },
        )
        _entries.update { current -> (current + clean).takeLast(MAX_ENTRIES) }
        _sink.value?.invoke(formatLine(clean))
    }

    fun clear() {
        _entries.value = emptyList()
    }

    /** 构造单行脱敏日志，例如：`POST /v1/exam/exams -> 403 (74ms) code=email_verification_required reqId=c535e483`。 */
    fun formatLine(entry: NetLogEntry): String = buildString {
        append(entry.method)
        append(' ')
        append(entry.path)
        append(" -> ")
        if (entry.status > 0) append(entry.status) else append("ERR")
        append(" (")
        append(entry.durationMs.coerceAtLeast(0L))
        append("ms)")
        entry.errorCode?.takeIf { it.isNotBlank() }?.let { code ->
            append(" code=")
            append(code)
        }
        entry.requestId?.takeIf { it.isNotBlank() }?.let { reqId ->
            append(" reqId=")
            append(reqId)
        }
    }

    /** 生成供调试面板「复制/分享诊断摘要」使用的多行脱敏文本（最新记录在前）。 */
    fun formatSummary(
        items: List<NetLogEntry> = _entries.value,
        header: String? = null,
    ): String = buildString {
        if (!header.isNullOrBlank()) {
            appendLine(header.trim())
        }
        if (items.isEmpty()) {
            append("(no network logs)")
        } else {
            items.asReversed().forEachIndexed { index, entry ->
                if (index > 0) appendLine()
                append(formatLine(entry))
            }
        }
    }

    /** 从 Ktor [URLBuilder] 提取并脱敏路径与非敏感查询参数。 */
    internal fun sanitizeUrl(url: URLBuilder): String = sanitizePath(url.buildString())

    /** 剥离完整 URL 的 scheme/host、fragment 及敏感 query 参数（token/code/otp/password/secret/key/auth/cookie/email/phone 等）。 */
    fun sanitizePath(raw: String): String {
        val trimmed = cleanInline(raw)
        if (trimmed.isEmpty()) return "/"
        val noFragment = trimmed.substringBefore('#')
        val withoutOrigin = stripOrigin(noFragment)
        val pathPart = withoutOrigin.substringBefore('?').ifBlank { "/" }
            .let { if (it.startsWith("/")) it else "/$it" }
        val queryPart = withoutOrigin.substringAfter('?', missingDelimiterValue = "")
        if (queryPart.isEmpty()) return pathPart
        val safeParams = queryPart.split('&').mapNotNull { pair ->
            if (pair.isBlank()) return@mapNotNull null
            val key = pair.substringBefore('=').trim()
            if (key.isEmpty() || isSensitiveParam(key)) return@mapNotNull null
            pair
        }
        return if (safeParams.isEmpty()) pathPart else "$pathPart?${safeParams.joinToString("&")}"
    }

    internal fun isSensitiveParam(name: String): Boolean {
        val normalized = name.lowercase().replace("_", "").replace("-", "")
        if (normalized.isEmpty()) return false
        return SENSITIVE_PARAM_TOKENS.any { token -> normalized.contains(token) }
    }

    internal fun extractProblemMeta(bodyText: String): ProblemMeta {
        if (bodyText.isBlank() || bodyText.length > MAX_ERROR_BODY_BYTES) return ProblemMeta()
        val obj = runCatching { EJson.parseToJsonElement(bodyText) as? JsonObject }.getOrNull() ?: return ProblemMeta()
        val code = (obj["code"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
        val reqId = (obj["requestId"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
            ?: (obj["request_id"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
        return ProblemMeta(code = code, requestId = reqId)
    }

    internal fun isJsonContentType(contentType: ContentType?): Boolean {
        if (contentType == null) return false
        val subtype = contentType.contentSubtype.lowercase()
        return subtype == "json" || subtype.endsWith("+json")
    }

    private fun stripOrigin(value: String): String {
        val schemeIdx = value.indexOf("://")
        if (schemeIdx < 0) return value
        val slashIdx = value.indexOf('/', startIndex = schemeIdx + 3)
        return if (slashIdx < 0) "/" else value.substring(slashIdx)
    }

    private fun cleanInline(raw: String): String =
        raw.replace('\r', ' ').replace('\n', ' ').trim()

    private fun cleanField(raw: String): String? =
        cleanInline(raw).take(MAX_FIELD_LEN).ifEmpty { null }

    internal data class ProblemMeta(
        val code: String? = null,
        val requestId: String? = null,
    )

    private val SENSITIVE_PARAM_TOKENS = listOf(
        "token",
        "auth",
        "cookie",
        "pass",
        "pwd",
        "secret",
        "otp",
        "code",
        "key",
        "sig",
        "session",
        "email",
        "phone",
        "credential",
        "jwt",
        "bearer",
        "claim",
    )
}

/**
 * 轻量 Ktor 诊断拦截器（REQ-026）：
 *
 * - 通过 `on(Send)` 统计耗时、状态码、响应头 `X-Request-Id`；
 * - 2xx / 流式响应完全不读取 body；仅当非 2xx 且为 JSON/Problem+JSON 时经 `call.save()` 缓存后提取顶层
 *   `code`/`requestId`，返回可重复读取的 `SavedHttpCall`，确保绝不破坏业务层的 `bodyAsText()` / `body()` 消费。
 */
internal val NetDiagnosticsPlugin = createClientPlugin("NetDiagnostics") {
    on(Send) { request ->
        val started = TimeSource.Monotonic.markNow()
        val method = request.method.value
        val cleanPath = NetDiagnostics.sanitizeUrl(request.url)
        try {
            val call = proceed(request)
            val response = call.response
            val durationMs = started.elapsedNow().inWholeMilliseconds.coerceAtLeast(0L)
            val status = response.status.value
            var reqId = response.headers[HEADER_REQUEST_ID] ?: response.headers[HEADER_CORRELATION_ID]
            var errorCode: String? = null
            val finalCall = if (!response.status.isSuccess() && NetDiagnostics.isJsonContentType(response.contentType())) {
                val saved = call.save()
                val text = runCatching { saved.response.bodyAsText() }.getOrDefault("")
                val meta = NetDiagnostics.extractProblemMeta(text)
                errorCode = meta.code
                if (reqId.isNullOrBlank()) reqId = meta.requestId
                saved
            } else {
                call
            }
            NetDiagnostics.record(
                NetLogEntry(
                    atMs = Clock.System.now().toEpochMilliseconds(),
                    method = method,
                    path = cleanPath,
                    status = status,
                    durationMs = durationMs,
                    errorCode = errorCode,
                    requestId = reqId,
                ),
            )
            finalCall
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val durationMs = started.elapsedNow().inWholeMilliseconds.coerceAtLeast(0L)
            NetDiagnostics.record(
                NetLogEntry(
                    atMs = Clock.System.now().toEpochMilliseconds(),
                    method = method,
                    path = cleanPath,
                    status = 0,
                    durationMs = durationMs,
                    errorCode = error::class.simpleName ?: "network_error",
                    requestId = null,
                ),
            )
            throw error
        }
    }
}

private const val HEADER_REQUEST_ID = "X-Request-Id"
private const val HEADER_CORRELATION_ID = "X-Correlation-Id"
