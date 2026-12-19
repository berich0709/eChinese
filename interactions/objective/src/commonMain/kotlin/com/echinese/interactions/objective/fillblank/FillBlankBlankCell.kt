package com.echinese.interactions.objective.fillblank

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.kit.PinyinTextRules

/** 空位的最小宽度（打字空、没有候选的空）。 */
private val BlankMinWidth = 62.dp

/**
 * 句内底线式空位（规范第 4 节）：
 * - 2dp 实底线，不画大圆角框打断句子基线；
 * - 宽度对齐该空最宽候选（用不可见候选叠在一格里量宽，和网页的 sizer 同法）；
 * - 填入后汉字与拼音同主色、居中浮在底线上方；判分后按语义换对错色；
 * - 点空位选中它，点已填的空位取回词（打字空只展示输入内容，不可点）。
 */
@Composable
internal fun BlankCell(
    candidate: FillCandidate?,
    candidates: List<FillCandidate>,
    mark: FillMark,
    selected: Boolean,
    enabled: Boolean,
    pinyinReserved: Boolean,
    blankHeight: Dp,
    selectLabel: String,
    removeLabel: String,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    val underline = when (mark) {
        FillMark.Right -> c.ok
        FillMark.Wrong -> c.bad
        FillMark.None -> if (candidate != null || selected) c.brand else c.ink
    }
    val contentColor = when (mark) {
        FillMark.Right -> c.okDark
        FillMark.Wrong -> c.badDark
        FillMark.None -> if (candidate != null) c.brand else c.ink
    }
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .height(blankHeight)
            .widthIn(min = if (candidates.isEmpty() && candidate == null) BlankMinWidth else 0.dp)
            .blankUnderline(underline)
            .clickable(
                enabled = enabled,
                onClickLabel = if (candidate == null) selectLabel else removeLabel,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (candidates.isNotEmpty()) {
            // 所有候选叠在同一格里量出最大宽度；不显示、不参与无障碍语义。
            Box(Modifier.alpha(0f).clearAndSetSemantics {}) {
                candidates.forEach { option ->
                    BlankValue(
                        label = option.label,
                        pinyin = option.pinyin,
                        color = c.ink,
                        pinyinReserved = pinyinReserved,
                    )
                }
            }
        }
        candidate?.let {
            BlankValue(
                label = it.label,
                pinyin = it.pinyin,
                color = contentColor,
                pinyinReserved = pinyinReserved,
            )
        }
    }
}

/** 示例空：预填答案只读 + 「例」标记，底线下画灰线；不计分、不可点。 */
@Composable
internal fun ExampleBlankCell(prefill: String, pinyinReserved: Boolean, blankHeight: Dp) {
    val t = LocalTokens.current
    val c = t.colors
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .height(blankHeight)
            .blankUnderline(c.line)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (pinyinReserved) Box(Modifier.height(PinyinRowHeight))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                EText(
                    text = prefill,
                    style = SentenceHanziStyle,
                    color = c.ink,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
                Chip(str("fillblank.example"), tone = ChipTone.Grey)
            }
        }
    }
}

/** 空里的文字：拼音在上、汉字在下，同一颜色、水平居中。 */
@Composable
private fun BlankValue(label: String, pinyin: String?, color: Color, pinyinReserved: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (pinyinReserved) {
            Box(Modifier.height(PinyinRowHeight), contentAlignment = Alignment.BottomCenter) {
                PinyinTextRules.display(pinyin)?.let { shown ->
                    EText(
                        text = shown,
                        style = SentencePinyinStyle,
                        color = color,
                        align = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
        EText(
            text = label,
            style = SentenceHanziStyle,
            color = color,
            align = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** 2dp 实底线（不是虚线、不画圆角框）。 */
private fun Modifier.blankUnderline(color: Color): Modifier = drawBehind {
    val stroke = 2.dp.toPx()
    drawLine(
        color = color,
        start = Offset(0f, size.height - stroke / 2f),
        end = Offset(size.width, size.height - stroke / 2f),
        strokeWidth = stroke,
    )
}
