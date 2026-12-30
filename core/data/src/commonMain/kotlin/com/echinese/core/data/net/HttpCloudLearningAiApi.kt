package com.echinese.core.data.net

import com.echinese.core.data.ai.CloudAiDiagnosticReportDto
import com.echinese.core.data.ai.CloudAiDiagnosticRequestDto
import com.echinese.core.data.ai.CloudAiError
import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.CloudAiQuestionExplainRequest
import com.echinese.core.data.ai.CloudAiQuestionExplainResponseDto
import com.echinese.core.data.ai.CloudAiQuotaResponseDto
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.ai.CloudLearningAiApi
import com.echinese.core.data.ai.normalizeCloudLocale
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 后端 C 端真实 AI 接口 HTTP 实现（REQ-024）：
 * - `GET /v1/learning/ai/quota`
 * - `POST /v1/learning/ai/question-explain`
 * - `POST /v1/learning/ai/exam-diagnostics/{attemptId}`
 */
class HttpCloudLearningAiApi(
    private val config: ApiConfig,
    private val client: HttpClient,
) : CloudLearningAiApi {

    constructor(config: ApiConfig, engine: HttpClientEngine) : this(config, apiClient(config, engine))

    override fun close() {
        client.close()
    }

    override suspend fun quota(session: Session?): CloudAiResult<CloudAiQuotaResponseDto> {
        val authed = validateAuthed(session) ?: return unauthenticatedResult()
        if (!config.enabled) return notConfiguredResult()
        return executeJson(CloudAiQuotaResponseDto.serializer()) {
            client.get(endpoint(PATH_QUOTA)) {
                bearer(authed)
            }
        }
    }

    override suspend fun explainQuestion(
        session: Session?,
        request: CloudAiQuestionExplainRequest,
    ): CloudAiResult<CloudAiQuestionExplainResponseDto> {
        val authed = validateAuthed(session) ?: return unauthenticatedResult()
        if (!config.enabled) return notConfiguredResult()
        val body = when (request) {
            is CloudAiQuestionExplainRequest.LessonQuestion -> {
                val wire = LessonQuestionExplainWireDto(
                    sourceKind = SOURCE_LESSON_QUESTION,
                    courseId = request.courseId,
                    contentVersion = request.contentVersion,
                    lessonId = request.lessonId,
                    questionId = request.questionId,
                    pointId = request.pointId?.takeIf { it.isNotBlank() },
                    userResponse = request.userResponse,
                    locale = normalizeCloudLocale(request.locale),
                    chipId = request.chipId,
                )
                CloudWireJson.encodeToString(LessonQuestionExplainWireDto.serializer(), wire)
            }
            is CloudAiQuestionExplainRequest.ExamReview -> {
                val wire = ExamReviewExplainWireDto(
                    sourceKind = SOURCE_EXAM_REVIEW,
                    attemptId = request.attemptId,
                    questionId = request.questionId,
                    pointId = request.pointId?.takeIf { it.isNotBlank() },
                    locale = normalizeCloudLocale(request.locale),
                    chipId = request.chipId,
                )
                CloudWireJson.encodeToString(ExamReviewExplainWireDto.serializer(), wire)
            }
        }
        return executeJson(CloudAiQuestionExplainResponseDto.serializer()) {
            client.post(endpoint(PATH_QUESTION_EXPLAIN)) {
                bearer(authed)
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
    }

    override suspend fun examDiagnostics(
        session: Session?,
        attemptId: String,
        locale: String,
        retryFailed: Boolean,
    ): CloudAiResult<CloudAiDiagnosticReportDto> {
        val authed = validateAuthed(session) ?: return unauthenticatedResult()
        if (!config.enabled) return notConfiguredResult()
        val safeAttemptId = attemptId.trim()
        if (safeAttemptId.isEmpty()) {
            return CloudAiResult.Failure(
                CloudAiError(kind = CloudAiErrorKind.Unsupported, status = 422, code = "validation_failed"),
            )
        }
        val payload = CloudAiDiagnosticRequestDto(
            locale = normalizeCloudLocale(locale),
            retryFailed = retryFailed,
        )
        return executeJson(CloudAiDiagnosticReportDto.serializer()) {
            client.post(endpoint("$PATH_EXAM_DIAGNOSTICS/${safeAttemptId.encodeURLPathPart()}")) {
                bearer(authed)
                contentType(ContentType.Application.Json)
                setBody(CloudWireJson.encodeToString(CloudAiDiagnosticRequestDto.serializer(), payload))
            }
        }
    }

    private fun validateAuthed(session: Session?): Session? =
        session?.takeIf { ApiAuth.bearerToken(it) != null }

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    private companion object {
        const val PATH_QUOTA = "v1/learning/ai/quota"
        const val PATH_QUESTION_EXPLAIN = "v1/learning/ai/question-explain"
        const val PATH_EXAM_DIAGNOSTICS = "v1/learning/ai/exam-diagnostics"
        const val SOURCE_LESSON_QUESTION = "lesson_question"
        const val SOURCE_EXAM_REVIEW = "exam_review"
    }
}

/** 壳层工厂函数：Ktor 类型留在 core:data 内部。 */
fun createCloudLearningAiApi(config: ApiConfig): CloudLearningAiApi =
    HttpCloudLearningAiApi(config, apiClient(config, defaultApiEngine()))

/**
 * 后端 `z.strictObject` 请求序列化配置：
 * - `encodeDefaults = true` 确保 `sourceKind`/`skipped`/`retryFailed`/`response: JsonNull` 显式输出；
 * - `explicitNulls = false` 确保可空可选字段（如 `pointId = null`、`durationMs = null`）缺省不输出（满足 Zod `.optional()`）。
 */
internal val CloudWireJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
    isLenient = true
}

internal fun unauthenticatedResult(): CloudAiResult.Failure = CloudAiResult.Failure(
    CloudAiError(kind = CloudAiErrorKind.Unauthenticated, status = 401, code = "unauthenticated"),
)

internal fun notConfiguredResult(): CloudAiResult.Failure = CloudAiResult.Failure(
    CloudAiError(kind = CloudAiErrorKind.NotFound, status = 404, code = "not_configured"),
)

/** 公共 HTTP 调用与 Problem Details 归一化（供 [HttpCloudLearningAiApi] 与 [HttpCloudPlacementApi] 共用）。 */
internal suspend fun <T> executeJson(
    serializer: KSerializer<T>,
    request: suspend () -> HttpResponse,
): CloudAiResult<T> {
    val response = try {
        request()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (timeout: HttpRequestTimeoutException) {
        return CloudAiResult.Failure(CloudAiError(kind = CloudAiErrorKind.Offline, detail = timeout.message))
    } catch (io: IOException) {
        return CloudAiResult.Failure(CloudAiError(kind = CloudAiErrorKind.Offline, detail = io.message))
    } catch (error: Exception) {
        return CloudAiResult.Failure(CloudAiError(kind = CloudAiErrorKind.Offline, detail = error.message))
    }
    val text = try {
        response.bodyAsText()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        return CloudAiResult.Failure(CloudAiError(kind = CloudAiErrorKind.Offline, detail = error.message))
    }
    if (!response.status.isSuccess()) {
        return CloudAiResult.Failure(mapCloudProblemError(response.status.value, text))
    }
    return try {
        CloudAiResult.Success(EJson.decodeFromString(serializer, text))
    } catch (error: Exception) {
        CloudAiResult.Failure(
            CloudAiError(
                kind = CloudAiErrorKind.Unavailable,
                status = response.status.value,
                code = "invalid_response",
                detail = error.message,
            ),
        )
    }
}

internal fun mapCloudProblemError(status: Int, bodyText: String): CloudAiError {
    val obj = runCatching { EJson.parseToJsonElement(bodyText) as? JsonObject }.getOrNull()
    val code = (obj?.get("code") as? JsonPrimitive)?.takeIf { it.isString }?.content
    val detail = (obj?.get("detail") as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: (obj?.get("message") as? JsonPrimitive)?.takeIf { it.isString }?.content
    val kind = when (status) {
        401 -> CloudAiErrorKind.Unauthenticated
        403 -> if (code == "email_verification_required" || code == "contact_verification_required") {
            CloudAiErrorKind.EmailVerificationRequired
        } else {
            CloudAiErrorKind.Forbidden
        }
        404 -> CloudAiErrorKind.NotFound
        409 -> CloudAiErrorKind.Conflict
        422, 416 -> CloudAiErrorKind.Unsupported
        429 -> if (code == "learning_ai_quota_exceeded") {
            CloudAiErrorKind.QuotaExceeded
        } else {
            CloudAiErrorKind.RateLimited
        }
        else -> CloudAiErrorKind.Unavailable
    }
    return CloudAiError(kind = kind, status = status, code = code, detail = detail)
}

@Serializable
private data class LessonQuestionExplainWireDto(
    val sourceKind: String,
    val courseId: String,
    val contentVersion: String,
    val lessonId: String,
    val questionId: String,
    val pointId: String? = null,
    val userResponse: JsonElement,
    val locale: String,
    val chipId: String,
)

@Serializable
private data class ExamReviewExplainWireDto(
    val sourceKind: String,
    val attemptId: String,
    val questionId: String,
    val pointId: String? = null,
    val locale: String,
    val chipId: String,
)
