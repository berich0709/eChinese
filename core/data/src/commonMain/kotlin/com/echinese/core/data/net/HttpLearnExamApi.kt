package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.exam.ClaimAttemptDto
import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.exam.ExamApiException
import com.echinese.core.data.exam.ExamAttemptDetailDto
import com.echinese.core.data.exam.ExamAttemptListDto
import com.echinese.core.data.exam.ExamAttemptListItemDto
import com.echinese.core.data.exam.ExamAttemptResultDto
import com.echinese.core.data.exam.ExamAttemptReviewDto
import com.echinese.core.data.exam.ExamAttemptStateDto
import com.echinese.core.data.exam.ExamDetailDto
import com.echinese.core.data.exam.ExamListDto
import com.echinese.core.data.exam.ExamProblemDto
import com.echinese.core.data.exam.ExamSummaryDto
import com.echinese.core.data.exam.PrepareAttemptDto
import com.echinese.core.data.exam.SaveAnswersRequestDto
import com.echinese.core.data.exam.SaveAnswersResponseDto
import com.echinese.core.data.exam.SessionRequestDto
import com.echinese.core.model.EJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlin.time.TimeSource

/*
 * 后端学习端考试接口（/v1/exam/）的 HTTP 实现（REQ-006）。
 *
 * - 身份：`Authorization: Bearer <token>`，token 从当前会话实时取（[token]）；会话里存的若是
 *   「learn.session_token=xxx」/「__Secure-learn.session_token=xxx」这种 Cookie 名值对，取等号后的值并 URL 解码
 *   （A 的公共鉴权辅助就绪后可替换 [bearerToken]）。没有 token 直接抛 401，不请求服务端；
 * - 非 2xx 一律抛 [ExamApiException]（带 problem+json 的 code）；网络异常 / 超时抛 status = 0；
 * - 不打印 token、作答内容。
 */
class HttpLearnExamApi(
    private val config: ApiConfig,
    private val client: HttpClient,
    private val token: () -> String?,
    private val cacheTtlMs: Long = 0L,
) : ExamApi {
    private val publicExamsLock = Mutex()
    private var cachedPublicExams: Pair<TimeSource.Monotonic.ValueTimeMark, List<ExamSummaryDto>>? = null

    constructor(config: ApiConfig, engine: HttpClientEngine, token: () -> String?) :
        this(config, apiClient(config, engine), token)

    override fun close() {
        client.close()
    }

    override suspend fun publicExams(maxPages: Int): List<ExamSummaryDto> {
        if (cacheTtlMs > 0L) {
            publicExamsLock.withLock {
                cachedPublicExams?.takeIf { it.first.elapsedNow().inWholeMilliseconds < cacheTtlMs }?.second
            }?.let { return it }
        }
        val result = mutableListOf<ExamSummaryDto>()
        var cursor: String? = null
        repeat(maxPages.coerceAtLeast(1)) {
            val page = try {
                call(ExamListDto.serializer()) {
                    client.get(endpoint("v1/exam/public/exams")) {
                        parameter("limit", PAGE_SIZE)
                        cursor?.let { parameter("cursor", it) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return result
            }
            result += page.exams
            val next = page.nextCursor
            if (next == null || page.exams.isEmpty() || next == cursor) {
                if (cacheTtlMs > 0L && result.isNotEmpty()) {
                    publicExamsLock.withLock {
                        cachedPublicExams = TimeSource.Monotonic.markNow() to result.toList()
                    }
                }
                return result
            }
            cursor = next
        }
        if (cacheTtlMs > 0L && result.isNotEmpty()) {
            publicExamsLock.withLock {
                cachedPublicExams = TimeSource.Monotonic.markNow() to result.toList()
            }
        }
        return result
    }

    override suspend fun publicExam(examId: String): ExamDetailDto? = try {
        call(ExamDetailDto.serializer()) { client.get(endpoint("v1/exam/public/exams/$examId")) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    override suspend fun exams(maxPages: Int): List<ExamSummaryDto> {
        val result = mutableListOf<ExamSummaryDto>()
        var cursor: String? = null
        repeat(maxPages.coerceAtLeast(1)) {
            val page = call(ExamListDto.serializer()) {
                client.get(endpoint("v1/exam/exams")) {
                    auth()
                    parameter("limit", PAGE_SIZE)
                    cursor?.let { parameter("cursor", it) }
                }
            }
            result += page.exams
            val next = page.nextCursor
            if (next == null || page.exams.isEmpty() || next == cursor) return result
            cursor = next
        }
        return result
    }

    override suspend fun exam(examId: String): ExamDetailDto =
        call(ExamDetailDto.serializer()) { client.get(endpoint("v1/exam/exams/$examId")) { auth() } }

    override suspend fun prepare(examId: String): PrepareAttemptDto =
        call(PrepareAttemptDto.serializer()) {
            client.post(endpoint("v1/exam/exams/$examId/attempts")) { auth() }
        }

    override suspend fun start(attemptId: String, sessionId: String): ExamAttemptStateDto =
        postSession("v1/exam/attempts/$attemptId/start", sessionId)

    override suspend fun claim(attemptId: String): ClaimAttemptDto =
        call(ClaimAttemptDto.serializer()) {
            client.post(endpoint("v1/exam/attempts/$attemptId/claim")) { auth() }
        }

    override suspend fun attempts(maxPages: Int): List<ExamAttemptListItemDto> {
        val result = mutableListOf<ExamAttemptListItemDto>()
        var cursor: String? = null
        repeat(maxPages.coerceAtLeast(1)) {
            val page = call(ExamAttemptListDto.serializer()) {
                client.get(endpoint("v1/exam/attempts")) {
                    auth()
                    parameter("limit", PAGE_SIZE)
                    cursor?.let { parameter("cursor", it) }
                }
            }
            result += page.attempts
            val next = page.nextCursor
            if (next == null || page.attempts.isEmpty() || next == cursor) return result
            cursor = next
        }
        return result
    }

    override suspend fun attempt(attemptId: String, sessionId: String?): ExamAttemptDetailDto =
        call(ExamAttemptDetailDto.serializer()) {
            client.get(endpoint("v1/exam/attempts/$attemptId")) {
                auth()
                sessionId?.let { parameter("sessionId", it) }
            }
        }

    override suspend fun paper(attemptId: String): JsonObject =
        call(JsonObject.serializer()) { client.get(endpoint("v1/exam/attempts/$attemptId/paper")) { auth() } }

    override suspend fun saveAnswers(attemptId: String, request: SaveAnswersRequestDto): SaveAnswersResponseDto =
        call(SaveAnswersResponseDto.serializer()) {
            client.put(endpoint("v1/exam/attempts/$attemptId/answers")) {
                auth()
                contentType(ContentType.Application.Json)
                setBody(EJson.encodeToString(SaveAnswersRequestDto.serializer(), request))
            }
        }

    override suspend fun finishPart(attemptId: String, partId: String, sessionId: String): ExamAttemptStateDto =
        postSession("v1/exam/attempts/$attemptId/parts/$partId/finish", sessionId)

    override suspend fun submit(attemptId: String, sessionId: String): ExamAttemptStateDto =
        postSession("v1/exam/attempts/$attemptId/submit", sessionId)

    override suspend fun result(attemptId: String): ExamAttemptResultDto =
        call(ExamAttemptResultDto.serializer()) { client.get(endpoint("v1/exam/attempts/$attemptId/result")) { auth() } }

    override suspend fun review(attemptId: String): ExamAttemptReviewDto =
        call(ExamAttemptReviewDto.serializer()) { client.get(endpoint("v1/exam/attempts/$attemptId/review")) { auth() } }

    override suspend fun reviewContent(attemptId: String): JsonObject =
        call(JsonObject.serializer()) {
            client.get(endpoint("v1/exam/attempts/$attemptId/review-content")) { auth() }
        }

    override fun mediaUrl(attemptId: String, assetId: String): String =
        endpoint("v1/exam/attempts/$attemptId/media/$assetId")

    private suspend fun postSession(path: String, sessionId: String): ExamAttemptStateDto =
        call(ExamAttemptStateDto.serializer()) {
            client.post(endpoint(path)) {
                auth()
                contentType(ContentType.Application.Json)
                setBody(EJson.encodeToString(SessionRequestDto.serializer(), SessionRequestDto(sessionId)))
            }
        }

    private fun HttpRequestBuilder.auth() {
        val bearer = ApiAuth.normalizeToken(token()) ?: throw ExamApiException(ExamApiException.HTTP_UNAUTHORIZED, "unauthenticated")
        header(HttpHeaders.Authorization, "Bearer $bearer")
    }

    /** 发请求 + 状态码映射 + 解析；网络异常统一成 status = 0。 */
    private suspend fun <T> call(serializer: KSerializer<T>, request: suspend () -> HttpResponse): T {
        val response = try {
            request()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ExamApiException) {
            throw e
        } catch (e: Exception) {
            throw ExamApiException(0, message = "network", cause = e)
        }
        val text = try {
            response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw ExamApiException(0, message = "network", cause = e)
        }
        if (!response.status.isSuccess()) {
            val problem = runCatching { EJson.decodeFromString(ExamProblemDto.serializer(), text) }.getOrNull()
            throw ExamApiException(response.status.value, problem?.code, problem?.detail)
        }
        return try {
            EJson.decodeFromString(serializer, text)
        } catch (e: Exception) {
            throw ExamApiException(response.status.value, "invalid_response", "invalid JSON", e)
        }
    }

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    private companion object {
        const val PAGE_SIZE = 50
    }
}

/** 复用 [ApiAuth.normalizeToken]：支持纯 Bearer 凭证与旧版 Cookie 名=值形态。 */
internal fun bearerToken(accessToken: String?): String? = ApiAuth.normalizeToken(accessToken)

/** 按配置创建考试接口；token 从当前会话实时取（登录 / 换账号后不用重建）。 */
fun createLearnExamApi(config: ApiConfig, token: () -> String?): ExamApi =
    HttpLearnExamApi(config, apiClient(config, defaultApiEngine()), token, cacheTtlMs = 60_000L)
