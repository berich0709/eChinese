package com.echinese.feature.exam.result

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

private const val GRID_COLUMNS = 10
private val CellHeight = 26.dp
private val BarHeight = 8.dp
private val BarStripe = 6.dp
private val LegendSwatchSize = 10.dp
private val DividerHeight = 1.dp

/** 分部得分卡：每行「中文 · 名称、分数 / 满分、进度条」，待评分分部加 *、黄色虚线标签和斜纹进度条。 */
@Composable
internal fun ResultSectionsCard(sections: List<SectionScoreUi>) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.xs),
    ) {
        Column {
            sections.forEachIndexed { index, section ->
                if (index > 0) Divider()
                SectionScoreRow(section)
            }
        }
    }
}

@Composable
private fun SectionScoreRow(section: SectionScoreUi) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth().padding(vertical = t.spacing.md)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EText(
                text = section.title,
                modifier = Modifier.weight(1f),
                style = TextStyles.Title,
                color = t.colors.ink,
                maxLines = 1,
            )
            if (section.pending) Chip(s["exam.result.pending"], tone = ChipTone.Pend)
            Row(verticalAlignment = Alignment.Bottom) {
                EText(
                    text = if (section.pending) "${section.score}*" else section.score.toString(),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(
                    text = " / ${section.max}",
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
        SectionScoreBar(
            fraction = section.fraction,
            pending = section.pending,
            modifier = Modifier.padding(top = t.spacing.sm),
        )
        if (section.pending) {
            EText(
                text = s["exam.result.pending_note"],
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.muted,
            )
        }
    }
}

/** 深蓝进度条；待评分分部的进度条用金色斜纹表示「AI 临时分」。 */
@Composable
private fun SectionScoreBar(fraction: Float, pending: Boolean, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.pill)
    val safe = fraction.coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(BarHeight).clip(shape).background(t.colors.line, shape)) {
        if (safe > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(safe)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (pending) t.colors.gold else t.colors.exam2, shape)
                    .drawBehind { if (pending) drawPendingStripes(t.colors.goldSoft) },
            )
        }
    }
}

/** 45° 斜纹：金色底上叠浅金色条纹（原型 .bar.pd 的 repeating-linear-gradient）。 */
private fun DrawScope.drawPendingStripes(color: Color) {
    val stripe = BarStripe.toPx()
    val step = stripe * 2f
    var start = -size.height
    while (start < size.width + size.height) {
        drawLine(
            color = color,
            start = Offset(start, size.height),
            end = Offset(start + size.height, 0f),
            strokeWidth = stripe,
            cap = StrokeCap.Butt,
        )
        start += step
    }
}

/** 作答详情卡：图例 + 按分部分组的 10 列题号网格。 */
@Composable
internal fun ResultDetailsCard(sections: List<AnswerSectionUi>) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
                LegendItem(s["exam.result.legend_correct"], AnswerState.Correct)
                LegendItem(s["exam.result.legend_wrong"], AnswerState.Wrong)
                LegendItem(s["exam.result.legend_pending"], AnswerState.Pending)
            }
            sections.forEach { section ->
                EText(
                    text = s.format("exam.result.range", section.title, section.first, section.last),
                    modifier = Modifier.padding(top = t.spacing.md, bottom = t.spacing.sm),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
                AnswerGrid(section.cells)
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, state: AnswerState) {
    val t = LocalTokens.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        Box(
            Modifier
                .size(LegendSwatchSize)
                .clip(RoundedCornerShape(t.radii.xs))
                .background(legendColor(state)),
        )
        EText(text = label, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
    }
}

@Composable
private fun legendColor(state: AnswerState): Color {
    val t = LocalTokens.current
    return when (state) {
        AnswerState.Correct -> t.colors.ok
        AnswerState.Wrong -> t.colors.flame
        AnswerState.Pending -> t.colors.line
    }
}

@Composable
private fun AnswerGrid(cells: List<AnswerCellUi>) {
    val t = LocalTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        cells.chunked(GRID_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                row.forEach { cell -> AnswerCell(cell, Modifier.weight(1f)) }
                repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AnswerCell(cell: AnswerCellUi, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.xs)
    val container = when (cell.state) {
        AnswerState.Correct -> t.colors.ok
        AnswerState.Wrong -> t.colors.flame
        AnswerState.Pending -> t.colors.line
    }
    val content = if (cell.state == AnswerState.Pending) t.colors.muted else t.colors.onBrand
    Box(
        modifier
            .height(CellHeight)
            .clip(shape)
            .background(container, shape),
        contentAlignment = Alignment.Center,
    ) {
        EText(text = cell.number.toString(), style = TextStyles.Micro, color = content, maxLines = 1)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(DividerHeight).background(LocalTokens.current.colors.line))
}
