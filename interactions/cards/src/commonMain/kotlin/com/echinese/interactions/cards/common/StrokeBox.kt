package com.echinese.interactions.cards.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

/** 米字格尺寸规则（XLG-CS-5）：≤2 字每格 64dp，>2 字每格 28dp；去掉空白，整串没有字时显示一个空格子。 */
internal data class StrokeBoxSpec(val chars: List<String>, val cell: Dp, val large: Boolean)

internal fun strokeBoxSpec(text: String): StrokeBoxSpec {
    val chars = text.filterNot { it.isWhitespace() }.map { it.toString() }.ifEmpty { listOf("") }
    val large = chars.size <= 2
    return StrokeBoxSpec(chars = chars, cell = if (large) 64.dp else 28.dp, large = large)
}

private val StrokeGridLine = 1.dp
private val StrokeGridDash = 3.dp

/** 大字格（64dp）里的字：约格子的 2/3；小字格（28dp）里的字。 */
private val StrokeCharLargeStyle = TextStyles.HanziM.copy(fontSize = 42.sp, lineHeight = 48.sp)
private val StrokeCharSmallStyle = TextStyles.HanziS.copy(fontSize = 20.sp, lineHeight = 24.sp)

/**
 * 米字格（XLG-CS-5）：每个字一格，外框实线 + 横竖中线与两条对角线共 4 条虚线；只画字，不顶拼音。
 * 与网页真源 StrokeBox 一致；笔顺动画本期不做（规范：法务过审后启用）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StrokeBox(text: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val spec = remember(text) { strokeBoxSpec(text) }
    val gap = if (spec.large) t.spacing.sm else t.spacing.xs
    val charStyle = if (spec.large) StrokeCharLargeStyle else StrokeCharSmallStyle
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        spec.chars.forEach { char ->
            Box(
                modifier = Modifier
                    .size(spec.cell)
                    .background(t.colors.bg)
                    .drawBehind { drawStrokeGrid(t.colors.line) }
                    .border(StrokeGridLine, t.colors.line),
                contentAlignment = Alignment.Center,
            ) {
                if (char.isNotEmpty()) {
                    EText(
                        text = char,
                        style = charStyle,
                        color = t.colors.ink,
                        align = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 米字格参考线：横 / 竖中线 + 两条对角线，虚线。 */
private fun DrawScope.drawStrokeGrid(color: Color) {
    val width = StrokeGridLine.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(StrokeGridDash.toPx(), StrokeGridDash.toPx()))
    drawLine(color, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), width, pathEffect = dash)
    drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), width, pathEffect = dash)
    drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), width, pathEffect = dash)
    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), width, pathEffect = dash)
}
