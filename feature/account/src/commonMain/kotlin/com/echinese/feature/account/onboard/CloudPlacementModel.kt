package com.echinese.feature.account.onboard

import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.ai.pickCloudLocalizedText
import com.echinese.core.data.placement.CloudPlacementAnswerInputDto
import com.echinese.core.data.placement.CloudPlacementApi
import com.echinese.core.data.placement.CloudPlacementAttemptSummaryDto
import com.echinese.core.data.placement.CloudPlacementBackgrounds
import com.echinese.core.data.placement.CloudPlacementConstants
import com.echinese.core.data.placement.CloudPlacementPackageDto
import com.echinese.core.data.placement.CloudPlacementPartDto
import com.echinese.core.data.placement.CloudPlacementQuestionDto
import com.echinese.core.data.placement.CloudPlacementRouteRequestDto
import com.echinese.core.data.placement.CloudPlacementScoreRequestDto
import com.echinese.core.data.placement.CloudPlacementScoreResponseDto
import com.echinese.core.data.placement.CloudPlacementSectionDto
import com.echinese.core.data.placement.PendingPlacementClaimStore
import com.echinese.core.model.account.Session
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlin.random.Random

internal data class PlacementChoiceOptionUi(
    val id: String,
    val letter: String,
    val label: String,
)

internal data class FlattenedCloudQuestion(
    val part: CloudPlacementPartDto,
    val section: CloudPlacementSectionDto,
    val question: CloudPlacementQuestionDto,
    val audioUrl: String?,
)

internal enum class CloudPlacementPhase {
    Loading,
    Error,
    Background,
    Stage1,
    Routing,
    Stage2,
    Scoring,
    Result,
}

internal data class CloudPlacementFlowState(
    val phase: CloudPlacementPhase = CloudPlacementPhase.Loading,
    val pkg: CloudPlacementPackageDto? = null,
    val background: String = CloudPlacementBackgrounds.SOME_STUDY,
    val questionIndex: Int = 0,
    val selectedOptionId: String? = null,
    val stage1Answers: List<CloudPlacementAnswerInputDto> = emptyList(),
    val stage2Answers: List<CloudPlacementAnswerInputDto> = emptyList(),
    val routedBranch: String? = null,
    val submitError: Boolean = false,
    val failedRouteSubmit: Boolean = false,
    val clientAttemptId: String = generatePlacementUuid(),
    val scoreResult: CloudPlacementScoreResponseDto? = null,
) {
    val stage1Questions: List<FlattenedCloudQuestion> = emptyList()
}

internal fun flattenPlacementPart(
    pkg: CloudPlacementPackageDto,
    part: CloudPlacementPartDto,
    api: CloudPlacementApi,
): List<FlattenedCloudQuestion> = buildList {
    for (section in part.sections) {
        for (question in section.questions) {
            val assetId = extractPlacementAudioAssetId(question, part, section)
            val url = assetId?.let { id -> api.mediaUrl(pkg.configId, id).takeIf { it.isNotBlank() } }
            add(FlattenedCloudQuestion(part = part, section = section, question = question, audioUrl = url))
        }
    }
}

internal fun resolveBranchPart(pkg: CloudPlacementPackageDto, branch: String?): CloudPlacementPartDto = when (branch) {
    CloudPlacementConstants.BRANCH_LOW -> pkg.branches.low
    CloudPlacementConstants.BRANCH_HIGH -> pkg.branches.high
    else -> pkg.branches.mid
}

internal fun extractPlacementAudioAssetId(
    question: CloudPlacementQuestionDto,
    part: CloudPlacementPartDto,
    section: CloudPlacementSectionDto,
): String? {
    question.mediaRefs?.firstOrNull { it.kind == "media" && it.id.isNotBlank() }?.id?.let { return it }
    for (mat in question.materials) {
        if (mat.type == "audio") {
            val mediaObj = (mat.publicPayload as? JsonObject)?.get("media") as? JsonObject
            val id = (mediaObj?.get("id") as? JsonPrimitive)?.contentOrNull
            if (!id.isNullOrBlank()) return id
        }
    }
    val rec = part.recording
    val partAudio = rec?.audio?.id?.takeIf { it.isNotBlank() }
    if (partAudio != null && (section.dimension == CloudPlacementConstants.DIM_ORAL || rec.cues.isNotEmpty())) {
        return partAudio
    }
    return null
}

internal fun resolveQuestionPrompt(
    question: CloudPlacementQuestionDto,
    preferredLocale: String,
    uiLocale: String,
): String {
    val map = question.stem.instruction.text
    if (!map.isNullOrEmpty()) {
        val picked = pickCloudLocalizedText(map, preferredLocale)
            .ifBlank { pickCloudLocalizedText(map, uiLocale) }
        if (picked.isNotBlank()) return picked
    }
    return question.stem.instruction.key.orEmpty()
}

internal fun extractChoiceOptions(
    question: CloudPlacementQuestionDto,
    preferredLocale: String,
    uiLocale: String,
): List<PlacementChoiceOptionUi> {
    val payload = question.component.publicPayload as? JsonObject ?: return emptyList()
    val rawOptions = payload["options"] as? JsonArray ?: return emptyList()
    val letters = listOf("A", "B", "C", "D", "E", "F")
    return rawOptions.mapIndexedNotNull { idx, elem ->
        val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
        val id = (obj["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
        val label = when (val textEl = obj["text"]) {
            is JsonPrimitive -> textEl.contentOrNull.orEmpty()
            is JsonObject -> {
                val map = textEl.entries.mapNotNull { (k, v) ->
                    (v as? JsonPrimitive)?.contentOrNull?.let { k to it }
                }.toMap()
                pickCloudLocalizedText(map, preferredLocale).ifBlank { pickCloudLocalizedText(map, uiLocale) }
            }
            else -> ""
        }
        PlacementChoiceOptionUi(
            id = id,
            letter = letters.getOrElse(idx) { (idx + 1).toString() },
            label = label.ifBlank { id },
        )
    }
}

internal fun buildChoiceAnswerDto(
    questionId: String,
    selectedOptionId: String?,
    skipped: Boolean,
    durationMs: Int,
): CloudPlacementAnswerInputDto {
    val response = if (skipped || selectedOptionId.isNullOrBlank()) {
        JsonNull
    } else {
        buildJsonObject {
            put("selectedOptionIds", buildJsonArray { add(JsonPrimitive(selectedOptionId)) })
        }
    }
    return CloudPlacementAnswerInputDto(
        questionId = questionId,
        skipped = skipped || selectedOptionId.isNullOrBlank(),
        response = response,
        durationMs = durationMs.coerceIn(0, 600_000),
    )
}

internal suspend fun submitCloudRoute(
    api: CloudPlacementApi,
    pkg: CloudPlacementPackageDto,
    background: String,
    answers: List<CloudPlacementAnswerInputDto>,
    session: Session?,
): String? {
    val res = api.route(
        request = CloudPlacementRouteRequestDto(
            configId = pkg.configId,
            heritageBackground = background,
            answers = answers,
        ),
        session = session,
    )
    return (res as? CloudAiResult.Success)?.value?.routedBranch
}

internal suspend fun submitCloudScore(
    api: CloudPlacementApi,
    claimStore: PendingPlacementClaimStore?,
    pkg: CloudPlacementPackageDto,
    clientAttemptId: String,
    background: String,
    routedBranch: String,
    allAnswers: List<CloudPlacementAnswerInputDto>,
    locale: String,
    session: Session?,
    nowMs: Long,
): CloudPlacementScoreResponseDto? {
    val res = api.score(
        request = CloudPlacementScoreRequestDto(
            configId = pkg.configId,
            clientAttemptId = clientAttemptId,
            heritageBackground = background,
            routedBranch = routedBranch,
            answers = allAnswers,
            locale = locale,
        ),
        session = session,
    )
    val score = (res as? CloudAiResult.Success)?.value ?: return null
    claimStore?.saveScoreSnapshot(score)
    val claimToken = score.guestClaimToken
    if (score.attemptId == null && !claimToken.isNullOrBlank()) {
        claimStore?.save(
            clientAttemptId = clientAttemptId,
            claimToken = claimToken,
            savedAtMs = nowMs,
        )
    } else if (score.attemptId != null) {
        claimStore?.clear()
    }
    return score
}

internal fun scoreToAttemptSummary(score: CloudPlacementScoreResponseDto): CloudPlacementAttemptSummaryDto? {
    val id = score.attemptId?.takeIf { it.isNotBlank() } ?: return null
    return CloudPlacementAttemptSummaryDto(
        id = id,
        configId = score.configId,
        subject = score.subject,
        heritageBackground = score.heritageBackground,
        routedBranch = score.routedBranch,
        oral = score.oral,
        literacy = score.literacy,
        profileKind = score.profileKind,
        weakEntryIds = score.weakEntryIds,
        recommendedCourseIds = score.recommendedCourses.map { it.courseId },
        completedAt = score.completedAt,
    )
}

internal fun generatePlacementUuid(): String {
    val bytes = Random.Default.nextBytes(16)
    bytes[6] = ((bytes[6].toInt() and 0x0f) or 0x40).toByte()
    bytes[8] = ((bytes[8].toInt() and 0x3f) or 0x80).toByte()
    val hex = "0123456789abcdef"
    val sb = StringBuilder(36)
    for (i in 0 until 16) {
        if (i == 4 || i == 6 || i == 8 || i == 10) sb.append('-')
        val v = bytes[i].toInt() and 0xff
        sb.append(hex[v ushr 4]).append(hex[v and 0x0f])
    }
    return sb.toString()
}
