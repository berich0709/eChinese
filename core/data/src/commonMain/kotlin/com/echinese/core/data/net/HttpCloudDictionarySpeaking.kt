package com.echinese.core.data.net

import com.echinese.core.data.ai.normalizeCloudLocale
import com.echinese.core.data.learning.CloudDictionaryResponseDto
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudSpeakingScenariosResponseDto
import com.echinese.core.data.learning.CloudSpeakingTurnRequestDto
import com.echinese.core.data.learning.CloudSpeakingTurnResponseDto
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/*
 * HttpCloudLearningApi 拆分出来的词典查询、2 分钟 AI 情景开口与偏好清空辅助（保持单文件 ≤ 400 行）。
 */

internal const val PATH_DICTIONARY = "v1/learning/dictionary"
internal const val PATH_SPEAKING_SCENARIOS = "v1/learning/speaking/scenarios"
internal const val PATH_SPEAKING_TURN = "v1/learning/ai/speaking-turn"

private val CORE_PREFERENCE_KEYS = setOf(
    "primaryGoal",
    "pinnedCourseId",
    "selfAssessedLevel",
    "dailyGoalType",
    "dailyGoalTarget",
    "targetExamDate",
    "onboardingCompleted",
)

internal fun encodePreferencesBody(
    request: UpdateCloudPreferencesRequestDto,
    coreOnly: Boolean = false,
): JsonObject {
    val base = EJson.encodeToJsonElement(UpdateCloudPreferencesRequestDto.serializer(), request).jsonObject
    val map = base.toMutableMap()
    if (request.clearPinnedCourseId && request.pinnedCourseId == null) {
        map["pinnedCourseId"] = JsonNull
    }
    if (!coreOnly && request.clearExplanationLocale && request.explanationLocale == null) {
        map["explanationLocale"] = JsonNull
    }
    if (request.clearTargetExamDate && request.targetExamDate == null) {
        map["targetExamDate"] = JsonNull
    }
    if (coreOnly) {
        map.keys.retainAll(CORE_PREFERENCE_KEYS)
    }
    return JsonObject(map)
}

internal suspend fun HttpClient.fetchCloudDictionary(
    url: String,
    signedIn: Session?,
    query: String?,
    locale: String?,
    subject: String,
    limit: Int,
): CloudDictionaryResponseDto? = optionalAuthRequest(CloudDictionaryResponseDto.serializer()) {
    get(url) {
        signedIn?.let { bearer(it) }
        query?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("q", it) }
        locale?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("locale", normalizeCloudLocale(it)) }
        parameter("subject", subject.trim().ifEmpty { "zh" })
        parameter("limit", limit.coerceIn(1, CloudLearningApi.MAX_PAGE_LIMIT))
    }
}

internal suspend fun HttpClient.fetchCloudSpeakingScenarios(
    url: String,
    signedIn: Session?,
    category: String?,
    locale: String?,
): CloudSpeakingScenariosResponseDto? = optionalAuthRequest(CloudSpeakingScenariosResponseDto.serializer()) {
    val cleanCat = category?.trim()?.takeIf { it.isNotEmpty() }
    val cleanLoc = locale?.trim()?.takeIf { it.isNotEmpty() }
    val resp = get(url) {
        signedIn?.let { bearer(it) }
        cleanCat?.let { parameter("category", it) }
        cleanLoc?.let { parameter("locale", normalizeCloudLocale(it)) }
    }
    if (resp.status.value == 422 && (cleanLoc != null || cleanCat != null)) {
        get(url) { signedIn?.let { bearer(it) } }
    } else {
        resp
    }
}

internal suspend fun HttpClient.postCloudSpeakingTurn(
    url: String,
    signedIn: Session?,
    request: CloudSpeakingTurnRequestDto,
): CloudSpeakingTurnResponseDto? = optionalAuthRequest(CloudSpeakingTurnResponseDto.serializer()) {
    val normalized = request.copy(locale = normalizeCloudLocale(request.locale))
    post(url) {
        val attached = signedIn?.let { bearer(it) } == true
        if (!attached) {
            originOf(url)?.let { header(HttpHeaders.Origin, it) }
        }
        contentType(ContentType.Application.Json)
        setBody(normalized)
    }
}

private fun originOf(url: String): String? {
    val schemeSep = url.indexOf("://")
    if (schemeSep <= 0) return null
    val pathStart = url.indexOf('/', schemeSep + 3)
    return if (pathStart < 0) url else url.substring(0, pathStart)
}

private suspend fun <T> optionalAuthRequest(
    serializer: KSerializer<T>,
    call: suspend () -> HttpResponse,
): T? = try {
    val response = call()
    if (!response.status.isSuccess()) {
        null
    } else {
        val text = response.bodyAsText()
        runCatching { EJson.decodeFromString(serializer, text) }.getOrNull()
    }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}
