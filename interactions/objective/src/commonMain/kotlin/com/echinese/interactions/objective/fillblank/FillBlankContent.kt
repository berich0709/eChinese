package com.echinese.interactions.objective.fillblank

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState

/**
 * 选词 / 打字填空的界面：带空槽的句子卡片 + 打字输入框 + 候选词区。
 * 点选空从候选区取词，打字空在句子下方输入；未填完的作答保存在插件本地状态 [draft] 里，
 * 全部计分空填满才通过 [StepHost.onResponse] 上报，检查后只读显示引擎回来的 [StepUiState.response]。
 *
 * cloze 布局：共享词库在句子卡片下方、候选可复用（已用次数角标）；点中哪个 select 空，
 * 它自己的候选才显示在句子卡片里；示例空在句子里预填文字、不可操作。
 */
@Composable
internal fun FillBlankContent(
    payload: FillBlankPayload,
    state: StepUiState<FillBlankResponse>,
    host: StepHost,
) {
    val t = LocalTokens.current
    val answering = state.phase == StepPhase.Answering
    val showResult = !answering && host.mode != StepMode.Exam
    // 作答中的草稿由插件自己保存：引擎在未填完时收到的是 null，不能用它回填界面。
    var draft by remember(payload) { mutableStateOf(state.response) }
    val shownResponse = if (answering) draft else state.response
    val blanks = remember(payload, shownResponse) { FillBlankLogic.blanks(payload, shownResponse) }
    val accepted = remember(state.result, showResult, payload) {
        if (showResult && !payload.isCloze) FillBlankLogic.acceptedAnswers(state.result) else emptyList()
    }
    val results = remember(state.result, showResult, payload) {
        if (showResult && !payload.isCloze) FillBlankLogic.blankResults(state.result) else emptyList()
    }
    val expectedById = remember(state.result, showResult, payload) {
        if (showResult && payload.isCloze) FillBlankLogic.expectedById(state.result) else emptyMap()
    }
    val resultsById = remember(state.result, showResult, payload) {
        if (showResult && payload.isCloze) FillBlankLogic.resultsById(state.result) else emptyMap()
    }
    val marks = remember(blanks, accepted, results, expectedById, resultsById, showResult, payload) {
        if (!showResult) {
            emptyList()
        } else {
            blanks.indices.map { index ->
                if (payload.isCloze) {
                    val blank = payload.blankAt(index)
                    if (blank == null || blank.example) {
                        FillMark.None
                    } else {
                        val id = blank.id
                        val correct = id?.let { resultsById[it] }
                        val expected = id?.let { expectedById[it] }?.let { setOf(it) }.orEmpty()
                        FillBlankLogic.mark(blanks.getOrNull(index), expected, correct)
                    }
                } else {
                    FillBlankLogic.mark(
                        answer = blanks.getOrNull(index),
                        accepted = accepted.getOrNull(index).orEmpty(),
                        correct = results.getOrNull(index),
                    )
                }
            }
        }
    }
    // 当前选中的空：默认第一道点选空；填完自动跳到下一个空。每题换 payload，不会串题。
    var selected by remember(payload) {
        mutableStateOf(FillBlankLogic.firstEmptyIndex(payload, shownResponse))
    }
    val placeLabel = str("fillblank.place")
    val selectLabel = str("fillblank.select")
    val removeLabel = str("fillblank.remove")
    // 只有打字空时句子没有可展示的内容（input 组件的单空形态）：直接显示输入框。
    val showSentence = payload.sentence.any { part ->
        part is FillSentenceChar || (part is FillSentenceBlank && (!part.isInputMode || part.example))
    }
    val hasTyping = payload.inputBlankIndices.isNotEmpty()
    val hasPoolCandidates = payload.candidates.isNotEmpty()
    val hasBank = payload.isCloze && payload.bank.isNotEmpty()
    val poolCandidates = remember(payload, shownResponse) { FillBlankLogic.available(payload, shownResponse) }
    val usedCounts = remember(payload, shownResponse) { FillBlankLogic.usedCounts(payload, shownResponse) }
    // select 空只在点中它自己时显示它的候选；候选区与词库分开（留在句子卡片里）。
    val selectedBlank = selected?.let { payload.blankAt(it) }
        ?.takeIf { answering && it.mode == FillBlankMode.Select && !it.example }
    val showSelection = answering && (payload.selectBlankCount > 1 || payload.isCloze)

    fun report(next: FillBlankResponse) {
        draft = next
        host.onResponse(FillBlankLogic.completeResponse(payload, next))
    }

    Column(Modifier.fillMaxWidth()) {
        if (showSentence) {
            ECard(
                modifier = Modifier.fillMaxWidth(),
                raised = true,
                radius = t.radii.xxl,
                padding = PaddingValues(horizontal = t.spacing.sm, vertical = t.spacing.lg),
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    SentenceRow(
                        payload = payload,
                        blanks = blanks,
                        selected = selected.takeIf { showSelection },
                        marks = marks,
                        answering = answering,
                        pinyinDisplay = host.pinyinDisplay,
                        selectLabel = selectLabel,
                        removeLabel = removeLabel,
                        onBlankClick = { index ->
                            if (answering) {
                                val blank = payload.blankAt(index)
                                if (blank != null && !blank.example && !blank.isInputMode) {
                                    selected = index
                                    if (blanks.getOrNull(index) != null) {
                                        val next = FillBlankLogic.clear(draft, payload, index)
                                        if (next != null) {
                                            draft = next
                                            // 取回一个词后一定不完整（之前完整时少了一个空）。
                                            host.onResponse(null)
                                        }
                                    }
                                }
                            }
                        },
                    )
                    TranslationLine(payload.translation, host.explainLang)
                    if (selectedBlank != null && selectedBlank.candidates.isNotEmpty()) {
                        Spacer(Modifier.height(t.spacing.lg))
                        if (payload.blankCount > 1) {
                            EText(
                                text = LocalStrings.current.format("fillblank.blank", payload.gradedOrdinalOf(selectedBlank.index)),
                                style = TextStyles.Small,
                                color = t.colors.muted,
                            )
                            Spacer(Modifier.height(t.spacing.xs))
                        }
                        FillBlankCandidateBank(
                            candidates = selectedBlank.candidates,
                            host = host,
                            enabled = answering,
                            placeLabel = placeLabel,
                        ) { candidate ->
                            if (answering) {
                                val next = FillBlankLogic.fill(draft, payload, selectedBlank.index, candidate.id)
                                if (next != null) {
                                    report(next)
                                    selected = FillBlankLogic.nextEmptyIndex(payload, next, selectedBlank.index)
                                }
                            }
                        }
                    }
                }
            }
            if (hasTyping || hasPoolCandidates || hasBank) Spacer(Modifier.height(t.spacing.xxl))
        }
        if (hasTyping) {
            FillBlankTypingFields(
                payload = payload,
                blanks = blanks,
                answering = answering,
                marks = marks,
                onChange = { index, text ->
                    val next = FillBlankLogic.setText(draft, payload, index, text)
                    if (next != null) report(next)
                },
            )
            if (hasPoolCandidates || hasBank) Spacer(Modifier.height(t.spacing.xxl))
        }
        if (hasPoolCandidates) {
            FillBlankCandidateBank(
                candidates = poolCandidates,
                host = host,
                enabled = answering,
                placeLabel = placeLabel,
            ) { candidate ->
                if (answering) {
                    val index = selected ?: FillBlankLogic.firstEmptyIndex(payload, draft)
                    if (index != null) {
                        val next = FillBlankLogic.fill(draft, payload, index, candidate.id)
                        if (next != null) {
                            report(next)
                            selected = FillBlankLogic.nextEmptyIndex(payload, next, index)
                        }
                    }
                }
            }
        }
        if (hasBank) {
            FillBlankCandidateBank(
                candidates = payload.bank,
                host = host,
                enabled = answering,
                placeLabel = placeLabel,
                usedCounts = usedCounts,
            ) { candidate ->
                val target = selected?.let { payload.blankAt(it) }
                    ?.takeIf { it.mode == FillBlankMode.Bank && !it.example }
                if (answering && target != null) {
                    val next = FillBlankLogic.fill(draft, payload, target.index, candidate.id)
                    if (next != null) {
                        report(next)
                        selected = FillBlankLogic.nextEmptyIndex(payload, next, target.index)
                    }
                }
            }
        }
    }
}
