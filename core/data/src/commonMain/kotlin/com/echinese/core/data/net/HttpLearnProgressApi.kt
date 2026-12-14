package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.LearnProgressApi
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.content.PerfLog
import com.echinese.core.data.learn.LEARN_EVENT_BATCH_LIMIT
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import com.echinese.core.model.learn.LearnEvent
import com.echinese.core.model.learn.LearnEventResult
import com.echinese.core.model.learn.LearnEventType
import com.echinese.core.model.learn.LearnLessonProgress
import com.echinese.core.model.learn.LearnScorePoint
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Instant

/*
 * 后端学习记录接口（docs/sop/24 第 3.4 节）的 HTTP 实现。
 *
 * - 身份：从当前会话取 Cookie，与 HttpAuthApi 的带法完全一致；未登录 / 游客 / 没有 Cookie 直接抛
 *   [AuthException]（不请求服务端）。所有写请求带 Origin（后端 CSRF 校验）。
 * - 上报：POST /v1/learning/events/batch，一批 ≤100；请求体是后端信封（schemaVersion / eventType / payload），
 *   客户端模型 [LearnEvent] 在这里转换：
 *   lesson_started / lesson_completed = schemaVersion 1 + payload {}；
 *   activity_answered = schemaVersion 2 + payload {questionId, points[1..64], durationMs?}（不再发 outcome）。
 * - 200 返回 accepted / duplicates；409 / 422 解析 Problem Details 的 errors[].eventId 放进 rejected
 *   （与 accepted / duplicates 一样可以从队列删除）；401 / 网络错误抛异常，队列保留重试。
 * - 进度：GET /v1/learning/progress?courseId=，404 返回 null（课程不存在），时间由 ISO 转毫秒。
 *
 * 不打印 Cookie、事件内容或课程 id。
 */
class HttpLearnProgressApi(
    private val config: ApiConfig,
    private val session: () -> Session?,
    private val client: HttpClient,
    /** 调试包日志：被拒事件逐条记 eventId 与后端 code（release 壳传 [NoopPerfLog]）。 */
    private val perf: PerfLog = NoopPerfLog,
) : LearnProgressApi {

    /** 生产 / 单测都从引擎创建客户端；引擎负责传输（OkHttp / MockEngine）。 */
    constructor(
        config: ApiConfig,
        session: () -> Session?,
        engine: HttpClientEngine,
        perf: PerfLog = NoopPerfLog,
    ) : this(config, session, apiClient(config, engine), perf)

    /** P0-1 ②：关闭底层 HttpClient（AppGraph.close 调用）。 */
    override fun close() {
        client.close()
    }

    override suspend fun sendEvents(events: List<LearnEvent>): LearnEventResult {
        if (events.isEmpty()) return LearnEventResult()
        require(events.size <= LEARN_EVENT_BATCH_LIMIT) {
            "events batch must be <= $LEARN_EVENT_BATCH_LIMIT"
        }
        return transport {
            val cookie = requireSession()
            val response = client.post(endpoint(PATH_EVENTS)) {
                writeHeaders(cookie)
                setBody(LearnEventBatchRequestDto(events.map { it.toDto() }))
            }
            val text = response.bodyAsText()
            if (response.status.isSuccess()) {
                val payload = decode(text, LearnEventBatchResponseDto.serializer())
                LearnEventResult(accepted = payload.accepted, duplicates = payload.duplicates)
            } else {
                when (response.status.value) {
                    HTTP_UNAUTHORIZED -> throw AuthException(AuthError.Unauthenticated, problemCode(text))
                    HTTP_CONFLICT, HTTP_UNPROCESSABLE -> {
                        val rejections = problemRejections(text)
                        rejections.forEach { rejection ->
                            perf.log("learn upload rejected ${rejection.eventId} ${rejection.code ?: "unknown"}")
                        }
                        val rejected = rejections.map { it.eventId }.distinct()
                        if (rejected.isEmpty()) {
                            // 后端没给出可定位的坏事件：整批保留，下次重试（不因为解析失败丢数据）。
                            throw AuthException(AuthError.Server, problemCode(text))
                        }
                        LearnEventResult(rejected = rejected)
                    }
                    else -> throw AuthException(AuthError.Server, problemCode(text))
                }
            }
        }
    }

    override suspend fun progress(courseId: String): List<LearnLessonProgress>? = transport {
        val cookie = requireSession()
        val response = client.get(endpoint(PATH_PROGRESS)) {
            header(HttpHeaders.Cookie, cookie)
            parameter("courseId", courseId)
        }
        val text = response.bodyAsText()
        when {
            response.status.value == HTTP_NOT_FOUND -> null
            response.status.isSuccess() -> decode(text, LearnProgressResponseDto.serializer())
                .lessons
                .mapNotNull { it.toModel() }
            response.status.value == HTTP_UNAUTHORIZED ->
                throw AuthException(AuthError.Unauthenticated, problemCode(text))
            else -> throw AuthException(AuthError.Server, problemCode(text))
        }
    }

    /** 返回当前会话的 Cookie（「名=值」）；未登录 / 游客 / 没有 Cookie 时不请求服务端。 */
    private fun requireSession(): String {
        val stored = session() ?: throw AuthException(AuthError.Unauthenticated)
        if (stored.guest) throw AuthException(AuthError.Unauthenticated)
        return stored.accessToken?.takeIf { it.isNotBlank() }
            ?: throw AuthException(AuthError.Unauthenticated)
    }

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    /** 与 HttpAuthApi 一致：写请求带 Origin（为空表示本机不校验）。 */
    private fun HttpRequestBuilder.writeHeaders(cookie: String) {
        header(HttpHeaders.Cookie, cookie)
        if (method != HttpMethod.Get && config.origin.isNotBlank()) {
            header(HttpHeaders.Origin, config.origin)
        }
        contentType(ContentType.Application.Json)
    }

    private fun LearnEvent.toDto(): LearnEventWireDto = LearnEventWireDto(
        schemaVersion = if (type == LearnEventType.ACTIVITY_ANSWERED) {
            ACTIVITY_ANSWERED_EVENT_SCHEMA_VERSION
        } else {
            EVENT_SCHEMA_VERSION
        },
        eventId = eventId,
        courseId = courseId,
        lessonId = lessonId,
        contentVersion = contentVersion,
        occurredAt = occurredAt,
        eventType = type,
        payload = if (type == LearnEventType.ACTIVITY_ANSWERED && questionId != null) {
            buildJsonObject {
                put("questionId", questionId)
                put(
                    "points",
                    buildJsonArray {
                        points.forEach { add(EJson.encodeToJsonElement(LearnScorePoint.serializer(), it)) }
                    },
                )
                durationMs?.takeIf { it >= 0L }?.coerceAtMost(ACTIVITY_ANSWERED_MAX_DURATION_MS)?.let { ms ->
                    put("durationMs", ms)
                }
            }
        } else {
            JsonObject(emptyMap())
        },
    )

    private fun LearnLessonProgressDto.toModel(): LearnLessonProgress? {
        val id = lessonId.takeIf { it.isNotBlank() } ?: return null
        return LearnLessonProgress(
            lessonId = id,
            startedAtMs = parseIsoMs(startedAt),
            completedAtMs = parseIsoMs(completedAt),
            lastActivityAtMs = parseIsoMs(lastActivityAt),
        )
    }

    private fun <T> decode(text: String, serializer: kotlinx.serialization.KSerializer<T>): T = try {
        EJson.decodeFromString(serializer, text)
    } catch (e: Exception) {
        throw AuthException(AuthError.Server, code = INVALID_RESPONSE, message = e.message)
    }

    /** 网络层异常统一成 [AuthError.Network]；协程取消必须原样抛出。 */
    private suspend fun <T> transport(block: suspend () -> T): T = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (timeout: HttpRequestTimeoutException) {
        throw AuthException(AuthError.Network, message = timeout.message)
    } catch (io: IOException) {
        throw AuthException(AuthError.Network, message = io.message)
    }

    private fun problemCode(text: String): String? {
        val root = runCatching { EJson.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
        return (root["code"] as? JsonPrimitive)?.takeIf { it.isString }?.content
    }

    private fun problemRejections(text: String): List<RejectedEvent> {
        val root = runCatching { EJson.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return emptyList()
        val errors = root["errors"] as? JsonArray ?: return emptyList()
        return errors.mapNotNull { entry ->
            val error = entry as? JsonObject ?: return@mapNotNull null
            val id = (error["eventId"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val code = (error["code"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            RejectedEvent(id, code)
        }
    }

    private data class RejectedEvent(val eventId: String, val code: String?)

    private fun parseIsoMs(value: String?): Long? =
        value?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }

    private companion object {
        const val PATH_EVENTS = "v1/learning/events/batch"
        const val PATH_PROGRESS = "v1/learning/progress"
        const val EVENT_SCHEMA_VERSION = 1
        const val ACTIVITY_ANSWERED_EVENT_SCHEMA_VERSION = 2
        const val ACTIVITY_ANSWERED_MAX_DURATION_MS = 24L * 60 * 60 * 1000
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_NOT_FOUND = 404
        const val HTTP_CONFLICT = 409
        const val HTTP_UNPROCESSABLE = 422
        const val INVALID_RESPONSE = "invalid_response"
    }
}

/** 按配置创建后端学习记录接口；Cookie 从当前会话实时取（登录 / 换账号后不用重建）。 */
fun createLearnProgressApi(
    config: ApiConfig,
    session: () -> Session?,
    perf: PerfLog = NoopPerfLog,
): LearnProgressApi = HttpLearnProgressApi(config, session, apiClient(config, defaultApiEngine()), perf)

// ── 后端 wire 模型（只在这里用；客户端模型是 core:model 的 LearnEvent / LearnLessonProgress） ──

@Serializable
internal data class LearnEventBatchRequestDto(val events: List<LearnEventWireDto>)

@Serializable
internal data class LearnEventWireDto(
    val schemaVersion: Int,
    val eventId: String,
    val courseId: String,
    val lessonId: String,
    val contentVersion: String,
    val occurredAt: String,
    val eventType: String,
    val payload: JsonObject,
)

@Serializable
internal data class LearnEventBatchResponseDto(
    val accepted: List<String> = emptyList(),
    val duplicates: List<String> = emptyList(),
)

@Serializable
internal data class LearnProgressResponseDto(val lessons: List<LearnLessonProgressDto> = emptyList())

@Serializable
internal data class LearnLessonProgressDto(
    val lessonId: String,
    val startedAt: String? = null,
    val completedAt: String? = null,
    val lastActivityAt: String? = null,
)
