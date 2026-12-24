package com.echinese.feature.practice.speaking

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learning.CloudSpeakingScenarioDto
import com.echinese.core.data.learning.CloudSpeakingTurnDto
import com.echinese.core.data.learning.CloudSpeakingTurnRequestDto
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import kotlinx.coroutines.CancellationException

internal data class SpeakingBubbleUi(
    val fromAi: Boolean,
    val pinyin: String,
    val hanzi: String,
    val translation: String = "",
)

internal data class SpeakingTurnOutcome(
    val hitTargetWords: List<String>,
    val coachFeedback: String,
    val nextTurn: CloudSpeakingTurnDto?,
    val finished: Boolean,
)

internal suspend fun loadSpeakingScenarios(
    repos: Repositories,
    explainLang: LangCode,
    strings: Strings,
): List<CloudSpeakingScenarioDto> {
    val remote = safeSpeakingCall {
        repos.cloudLearning?.speakingScenarios(category = null, locale = explainLang)?.items
    }
    if (!remote.isNullOrEmpty()) return remote
    return fallbackSpeakingScenarios(strings)
}

internal suspend fun evaluateSpeakingTurn(
    repos: Repositories,
    scenario: CloudSpeakingScenarioDto,
    turnIndex: Int,
    userText: String,
    explainLang: LangCode,
): SpeakingTurnOutcome {
    val remote = safeSpeakingCall {
        repos.cloudLearning?.speakingTurn(
            CloudSpeakingTurnRequestDto(
                scenarioId = scenario.id,
                turnIndex = turnIndex,
                userText = userText,
                locale = explainLang,
            ),
        )
    }
    if (remote != null) {
        return SpeakingTurnOutcome(
            hitTargetWords = remote.hitTargetWords,
            coachFeedback = remote.coachFeedback,
            nextTurn = remote.nextTurn ?: scenario.turns.getOrNull(turnIndex + 1),
            finished = remote.finished || (remote.nextTurn == null && turnIndex + 1 >= scenario.turns.size),
        )
    }
    val localHits = scenario.targetWords.filter { it.isNotBlank() && userText.contains(it) }
    val fallbackNext = scenario.turns.getOrNull(turnIndex + 1)
    return SpeakingTurnOutcome(
        hitTargetWords = localHits,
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
                quickReplies = listOf(
                    s["learner.speaking.sc.coffee.r1.hz"],
                    s["learner.speaking.sc.coffee.r2.hz"],
                ),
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

private suspend fun <T> safeSpeakingCall(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
