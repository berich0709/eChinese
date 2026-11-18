package com.echinese.interactions.objective.fillblank

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState

/** 原型 .blank：高 56dp、最小宽 62dp、底部 3dp 线。 */
private val BlankHeight = 56.dp
private val BlankMinWidth = 62.dp

/**
 * 选词填空的界面：带空槽的句子卡片 + 候选词区。
 * 未填完的作答保存在插件本地状态 [draft] 里；全部填满才通过 [StepHost.onResponse] 上报，
 * 检查后只读显示引擎回来的 [StepUiState.response]。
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
    val accepted = remember(state.result, showResult) {
        if (showResult) FillBlankLogic.acceptedAnswers(state.result) else emptyList()
    }
    // 当前选中的空：默认第一道空；填完自动跳到下一个空。每题换 payload，不会串题。
    var selected by remember(payload) {
        mutableStateOf(FillBlankLogic.firstEmptyIndex(payload, shownResponse))
    }
    val placeLabel = str("fillblank.place")
    val selectLabel = str("fillblank.select")
    val removeLabel = str("fillblank.remove")

    Column(Modifier.fillMaxWidth()) {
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
                    selected = selected.takeIf { answering && payload.blankCount > 1 },
                    accepted = accepted,
                    showResult = showResult,
                    answering = answering,
                    pinyinDisplay = host.pinyinDisplay,
                    selectLabel = selectLabel,
                    removeLabel = removeLabel,
                    onBlankClick = { index ->
                        if (answering) {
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
                    },
                )
                TranslationLine(payload.translation, host.explainLang)
            }
        }
        Spacer(Modifier.height(t.spacing.xxl))
        CandidateBank(
            candidates = FillBlankLogic.available(payload, shownResponse),
            enabled = answering,
            placeLabel = placeLabel,
            onClick = { candidate ->
                if (answering) {
                    val index = selected ?: FillBlankLogic.firstEmptyIndex(payload, draft)
                    if (index != null) {
                        val next = FillBlankLogic.fill(draft, payload, index, candidate.id)
                        if (next != null) {
                            draft = next
                            host.onResponse(FillBlankLogic.completeResponse(payload, next))
                            selected = FillBlankLogic.nextEmptyIndex(payload, next, index)
                        }
                    }
                }
            },
        )
    }
}

/** 逐字排版，空槽和汉字在同一行，底部对齐（原型 .fsent）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentenceRow(
    payload: FillBlankPayload,
    blanks: List<String?>,
    selected: Int?,
    accepted: List<Set<String>>,
    showResult: Boolean,
    answering: Boolean,
    pinyinDisplay: String,
    selectLabel: String,
    removeLabel: String,
    onBlankClick: (Int) -> Unit,
) {
    val byId = remember(payload) { payload.candidates.associateBy { it.id } }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        payload.sentence.forEach { part ->
            when (part) {
                is FillSentenceChar -> SentenceChar(part, pinyinDisplay)
                is FillSentenceBlank -> {
                    val candidate = blanks.getOrNull(part.index)?.let(byId::get)
                    val mark = if (showResult) {
                        FillBlankLogic.mark(
                            blanks.getOrNull(part.index),
                            accepted.getOrNull(part.index).orEmpty(),
                        )
                    } else {
                        FillMark.None
                    }
                    BlankCell(
                        candidate = candidate,
                        mark = mark,
                        selected = selected == part.index,
                        enabled = answering,
                        selectLabel = selectLabel,
                        removeLabel = removeLabel,
                        onClick = { onBlankClick(part.index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SentenceChar(char: FillSentenceChar, pinyinDisplay: String) {
    val t = LocalTokens.current
    val pinyin = pinyinFor(char, pinyinDisplay)
    val reserve = reservesPinyinLine(char, pinyinDisplay)
    Column(Modifier.widthIn(min = 38.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (reserve) {
            Box(Modifier.height(PinyinRowHeight), contentAlignment = Alignment.BottomCenter) {
                if (pinyin != null) {
                    EText(
                        text = pinyin,
                        style = SentencePinyinStyle,
                        color = t.colors.muted,
                        align = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
        EText(
            text = char.text,
            style = SentenceHanziStyle,
            color = t.colors.ink,
            align = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/**
 * 一个空：空着时虚线，填入后显示候选词小卡片（原型 .blank .wchip），点一下取回。
 * 检查后按 per_blank 的标准答案把空线和小卡片换成对错色。
 */
@Composable
private fun BlankCell(
    candidate: FillCandidate?,
    mark: FillMark,
    selected: Boolean,
    enabled: Boolean,
    selectLabel: String,
    removeLabel: String,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.sm)
    val line = when (mark) {
        FillMark.Right -> c.ok
        FillMark.Wrong -> c.bad
        FillMark.None -> c.brand
    }
    val dashed = candidate == null
    Box(
        Modifier
            .padding(horizontal = 4.dp)
            .height(BlankHeight)
            .widthIn(min = BlankMinWidth)
            .then(if (selected) Modifier.background(c.brandSoft, shape) else Modifier)
            .drawBehind {
                val stroke = 3.dp.toPx()
                drawLine(
                    color = line,
                    start = Offset(0f, size.height - stroke / 2f),
                    end = Offset(size.width, size.height - stroke / 2f),
                    strokeWidth = stroke,
                    pathEffect = if (dashed) {
                        PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                    } else {
                        null
                    },
                )
            }
            .clickable(
                enabled = enabled,
                onClickLabel = if (candidate == null) selectLabel else removeLabel,
                onClick = onClick,
            )
            .padding(start = 2.dp, end = 2.dp, bottom = 4.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (candidate != null) SlotChip(candidate, mark)
    }
}

/** 空里的候选词小卡片：白底、2dp 描边、3dp 底边、md 圆角。 */
@Composable
private fun SlotChip(candidate: FillCandidate, mark: FillMark) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.md)
    val border = when (mark) {
        FillMark.Right -> c.ok
        FillMark.Wrong -> c.bad
        FillMark.None -> c.line
    }
    val background = when (mark) {
        FillMark.Right -> c.okBg
        FillMark.Wrong -> c.badBg
        FillMark.None -> c.card
    }
    val content = when (mark) {
        FillMark.Right -> c.okDark
        FillMark.Wrong -> c.badDark
        FillMark.None -> c.ink
    }
    Box(
        Modifier
            .padding(bottom = 3.dp)
            .drawBehind {
                drawRoundRect(
                    color = border,
                    topLeft = Offset(0f, 3.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(t.radii.md.toPx()),
                )
            }
            .clip(shape)
            .background(background, shape)
            .border(2.dp, border, shape)
            .widthIn(min = 46.dp)
            .padding(horizontal = 10.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EText(candidate.text, style = TextStyles.HanziS, color = content, maxLines = 1)
            candidate.pinyin?.let {
                EText(it, style = TextStyles.Micro, color = c.muted, maxLines = 1)
            }
        }
    }
}

/** 候选词区（原型 .fchips）：已填进空里的词从这里移走，取回后回到这里。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CandidateBank(
    candidates: List<FillCandidate>,
    enabled: Boolean,
    placeLabel: String,
    onClick: (FillCandidate) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        candidates.forEach { candidate ->
            CandidateChip(candidate, enabled, placeLabel) { onClick(candidate) }
        }
    }
}

/** 候选词卡片（原型 .wchip）：白底、2dp 描边、3dp 底边，汉字 + 拼音两行。 */
@Composable
private fun CandidateChip(
    candidate: FillCandidate,
    enabled: Boolean,
    placeLabel: String,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val radius = t.radii.md
    val shape = RoundedCornerShape(radius)
    Box(
        Modifier
            .padding(bottom = 3.dp)
            .drawBehind {
                drawRoundRect(
                    color = t.colors.line,
                    topLeft = Offset(0f, 3.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(radius.toPx()),
                )
            }
            .clip(shape)
            .background(t.colors.card, shape)
            .border(2.dp, t.colors.line, shape)
            .clickable(enabled = enabled, onClickLabel = placeLabel, onClick = onClick)
            .widthIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EText(candidate.text, style = TextStyles.HanziS, maxLines = 1)
            candidate.pinyin?.let {
                EText(it, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
            }
        }
    }
}

/** 译文是内容数据（跟随讲解语言），不是界面文案。 */
@Composable
private fun TranslationLine(translation: LocalizedText?, explainLang: LangCode) {
    val text = translation?.get(explainLang)?.trim().orEmpty()
    if (text.isEmpty()) return
    val t = LocalTokens.current
    Spacer(Modifier.height(t.spacing.md))
    EText(
        text = text,
        style = TextStyles.Body,
        color = t.colors.muted,
        align = TextAlign.Center,
    )
}
