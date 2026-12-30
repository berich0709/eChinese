package com.echinese.feature.practice.speaking

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.data.learning.CloudSpeakingScenarioDetailV2Dto
import com.echinese.core.data.learning.CloudSpeakingScenarioDto
import com.echinese.core.data.learning.CloudSpeakingTurnDto
import com.echinese.core.data.learning.FinishSpeakingSessionResponseDto
import com.echinese.core.data.learning.SpeakingSessionStartOutcome
import com.echinese.core.data.learning.StartSpeakingSessionRequestDto
import com.echinese.core.data.learning.SubmitSpeakingSessionTurnRequestDto
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal data class SpeakingBubbleUi(
    val fromAi: Boolean,
    val pinyin: String,
    val hanzi: String,
    val translation: String = "",
    val turnIndex: Int = 0,
)

internal data class SpeakingScenarioCardUi(
    val slug: String,
    val category: String,
    val level: String,
    val title: String,
    val subtitle: String,
    val roleName: String = "",
    val culturalLabels: List<String> = emptyList(),
    val targetWords: List<Pair<String, String>> = emptyList(),
    val turns: List<CloudSpeakingTurnDto> = emptyList(),
    val maxTurns: Int = 5,
    val fromV2: Boolean = false,
)

internal data class SpeakingTurnOutcome(
    val hitWordLabels: List<String>,
    val coachFeedback: String,
    val nextTurn: CloudSpeakingTurnDto?,
    val finished: Boolean,
    val finishReport: FinishSpeakingSessionResponseDto? = null,
)

internal suspend fun loadSpeakingScenarioCards(
    repos: Repositories,
    explainLang: LangCode,
    strings: Strings,
): List<SpeakingScenarioCardUi> {
    val v2List = safeSpeakingCall { repos.cloudLearning?.speakingScenarioListV2() }.orEmpty()
    if (v2List.isNotEmpty()) {
        return coroutineScope {
            v2List.map { sum ->
                async {
                    val detail = safeSpeakingCall { repos.cloudLearning?.speakingScenarioDetailV2(sum.slug) }
                    toV2ScenarioCard(sum.slug, sum.targetLevel, sum.title, sum.subtitle, sum.taskGoal, sum.culturalTags, sum.maxTurns, detail, explainLang, strings)
                }
            }.awaitAll()
        }
    }
    return fallbackSpeakingScenarios(strings).map { dto ->
        SpeakingScenarioCardUi(
            slug = dto.id,
            category = dto.category,
            level = dto.level,
            title = dto.title,
            subtitle = dto.subtitle,
            targetWords = dto.targetWords.map { it to it },
            turns = dto.turns,
            maxTurns = dto.turns.size.coerceAtLeast(2),
        )
    }
}

private fun toV2ScenarioCard(
    slug: String,
    targetLevel: String,
    titleMap: Map<String, String>,
    subMap: Map<String, String>,
    goalMap: Map<String, String>,
    culturalTags: List<String>,
    maxTurns: Int,
    detail: CloudSpeakingScenarioDetailV2Dto?,
    explainLang: LangCode,
    s: Strings,
): SpeakingScenarioCardUi {
    val lowerTags = culturalTags.map { it.lowercase() }.toSet()
    val category = when {
        "workplace" in lowerTags -> "work"
        "travel" in lowerTags || "shopping" in lowerTags || "market" in slug -> "travel"
        else -> "daily"
    }
    val culturalLabels = buildList {
        if ("halal-friendly" in lowerTags) add(s["learner.speaking.tag_halal"])
        if ("sea-friendly" in lowerTags) add(s["learner.speaking.tag_sea"])
        if ("metric-units" in lowerTags) add(s["learner.speaking.tag_metric"])
    }
    val levelText = targetLevel.removePrefix("level:").uppercase().replace("HSK30-", "HSK ")
    val opening = detail?.opening
    val quickReplies = detail?.quickChips.orEmpty().map { it.hanzi }.filter { it.isNotBlank() }
    val firstHint = detail?.quickChips?.firstOrNull()?.pinyin.orEmpty()
    val fallbackGreeting = s["learner.speaking.sc.coffee.ai1.hz"]
    val openingTurn = CloudSpeakingTurnDto(
        aiPinyin = opening?.pinyin.orEmpty(),
        aiHanzi = opening?.hanzi?.ifBlank { fallbackGreeting } ?: fallbackGreeting,
        aiTranslation = opening?.translation?.let { normalizedLocalizedText(it)[explainLang] }.orEmpty(),
        quickReplies = quickReplies,
        hint = firstHint,
    )
    val targets = detail?.targetEntries.orEmpty().map { it.entryId to it.headword }.filter { it.second.isNotBlank() }
    val role = detail?.aiRoleName?.let { normalizedLocalizedText(it)[explainLang] }.orEmpty()
    return SpeakingScenarioCardUi(
        slug = slug,
        category = category,
        level = levelText,
        title = normalizedLocalizedText(titleMap)[explainLang].ifBlank { slug },
        subtitle = normalizedLocalizedText(goalMap)[explainLang]
            .ifBlank { normalizedLocalizedText(subMap)[explainLang] },
        roleName = role,
        culturalLabels = culturalLabels,
        targetWords = targets,
        turns = listOf(openingTurn),
        maxTurns = maxTurns.coerceAtLeast(3),
        fromV2 = true,
    )
}

internal data class SpeakingSessionInitResult(
    val sessionId: String? = null,
    val needsVerification: Boolean = false,
)

internal suspend fun tryStartLiveSpeakingSessionDetailed(
    repos: Repositories,
    slug: String,
    locale: LangCode,
): SpeakingSessionInitResult {
    val outcome = safeSpeakingCall {
        repos.cloudLearning?.startSpeakingSession(StartSpeakingSessionRequestDto(scenarioSlug = slug, locale = locale))
    } ?: return SpeakingSessionInitResult()
    return when (outcome) {
        is SpeakingSessionStartOutcome.Started ->
            SpeakingSessionInitResult(sessionId = outcome.response.sessionId.takeIf { it.isNotBlank() })
        is SpeakingSessionStartOutcome.Blocked -> {
            val needVerify = outcome.status == 403 &&
                (outcome.code == "contact_verification_required" || outcome.code == "email_verification_required")
            SpeakingSessionInitResult(sessionId = null, needsVerification = needVerify)
        }
    }
}

internal suspend fun tryStartLiveSpeakingSession(
    repos: Repositories,
    slug: String,
    locale: LangCode,
): String? = tryStartLiveSpeakingSessionDetailed(repos, slug, locale).sessionId

internal suspend fun submitSpeakingReply(
    repos: Repositories,
    sessionId: String?,
    scenario: SpeakingScenarioCardUi,
    turnIndex: Int,
    userText: String,
    chipIndex: Int?,
    usedReplies: Set<String> = emptySet(),
): SpeakingTurnOutcome {
    if (!sessionId.isNullOrBlank()) {
        val req = if (chipIndex != null && chipIndex >= 0) {
            SubmitSpeakingSessionTurnRequestDto(inputMode = "chip", chipIndex = chipIndex, includeAudio = false)
        } else {
            SubmitSpeakingSessionTurnRequestDto(inputMode = "text", text = userText, includeAudio = false)
        }
        val res = safeSpeakingCall { repos.cloudLearning?.submitSpeakingSessionTurn(sessionId, req) }
        if (res != null) {
            val idToWord = scenario.targetWords.toMap()
            val hits = res.hitTargetEntryIds.mapNotNull { idToWord[it] } +
                scenario.targetWords.map { it.second }.filter { it.isNotBlank() && userText.contains(it) }
            val corr = res.aiReply.microCorrection
            val feedback = listOfNotNull(
                corr?.naturalExpression?.takeIf { it.isNotBlank() },
                corr?.tip?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            val isDone = res.status != "active" || res.goalAchieved || res.turnIndex >= scenario.maxTurns
            val finishReport = if (isDone) safeSpeakingCall { repos.cloudLearning?.finishSpeakingSession(sessionId) } else null
            val allUsed = usedReplies + userText
            val remainingChips = scenario.turns.firstOrNull()?.quickReplies.orEmpty().filterNot { it in allUsed }
            val nextTurn = CloudSpeakingTurnDto(
                aiPinyin = res.aiReply.pinyin,
                aiHanzi = res.aiReply.hanzi,
                aiTranslation = res.aiReply.translation,
                quickReplies = remainingChips,
            )
            return SpeakingTurnOutcome(
                hitWordLabels = hits.distinct(),
                coachFeedback = feedback,
                nextTurn = nextTurn.takeIf { it.aiHanzi.isNotBlank() },
                finished = isDone,
                finishReport = finishReport,
            )
        }
    }
    val localHits = scenario.targetWords.map { it.second }.filter { it.isNotBlank() && userText.contains(it) }
    val fallbackNext = scenario.turns.getOrNull(turnIndex + 1)
    return SpeakingTurnOutcome(
        hitWordLabels = localHits,
        coachFeedback = "",
        nextTurn = fallbackNext,
        finished = fallbackNext == null,
    )
}

internal fun fallbackSpeakingScenarios(s: Strings): List<CloudSpeakingScenarioDto> = listOf(
    CloudSpeakingScenarioDto(
        id = "coffee",
        category = "daily",
        level = "HSK 1",
        tag = s["learner.speaking.cat_daily"],
        title = s["learner.speaking.sc.coffee.tab"],
        subtitle = s["learner.speaking.sc.coffee.goal"],
        targetWords = s["learner.speaking.sc.coffee.tw"].split(","),
        turns = listOf(
            CloudSpeakingTurnDto(
                aiPinyin = s["learner.speaking.sc.coffee.ai1.py"],
                aiHanzi = s["learner.speaking.sc.coffee.ai1.hz"],
                aiTranslation = s["learner.speaking.sc.coffee.ai1.tr"],
                quickReplies = listOf(s["learner.speaking.sc.coffee.r1.hz"], s["learner.speaking.sc.coffee.r2.hz"]),
                hint = s["learner.speaking.sc.coffee.r1.py"],
            ),
            CloudSpeakingTurnDto(
                aiPinyin = s["learner.speaking.sc.coffee.ai2.py"],
                aiHanzi = s["learner.speaking.sc.coffee.ai2.hz"],
                aiTranslation = s["learner.speaking.sc.coffee.ai2.tr"],
                quickReplies = listOf(s["learner.speaking.sc.coffee.r3.hz"]),
                hint = s["learner.speaking.sc.coffee.r3.py"],
            ),
        ),
    ),
    CloudSpeakingScenarioDto(
        id = "taxi",
        category = "travel",
        level = "HSK 2",
        tag = s["learner.speaking.cat_travel"],
        title = s["learner.speaking.sc.taxi.tab"],
        subtitle = s["learner.speaking.sc.taxi.goal"],
        targetWords = s["learner.speaking.sc.taxi.tw"].split(","),
        turns = listOf(
            CloudSpeakingTurnDto(
                aiPinyin = s["learner.speaking.sc.taxi.ai1.py"],
                aiHanzi = s["learner.speaking.sc.taxi.ai1.hz"],
                aiTranslation = s["learner.speaking.sc.taxi.ai1.tr"],
                quickReplies = listOf(s["learner.speaking.sc.taxi.r1.hz"]),
                hint = s["learner.speaking.sc.taxi.r1.hz"],
            ),
        ),
    ),
    CloudSpeakingScenarioDto(
        id = "work",
        category = "work",
        level = "HSK 2",
        tag = s["learner.speaking.cat_work"],
        title = s["learner.speaking.sc.work.tab"],
        subtitle = s["learner.speaking.sc.work.goal"],
        targetWords = s["learner.speaking.sc.work.tw"].split(","),
        turns = listOf(
            CloudSpeakingTurnDto(
                aiPinyin = s["learner.speaking.sc.work.ai1.py"],
                aiHanzi = s["learner.speaking.sc.work.ai1.hz"],
                aiTranslation = s["learner.speaking.sc.work.ai1.tr"],
                quickReplies = listOf(s["learner.speaking.sc.work.r1.hz"]),
                hint = s["learner.speaking.sc.work.r1.py"],
            ),
        ),
    ),
)

internal suspend fun <T> safeSpeakingCall(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
