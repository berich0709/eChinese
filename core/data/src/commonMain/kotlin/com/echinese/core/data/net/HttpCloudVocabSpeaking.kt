package com.echinese.core.data.net

import com.echinese.core.data.ai.normalizeCloudLocale
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudReadAloudAssessRequestDto
import com.echinese.core.data.learning.CloudReadAloudAssessResponseDto
import com.echinese.core.data.learning.CloudSavedVocabListDto
import com.echinese.core.data.learning.CloudSpeakingScenarioDetailV2Dto
import com.echinese.core.data.learning.CloudSpeakingScenarioListV2Dto
import com.echinese.core.data.learning.CloudSpeakingScenarioSummaryV2Dto
import com.echinese.core.data.learning.FinishSpeakingSessionResponseDto
import com.echinese.core.data.learning.SaveCloudVocabBodyDto
import com.echinese.core.data.learning.SaveCloudVocabResponseDto
import com.echinese.core.data.learning.SpeakingSessionStartOutcome
import com.echinese.core.data.learning.SpeakingTtsRequestDto
import com.echinese.core.data.learning.SpeakingTtsResponseDto
import com.echinese.core.data.learning.StartSpeakingSessionRequestDto
import com.echinese.core.data.learning.StartSpeakingSessionResponseDto
import com.echinese.core.data.learning.SubmitSpeakingSessionTurnRequestDto
import com.echinese.core.data.learning.SubmitSpeakingSessionTurnResponseDto
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * HttpCloudLearningApi 的云端生词本、多轮真 AI 情景开口微对话与课内跟读声调评测扩展辅助（单文件 ≤ 400 行）。
 */

internal suspend fun HttpClient.fetchSavedVocab(
    baseUrl: String,
    signedIn: Session?,
    subject: String,
    locale: String?,
    courseId: String?,
    query: String?,
    limit: Int,
): CloudSavedVocabListDto? = safeVocabCall(null) {
    val authed = signedIn ?: return@safeVocabCall null
    val cleanBase = baseUrl.trimEnd('/')
    val response = get("$cleanBase/v1/learning/vocab") {
        bearer(authed)
        parameter("subject", subject.trim().ifEmpty { "zh" })
        locale?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("locale", normalizeCloudLocale(it)) }
        courseId?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("courseId", it) }
        query?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("q", it) }
        parameter("limit", limit.coerceIn(1, CloudLearningApi.MAX_PAGE_LIMIT))
    }
    if (!response.status.isSuccess()) return@safeVocabCall null
    val dto = EJson.decodeFromString(CloudSavedVocabListDto.serializer(), response.bodyAsText())
    dto.copy(
        items = dto.items.map { item ->
            val k = item.knowledge
            if (k?.audioUrl != null) {
                item.copy(knowledge = k.copy(audioUrl = resolveCatalogMediaUrl(baseUrl, k.audioUrl)))
            } else {
                item
            }
        },
    )
}

internal suspend fun HttpClient.postSaveVocab(
    baseUrl: String,
    signedIn: Session?,
    entryId: String,
    subject: String,
    sourceCourseId: String?,
    sourceLessonId: String?,
): SaveCloudVocabResponseDto? = safeVocabCall(null) {
    val authed = signedIn ?: return@safeVocabCall null
    val cleanId = entryId.trim().takeIf { it.isNotEmpty() } ?: return@safeVocabCall null
    val response = post("${baseUrl.trimEnd('/')}/v1/learning/vocab") {
        bearer(authed)
        contentType(ContentType.Application.Json)
        setBody(
            SaveCloudVocabBodyDto(
                subject = subject.trim().ifEmpty { "zh" },
                entryId = cleanId,
                sourceCourseId = sourceCourseId,
                sourceLessonId = sourceLessonId,
            ),
        )
    }
    if (!response.status.isSuccess()) return@safeVocabCall null
    EJson.decodeFromString(SaveCloudVocabResponseDto.serializer(), response.bodyAsText())
}

internal suspend fun HttpClient.deleteSavedVocab(
    baseUrl: String,
    signedIn: Session?,
    entryId: String,
    subject: String,
): Boolean = safeVocabCall(false) {
    val authed = signedIn ?: return@safeVocabCall false
    val cleanId = entryId.trim().takeIf { it.isNotEmpty() } ?: return@safeVocabCall false
    val response = delete("${baseUrl.trimEnd('/')}/v1/learning/vocab/${cleanId.encodeURLPathPart()}") {
        bearer(authed)
        parameter("subject", subject.trim().ifEmpty { "zh" })
    }
    response.status.isSuccess()
}

internal suspend fun HttpClient.fetchSpeakingScenarioListV2(
    baseUrl: String,
    subject: String,
    level: String?,
    perspective: String?,
): List<CloudSpeakingScenarioSummaryV2Dto> = safeVocabCall(emptyList()) {
    val response = get("${baseUrl.trimEnd('/')}/v1/learning/speaking/scenarios") {
        subject.trim().takeIf { it.isNotEmpty() }?.let { parameter("subject", it) }
        level?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("level", it) }
        perspective?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("perspective", it) }
    }
    if (!response.status.isSuccess()) return@safeVocabCall emptyList()
    EJson.decodeFromString(CloudSpeakingScenarioListV2Dto.serializer(), response.bodyAsText()).items
}

internal suspend fun HttpClient.fetchSpeakingScenarioDetailV2(
    baseUrl: String,
    slug: String,
): CloudSpeakingScenarioDetailV2Dto? = safeVocabCall(null) {
    val cleanSlug = slug.trim().takeIf { it.isNotEmpty() } ?: return@safeVocabCall null
    val response = get("${baseUrl.trimEnd('/')}/v1/learning/speaking/scenarios/${cleanSlug.encodeURLPathPart()}")
    if (!response.status.isSuccess()) return@safeVocabCall null
    EJson.decodeFromString(CloudSpeakingScenarioDetailV2Dto.serializer(), response.bodyAsText())
}

internal suspend fun HttpClient.postStartSpeakingSession(
    baseUrl: String,
    signedIn: Session?,
    request: StartSpeakingSessionRequestDto,
): SpeakingSessionStartOutcome = safeVocabCall(SpeakingSessionStartOutcome.Blocked(0, "network")) {
    val authed = signedIn ?: return@safeVocabCall SpeakingSessionStartOutcome.Blocked(401, "unauthorized")
    val response = post("${baseUrl.trimEnd('/')}/v1/learning/speaking/sessions") {
        bearer(authed)
        contentType(ContentType.Application.Json)
        setBody(request.copy(locale = normalizeCloudLocale(request.locale)))
    }
    val text = response.bodyAsText()
    if (response.status.isSuccess()) {
        val dto = EJson.decodeFromString(StartSpeakingSessionResponseDto.serializer(), text)
        SpeakingSessionStartOutcome.Started(dto)
    } else {
        SpeakingSessionStartOutcome.Blocked(response.status.value, extractProblemCode(text))
    }
}

internal suspend fun HttpClient.postSpeakingSessionTurn(
    baseUrl: String,
    signedIn: Session?,
    sessionId: String,
    request: SubmitSpeakingSessionTurnRequestDto,
): SubmitSpeakingSessionTurnResponseDto? = safeVocabCall(null) {
    val authed = signedIn ?: return@safeVocabCall null
    val cleanId = sessionId.trim().takeIf { it.isNotEmpty() } ?: return@safeVocabCall null
    val bodyMap = buildMap<String, kotlinx.serialization.json.JsonElement> {
        put("inputMode", JsonPrimitive(request.inputMode))
        request.text?.let { put("text", JsonPrimitive(it)) }
        request.chipIndex?.let { put("chipIndex", JsonPrimitive(it)) }
        request.audioBase64?.let { put("audioBase64", JsonPrimitive(it)) }
        request.audioMimeType?.let { put("audioMimeType", JsonPrimitive(it)) }
        put("includeAudio", JsonPrimitive(request.includeAudio))
    }
    val response = post("${baseUrl.trimEnd('/')}/v1/learning/speaking/sessions/${cleanId.encodeURLPathPart()}/turns") {
        bearer(authed)
        contentType(ContentType.Application.Json)
        setBody(JsonObject(bodyMap))
    }
    if (!response.status.isSuccess()) return@safeVocabCall null
    EJson.decodeFromString(SubmitSpeakingSessionTurnResponseDto.serializer(), response.bodyAsText())
}

internal suspend fun HttpClient.postFinishSpeakingSession(
    baseUrl: String,
    signedIn: Session?,
    sessionId: String,
): FinishSpeakingSessionResponseDto? = safeVocabCall(null) {
    val authed = signedIn ?: return@safeVocabCall null
    val cleanId = sessionId.trim().takeIf { it.isNotEmpty() } ?: return@safeVocabCall null
    val response = post("${baseUrl.trimEnd('/')}/v1/learning/speaking/sessions/${cleanId.encodeURLPathPart()}/finish") {
        bearer(authed)
    }
    if (!response.status.isSuccess()) return@safeVocabCall null
    EJson.decodeFromString(FinishSpeakingSessionResponseDto.serializer(), response.bodyAsText())
}

internal suspend fun HttpClient.postSpeakingTts(
    baseUrl: String,
    signedIn: Session?,
    request: SpeakingTtsRequestDto,
): SpeakingTtsResponseDto? = safeVocabCall(null) {
    val authed = signedIn ?: return@safeVocabCall null
    val response = post("${baseUrl.trimEnd('/')}/v1/learning/speaking/tts") {
        bearer(authed)
        contentType(ContentType.Application.Json)
        setBody(request)
    }
    if (!response.status.isSuccess()) return@safeVocabCall null
    EJson.decodeFromString(SpeakingTtsResponseDto.serializer(), response.bodyAsText())
}

internal suspend fun HttpClient.postAssessReadAloud(
    baseUrl: String,
    signedIn: Session?,
    request: CloudReadAloudAssessRequestDto,
): CloudReadAloudAssessResponseDto? = safeVocabCall(null) {
    val authed = signedIn ?: return@safeVocabCall null
    val response = post("${baseUrl.trimEnd('/')}/v1/learning/ai/read-aloud-assess") {
        bearer(authed)
        contentType(ContentType.Application.Json)
        setBody(request)
    }
    if (!response.status.isSuccess()) return@safeVocabCall null
    EJson.decodeFromString(CloudReadAloudAssessResponseDto.serializer(), response.bodyAsText())
}

private fun extractProblemCode(text: String): String {
    val root = runCatching { EJson.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return "unknown"
    return (root["code"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: "unknown"
}

private suspend inline fun <T> safeVocabCall(fallback: T, block: () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    fallback
}
