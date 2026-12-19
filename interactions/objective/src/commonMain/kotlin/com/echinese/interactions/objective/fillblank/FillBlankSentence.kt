package com.echinese.interactions.objective.fillblank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.kit.PinyinLabel

/** 逐字排版，空槽和汉字在同一行，底部对齐（原型 .fsent）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SentenceRow(
    payload: FillBlankPayload,
    blanks: List<String?>,
    selected: Int?,
    marks: List<FillMark>,
    answering: Boolean,
    pinyinDisplay: String,
    selectLabel: String,
    removeLabel: String,
    onBlankClick: (Int) -> Unit,
) {
    val pinyinReserved = pinyinDisplay != "off"
    val blankHeight = if (pinyinReserved) FillBlankCellHeight else SentenceHanziLineHeight
    val units = remember(payload.sentence) { fillSentenceWrapUnits(payload.sentence) }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        units.forEach { unit ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                unit.forEach { part ->
                    when (part) {
                        is FillSentenceChar -> SentenceChar(part, pinyinDisplay)
                        is FillSentenceBlank -> {
                            if (part.example) {
                                // 示例空只读：预填答案 + 「例」标记，不进入作答、不标对错。
                                ExampleBlankCell(
                                    prefill = part.prefill.orEmpty(),
                                    pinyinReserved = pinyinReserved,
                                    blankHeight = blankHeight,
                                )
                            } else {
                                BlankCell(
                                    candidate = displayCandidate(payload, part, blanks.getOrNull(part.index)),
                                    candidates = candidatesForBlank(payload, part),
                                    mark = marks.getOrNull(part.index) ?: FillMark.None,
                                    selected = !part.isInputMode && selected == part.index,
                                    enabled = answering && !part.isInputMode,
                                    pinyinReserved = pinyinReserved,
                                    blankHeight = blankHeight,
                                    selectLabel = selectLabel,
                                    removeLabel = removeLabel,
                                    onClick = { onBlankClick(part.index) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 空里要显示的内容：打字空显示输入文字，select / bank 空把候选 id 换成候选词。 */
private fun displayCandidate(
    payload: FillBlankPayload,
    blank: FillSentenceBlank,
    value: String?,
): FillCandidate? {
    if (value == null) return null
    if (blank.isInputMode) return FillCandidate(id = "", text = value)
    return payload.candidateById(value) ?: FillCandidate(id = value, text = value)
}

/** 这个空的可选候选：宽度对齐最宽候选时用它（示例空、打字空不参与）。 */
private fun candidatesForBlank(payload: FillBlankPayload, blank: FillSentenceBlank): List<FillCandidate> {
    if (blank.isInputMode) return emptyList()
    return when {
        !payload.isCloze -> payload.candidates
        blank.mode == FillBlankMode.Select -> blank.candidates
        blank.mode == FillBlankMode.Bank -> payload.bank
        else -> emptyList()
    }
}

@Composable
private fun SentenceChar(char: FillSentenceChar, pinyinDisplay: String) {
    val t = LocalTokens.current
    val pinyin = pinyinFor(char, pinyinDisplay)
    val reserve = reservesPinyinLine(char, pinyinDisplay)
    Column(
        modifier = if (char.isPunctuation) Modifier else Modifier.width(38.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (reserve) {
            Box(Modifier.height(PinyinRowHeight), contentAlignment = Alignment.BottomCenter) {
                if (pinyin != null) {
                    PinyinLabel(
                        text = pinyin,
                        style = SentencePinyinStyle,
                        color = t.colors.muted,
                        fitWidth = 40.dp,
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

/** 译文是内容数据（跟随讲解语言），不是界面文案。 */
@Composable
internal fun TranslationLine(translation: LocalizedText?, explainLang: LangCode) {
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
