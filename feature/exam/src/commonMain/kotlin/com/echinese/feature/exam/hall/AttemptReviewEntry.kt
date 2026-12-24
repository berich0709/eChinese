package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerRadiusMd
import com.echinese.core.designsystem.components.learner.LearnerSoftCard
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.AiSlot
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.reflect.KClass

/**
 * Web `#/attempts/:attemptId/review` 模考逐题解析回看页（沉浸态 `shellMode = Immersive`）：
 * 传入真实后端 `attemptId / questionId / pointId` 元数据，由 `ShellAiSlotHost` 触发 `POST /v1/learning/ai/question-explain`。
 */
class AttemptReviewEntry(
    private val repos: Repositories,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.AttemptReviewRoute::class
    override val fullScreen: Boolean = true
    override val shellMode: ScreenShellMode = ScreenShellMode.Immersive
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val reviewRoute = route as Route.AttemptReviewRoute
        val explainLang = LocalExplainLang.current
        InterceptBack { nav.back() }
        val state by produceState(
            initialValue = AttemptReviewUiState(),
            key1 = repos,
            key2 = reviewRoute.paperId,
            key3 = reviewRoute.attemptId to explainLang,
        ) {
            value = loadAttemptReviewState(repos, reviewRoute.paperId, reviewRoute.attemptId, explainLang)
        }
        AttemptReviewScreen(
            state = state,
            initialNumber = reviewRoute.questionNumber ?: 1,
            onBack = nav::back,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttemptReviewScreen(
    state: AttemptReviewUiState,
    initialNumber: Int,
    onBack: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current

    var currentIdx by remember(state.questions.size, initialNumber) {
        val target = (initialNumber - 1).coerceIn(0, (state.questions.size - 1).coerceAtLeast(0))
        mutableStateOf(target)
    }
    var onlyWrong by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }
    var aiOpen by remember(currentIdx) { mutableStateOf(false) }
    val wrongIndices = remember(state.questions) {
        state.questions.mapIndexedNotNull { idx, q ->
            if (q.outcome != ReviewOutcome.Correct) idx else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.card)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LearnerBackLink(text = s["learner.exam.review_back_report"], onClick = onBack)
            if (state.questions.isNotEmpty()) {
                LearnerPillCta(
                    text = s["learner.exam.review_sheet"],
                    style = if (sheetOpen) LearnerPillStyle.Soft else LearnerPillStyle.Outline,
                    onClick = { sheetOpen = !sheetOpen },
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))

        if (!state.loaded) return@Column
        if (state.questions.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                LearnerSurfaceCard {
                    EText(text = s["learner.exam.review_empty"], style = TextStyles.Body, color = c.muted)
                }
            }
            return@Column
        }

        val current = state.questions[currentIdx.coerceIn(0, state.questions.lastIndex)]
        val partTabs = remember(state.questions) {
            state.questions.mapIndexed { idx, q -> idx to q }.groupBy { it.second.partIndex }.map { (pIdx, list) ->
                Triple(pIdx, list.first().second.partKind, list.first().first)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "wrong_filter") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LearnerFilterPill(
                        text = s.format("learner.exam.filter_all_q", state.questions.size),
                        active = !onlyWrong,
                        small = true,
                        onClick = { onlyWrong = false },
                    )
                    if (wrongIndices.isNotEmpty()) {
                        LearnerFilterPill(
                            text = s.format("learner.exam.filter_wrong_q", wrongIndices.size),
                            active = onlyWrong,
                            small = true,
                            onClick = {
                                onlyWrong = true
                                if (currentIdx !in wrongIndices) currentIdx = wrongIndices.first()
                            },
                        )
                    }
                }
            }

            if (partTabs.size > 1) {
                item(key = "parts") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        partTabs.forEach { (pIdx, pKind, firstQuestionIdx) ->
                            LearnerFilterPill(
                                text = resolvePartTitle(pKind, pIdx, s),
                                active = current.partIndex == pIdx,
                                small = true,
                                onClick = { currentIdx = firstQuestionIdx },
                            )
                        }
                    }
                }
            }

            if (sheetOpen) {
                item(key = "sheet") {
                    LearnerSurfaceCard(gap = 10.dp) {
                        EText(
                            text = s["learner.exam.review_sheet"],
                            style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                            color = c.ink,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.questions.forEachIndexed { idx, q ->
                                val active = idx == currentIdx
                                val (bg, fg) = when (q.outcome) {
                                    ReviewOutcome.Correct -> c.okBg to c.okDark
                                    ReviewOutcome.Partial -> c.goldSoft to c.goldDark
                                    ReviewOutcome.Incorrect -> c.badBg to c.badDark
                                    ReviewOutcome.Unanswered -> c.sunken to c.ink2
                                }
                                val cellShape = RoundedCornerShape(LearnerRadiusMd)
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(cellShape)
                                        .background(bg, cellShape)
                                        .border(if (active) 2.dp else 1.dp, if (active) c.brand else c.lineSubtle, cellShape)
                                        .clickable(role = Role.Button) {
                                            currentIdx = idx
                                            sheetOpen = false
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EText(text = q.number.toString(), style = TextStyles.Small.copy(fontWeight = FontWeight.Bold), color = fg)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "question") {
                ReviewQuestionCard(current, state.questions.size)
            }

            item(key = "teacher_grading") {
                AttemptReviewGradingCard(current)
            }

            item(key = "explanation") {
                val exp = current.explanation?.get(explainLang)?.takeIf { it.isNotBlank() }
                    ?: current.explanation?.get(s.lang)?.takeIf { it.isNotBlank() }
                LearnerSoftCard(gap = 10.dp) {
                    EText(
                        text = s["learner.exam.review_explanation"],
                        style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                        color = c.brandInk,
                    )
                    EText(
                        text = exp ?: s["learner.exam.review_no_explanation"],
                        style = TextStyles.Small,
                        color = c.ink,
                    )
                    LearnerPillCta(
                        text = s[if (aiOpen) "learner.exam.review_hide_ai" else "learner.exam.review_ask_ai"],
                        style = LearnerPillStyle.Outline,
                        onClick = { aiOpen = !aiOpen },
                    )
                    if (aiOpen) {
                        val payload = remember(current.itemId, current.pointId, state.attemptId) {
                            buildJsonObject {
                                put("questionId", current.itemId)
                                put("itemId", current.itemId)
                                put("pointId", current.pointId)
                                state.attemptId?.let { put("attemptId", it) }
                            }
                        }
                        AiSlot(slot = AiSlots.STEP_AFTER_ANSWER, payload = payload)
                    }
                }
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
        val prevTarget = if (onlyWrong) wrongIndices.lastOrNull { it < currentIdx } else (currentIdx - 1).takeIf { it >= 0 }
        val nextTarget = if (onlyWrong) wrongIndices.firstOrNull { it > currentIdx } else (currentIdx + 1).takeIf { it <= state.questions.lastIndex }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.card)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LearnerPillCta(
                text = s[if (onlyWrong) "learner.exam.prev_wrong" else "learner.exam.review_prev"],
                style = LearnerPillStyle.Outline,
                enabled = prevTarget != null,
                modifier = Modifier.weight(1f),
                onClick = { if (prevTarget != null) currentIdx = prevTarget },
            )
            LearnerPillCta(
                text = s[if (onlyWrong) "learner.exam.next_wrong" else "learner.exam.review_next"],
                style = LearnerPillStyle.Solid,
                enabled = nextTarget != null,
                modifier = Modifier.weight(1f),
                onClick = { if (nextTarget != null) currentIdx = nextTarget },
            )
        }
    }
}

@Composable
private fun ReviewQuestionCard(current: ReviewQuestionUi, totalCount: Int? = null) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    LearnerSurfaceCard(gap = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EText(
                text = if (totalCount != null) {
                    s.format("learner.exam.review_question_no", current.number, totalCount)
                } else {
                    "#${current.number}"
                },
                style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                color = c.muted,
            )
            val (tagKey, tone) = when (current.outcome) {
                ReviewOutcome.Correct -> "learner.exam.review_correct" to LearnerTagTone.Green
                ReviewOutcome.Partial -> "learner.exam.review_partial" to LearnerTagTone.Gold
                ReviewOutcome.Incorrect -> "learner.exam.review_incorrect" to LearnerTagTone.Danger
                ReviewOutcome.Unanswered -> "learner.exam.review_unanswered" to LearnerTagTone.Neutral
            }
            LearnerSoftTag(text = s[tagKey], tone = tone)
        }

        current.instruction?.get(s.lang)?.takeIf { it.isNotBlank() }?.let { inst ->
            EText(text = inst, style = TextStyles.Small, color = c.ink2)
        }
        current.stemLines.forEach { line ->
            EText(text = line, style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold), color = c.ink)
        }
        if (current.options.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                current.options.forEach { opt ->
                    val optShape = RoundedCornerShape(LearnerRadiusLg)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(optShape)
                            .background(c.bg, optShape)
                            .border(1.dp, c.lineSubtle, optShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        EText(text = opt, style = TextStyles.Body, color = c.ink)
                    }
                }
            }
        }
        current.answerSummary?.let { ans ->
            EText(
                text = s.format("learner.exam.correct_answer_label", ans),
                style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                color = c.ok,
            )
        }
        if (current.transcriptLines.isNotEmpty()) {
            val trShape = RoundedCornerShape(LearnerRadiusLg)
            Column(
                modifier = Modifier.fillMaxWidth().clip(trShape).background(c.sunken, trShape).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EText(text = s["learner.exam.review_transcript"], style = TextStyles.Small.copy(fontWeight = FontWeight.Bold), color = c.ink2)
                current.transcriptLines.forEach { line -> EText(text = line, style = TextStyles.Small, color = c.ink) }
            }
        }
    }
}
