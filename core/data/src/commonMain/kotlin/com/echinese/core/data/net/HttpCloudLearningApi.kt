package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.learning.CloudDictionaryResponseDto
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.data.learning.CloudLearningPreferencesDto
import com.echinese.core.data.learning.CloudMistakeEntryDto
import com.echinese.core.data.learning.CloudMistakeListDto
import com.echinese.core.data.learning.CloudReadAloudAssessRequestDto
import com.echinese.core.data.learning.CloudReadAloudAssessResponseDto
import com.echinese.core.data.learning.CloudReviewItemDto
import com.echinese.core.data.learning.CloudReviewQueueDto
import com.echinese.core.data.learning.CloudReviewSubmitResult
import com.echinese.core.data.learning.CloudReviewSummaryDto
import com.echinese.core.data.learning.CloudSavedVocabListDto
import com.echinese.core.data.learning.CloudSpeakingScenarioDetailV2Dto
import com.echinese.core.data.learning.CloudSpeakingScenarioSummaryV2Dto
import com.echinese.core.data.learning.CloudSpeakingScenariosResponseDto
import com.echinese.core.data.learning.CloudSpeakingTurnRequestDto
import com.echinese.core.data.learning.CloudSpeakingTurnResponseDto
import com.echinese.core.data.learning.FinishSpeakingSessionResponseDto
import com.echinese.core.data.learning.PatchCloudMistakeRequestDto
import com.echinese.core.data.learning.PatchCloudMistakeResponseDto
import com.echinese.core.data.learning.PatchCloudReviewItemRequestDto
import com.echinese.core.data.learning.PatchCloudReviewItemResponseDto
import com.echinese.core.data.learning.SaveCloudVocabResponseDto
import com.echinese.core.data.learning.SpeakingSessionStartOutcome
import com.echinese.core.data.learning.SpeakingTtsRequestDto
import com.echinese.core.data.learning.SpeakingTtsResponseDto
import com.echinese.core.data.learning.StartSpeakingSessionRequestDto
import com.echinese.core.data.learning.SubmitCloudReviewRequestDto
import com.echinese.core.data.learning.SubmitCloudReviewResponseDto
import com.echinese.core.data.learning.SubmitSpeakingSessionTurnRequestDto
import com.echinese.core.data.learning.SubmitSpeakingSessionTurnResponseDto
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * 后端学习总览、偏好、三源错题本与 FSRS 复习队列 8 个接口的 HTTP 实现（REQ-022）。
 *
 * - 鉴权：复用 [ApiAuth] 的 `Authorization: Bearer` 约定，不带 Cookie、不伪造 Origin；
 *   未登录 / 游客 / 无凭证时直接返回 null（不发网络请求）。
 * - 降级：404 / 离线 / 超时 / 5xx / JSON 异常均优雅返回 null，由业务层无感回退本地模式；
 *   协程取消（[CancellationException]）原样抛出。
 */
class HttpCloudLearningApi(
    private val config: ApiConfig,
    private val session: () -> Session?,
    private val client: HttpClient,
) : CloudLearningApi {

    constructor(
        config: ApiConfig,
        session: () -> Session?,
        engine: HttpClientEngine,
    ) : this(config, session, apiClient(config, engine))

    override fun close() {
        client.close()
    }

    override suspend fun overview(): CloudLearningOverviewDto? = requestOrNull(CloudLearningOverviewDto.serializer()) { signedIn ->
        client.get(endpoint(PATH_OVERVIEW)) {
            bearer(signedIn)
        }
    }

    override suspend fun updatePreferences(request: UpdateCloudPreferencesRequestDto): CloudLearningPreferencesDto? {
        val signedIn = authenticatedSession() ?: return null
        // 后端 PUT /v1/learning/preferences 为 strictObject，仅接受 7 个核心偏好键；
        // 若调用方仅更新本地扩展偏好（如讲解语、皮肤、深浅色、生词收藏），无需发注定 422 的网络请求。
        val coreBody = encodePreferencesBody(request, coreOnly = true)
        if (coreBody.isEmpty()) return null
        return try {
            val response = client.put(endpoint(PATH_PREFERENCES)) {
                bearer(signedIn)
                contentType(ContentType.Application.Json)
                setBody(coreBody)
            }
            if (!response.status.isSuccess()) return null
            runCatching {
                EJson.decodeFromString(CloudLearningPreferencesDto.serializer(), response.bodyAsText())
            }.getOrNull()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun mistakes(
        subject: String?,
        sourceKind: String?,
        status: String?,
        courseId: String?,
        locale: String?,
        cursor: String?,
        limit: Int,
    ): CloudMistakeListDto? = requestOrNull(CloudMistakeListDto.serializer()) { signedIn ->
        client.get(endpoint(PATH_MISTAKES)) {
            bearer(signedIn)
            subject?.takeIf { it.isNotBlank() }?.let { parameter("subject", it) }
            sourceKind?.takeIf { it.isNotBlank() }?.let { parameter("sourceKind", it) }
            status?.takeIf { it.isNotBlank() }?.let { parameter("status", it) }
            courseId?.takeIf { it.isNotBlank() }?.let { parameter("courseId", it) }
            locale?.takeIf { it.isNotBlank() }?.let { parameter("locale", it) }
            cursor?.takeIf { it.isNotBlank() }?.let { parameter("cursor", it) }
            parameter("limit", limit.coerceIn(1, CloudLearningApi.MAX_PAGE_LIMIT))
        }
    }

    override suspend fun updateMistakeStatus(mistakeId: String, status: String): CloudMistakeEntryDto? {
        val cleanId = mistakeId.trim().takeIf { it.isNotEmpty() } ?: return null
        return requestOrNull(PatchCloudMistakeResponseDto.serializer()) { signedIn ->
            client.patch(endpoint("$PATH_MISTAKES/${cleanId.encodeURLPathPart()}")) {
                bearer(signedIn)
                contentType(ContentType.Application.Json)
                setBody(PatchCloudMistakeRequestDto(status = status))
            }
        }?.mistake
    }

    override suspend fun reviewSummary(subject: String?): CloudReviewSummaryDto? =
        requestOrNull(CloudReviewSummaryDto.serializer()) { signedIn ->
            client.get(endpoint(PATH_REVIEW_SUMMARY)) {
                bearer(signedIn)
                subject?.takeIf { it.isNotBlank() }?.let { parameter("subject", it) }
            }
        }

    override suspend fun reviewQueue(
        subject: String?,
        locale: String?,
        limit: Int,
    ): CloudReviewQueueDto? = requestOrNull(CloudReviewQueueDto.serializer()) { signedIn ->
        client.get(endpoint(PATH_REVIEW_QUEUE)) {
            bearer(signedIn)
            subject?.takeIf { it.isNotBlank() }?.let { parameter("subject", it) }
            locale?.takeIf { it.isNotBlank() }?.let { parameter("locale", it) }
            parameter("limit", limit.coerceIn(1, CloudLearningApi.MAX_PAGE_LIMIT))
        }
    }

    override suspend fun submitReview(request: SubmitCloudReviewRequestDto): SubmitCloudReviewResponseDto? =
        (submitReviewDetailed(request) as? CloudReviewSubmitResult.Accepted)?.response

    override suspend fun submitReviewDetailed(request: SubmitCloudReviewRequestDto): CloudReviewSubmitResult {
        val signedIn = authenticatedSession() ?: return CloudReviewSubmitResult.RetryableFailure
        return try {
            val response = client.post(endpoint(PATH_REVIEW_SUBMIT)) {
                bearer(signedIn)
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            val text = response.bodyAsText()
            when {
                response.status.isSuccess() -> {
                    val dto = runCatching {
                        EJson.decodeFromString(SubmitCloudReviewResponseDto.serializer(), text)
                    }.getOrNull()
                    if (dto != null) CloudReviewSubmitResult.Accepted(dto) else CloudReviewSubmitResult.RetryableFailure
                }
                response.status.value in PERMANENT_REJECT_STATUSES -> {
                    CloudReviewSubmitResult.Rejected(response.status.value, problemCode(text))
                }
                else -> CloudReviewSubmitResult.RetryableFailure
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            CloudReviewSubmitResult.RetryableFailure
        }
    }

    override suspend fun setReviewItemSuspended(reviewItemId: String, suspended: Boolean): CloudReviewItemDto? {
        val cleanId = reviewItemId.trim().takeIf { it.isNotEmpty() } ?: return null
        return requestOrNull(PatchCloudReviewItemResponseDto.serializer()) { signedIn ->
            client.patch(endpoint("$PATH_REVIEW_ITEMS/${cleanId.encodeURLPathPart()}")) {
                bearer(signedIn)
                contentType(ContentType.Application.Json)
                setBody(PatchCloudReviewItemRequestDto(suspended = suspended))
            }
        }?.item
    }

    override suspend fun searchDictionary(
        query: String?,
        locale: String?,
        subject: String,
        limit: Int,
    ): CloudDictionaryResponseDto? = client.fetchCloudDictionary(
        url = endpoint(PATH_DICTIONARY),
        signedIn = authenticatedSession(),
        query = query,
        locale = locale,
        subject = subject,
        limit = limit,
    )

    override suspend fun speakingScenarios(
        category: String?,
        locale: String?,
    ): CloudSpeakingScenariosResponseDto? = client.fetchCloudSpeakingScenarios(
        url = endpoint(PATH_SPEAKING_SCENARIOS),
        signedIn = authenticatedSession(),
        category = category,
        locale = locale,
    )

    override suspend fun speakingTurn(
        request: CloudSpeakingTurnRequestDto,
    ): CloudSpeakingTurnResponseDto? = client.postCloudSpeakingTurn(
        url = endpoint(PATH_SPEAKING_TURN),
        signedIn = authenticatedSession(),
        request = request,
    )

    override suspend fun savedVocab(
        subject: String,
        locale: String?,
        courseId: String?,
        query: String?,
        limit: Int,
    ): CloudSavedVocabListDto? = client.fetchSavedVocab(
        baseUrl = config.baseUrl,
        signedIn = authenticatedSession(),
        subject = subject,
        locale = locale,
        courseId = courseId,
        query = query,
        limit = limit,
    )

    override suspend fun saveVocab(
        entryId: String,
        subject: String,
        sourceCourseId: String?,
        sourceLessonId: String?,
    ): SaveCloudVocabResponseDto? = client.postSaveVocab(
        baseUrl = config.baseUrl,
        signedIn = authenticatedSession(),
        entryId = entryId,
        subject = subject,
        sourceCourseId = sourceCourseId,
        sourceLessonId = sourceLessonId,
    )

    override suspend fun deleteVocab(entryId: String, subject: String): Boolean =
        client.deleteSavedVocab(config.baseUrl, authenticatedSession(), entryId, subject)

    override suspend fun speakingScenarioListV2(
        subject: String,
        level: String?,
        perspective: String?,
    ): List<CloudSpeakingScenarioSummaryV2Dto> =
        client.fetchSpeakingScenarioListV2(config.baseUrl, subject, level, perspective)

    override suspend fun speakingScenarioDetailV2(slug: String): CloudSpeakingScenarioDetailV2Dto? =
        client.fetchSpeakingScenarioDetailV2(config.baseUrl, slug)

    override suspend fun startSpeakingSession(request: StartSpeakingSessionRequestDto): SpeakingSessionStartOutcome =
        client.postStartSpeakingSession(config.baseUrl, authenticatedSession(), request)

    override suspend fun submitSpeakingSessionTurn(
        sessionId: String,
        request: SubmitSpeakingSessionTurnRequestDto,
    ): SubmitSpeakingSessionTurnResponseDto? =
        client.postSpeakingSessionTurn(config.baseUrl, authenticatedSession(), sessionId, request)

    override suspend fun finishSpeakingSession(sessionId: String): FinishSpeakingSessionResponseDto? =
        client.postFinishSpeakingSession(config.baseUrl, authenticatedSession(), sessionId)

    override suspend fun speakingTts(request: SpeakingTtsRequestDto): SpeakingTtsResponseDto? =
        client.postSpeakingTts(config.baseUrl, authenticatedSession(), request)

    override suspend fun assessReadAloud(request: CloudReadAloudAssessRequestDto): CloudReadAloudAssessResponseDto? =
        client.postAssessReadAloud(config.baseUrl, authenticatedSession(), request)

    private suspend fun <T> requestOrNull(
        serializer: KSerializer<T>,
        call: suspend (Session) -> HttpResponse,
    ): T? {
        val signedIn = authenticatedSession() ?: return null
        return try {
            val response = call(signedIn)
            if (!response.status.isSuccess()) return null
            val text = response.bodyAsText()
            runCatching { EJson.decodeFromString(serializer, text) }.getOrNull()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private fun authenticatedSession(): Session? {
        val current = session() ?: return null
        return if (ApiAuth.bearerToken(current) != null) current else null
    }

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    private fun problemCode(text: String): String? {
        val root = runCatching { EJson.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
        return (root["code"] as? JsonPrimitive)?.takeIf { it.isString }?.content
    }

    private companion object {
        const val PATH_OVERVIEW = "v1/learning/overview"
        const val PATH_PREFERENCES = "v1/learning/preferences"
        const val PATH_MISTAKES = "v1/learning/mistakes"
        const val PATH_REVIEW_SUMMARY = "v1/learning/review/summary"
        const val PATH_REVIEW_QUEUE = "v1/learning/review/queue"
        const val PATH_REVIEW_SUBMIT = "v1/learning/review/submit"
        const val PATH_REVIEW_ITEMS = "v1/learning/review/items"
        val PERMANENT_REJECT_STATUSES = setOf(404, 409, 422)
    }
}

/** 按配置创建云端学习总览 / 错题 / 复习接口；Bearer 凭证从当前会话实时取。 */
fun createCloudLearningApi(
    config: ApiConfig,
    session: () -> Session?,
): CloudLearningApi = HttpCloudLearningApi(config, session, apiClient(config, defaultApiEngine()))
