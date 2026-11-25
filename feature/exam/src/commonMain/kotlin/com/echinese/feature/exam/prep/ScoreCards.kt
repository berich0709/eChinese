package com.echinese.feature.exam.prep

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.study.ScoreEstimate

/*
 * 预计分数详情（P21）的卡片：大号总分、听 / 读 / 写分项与题型正确率、近 4 周折线。
 * 折线是静态 Canvas（不做持续动画，MotionLevel 为 Off 时也没有区别）。
 */

/** 大号总分卡：142 / 300 · 及格约 180，下面一行解释估算是怎么来的。 */
@Composable
internal fun ScoreOverviewCard(estimate: ScoreEstimate?) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        if (estimate == null) {
            EText(text = s["exam.prep.score_empty"], style = TextStyles.Body, color = t.colors.muted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    EText(
                        text = formatScore(estimate.total),
                        style = DetailScoreStyle,
                        color = t.colors.brand,
                        maxLines = 1,
                    )
                    EText(
                        text = scoreSuffix(estimate, s),
                        modifier = Modifier.padding(start = t.spacing.xs, bottom = t.spacing.xs),
                        style = TextStyles.Body,
                        color = t.colors.ink2,
                        maxLines = 1,
                    )
                }
                if (estimate.isEstimate) {
                    EText(text = s["exam.prep.score_desc"], style = TextStyles.Small, color = t.colors.muted)
                }
            }
        }
    }
}

/** 「/ 300 · 及格约 180」；没有及格线时只有「/ 300」。 */
private fun scoreSuffix(estimate: ScoreEstimate, strings: Strings): String {
    val max = strings.format("exam.prep.score_max", formatScore(estimate.totalMax))
    val passLine = estimate.passLine ?: return max
    return max + strings["exam.prep.separator"] + strings.format("exam.prep.pass_line", formatScore(passLine))
}

/** 一个分项卡：图标与名称、0–100 分、蓝色进度条、该部分的题型正确率列表（名称 / rate / 权重）。 */
@Composable
internal fun PartScoreCard(part: PartUi) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconBlock(partIcon(part.part), partTint(part.part), partBackground(part.part))
                EText(
                    text = partLabel(part.part, s),
                    modifier = Modifier.weight(1f).padding(start = t.spacing.md),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(
                    text = formatScore(part.score),
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(
                    text = s.format("exam.prep.score_max", 100),
                    modifier = Modifier.padding(start = t.spacing.xs),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
            PartBar(part.fraction)
            part.qtypes.forEach { qtype -> QtypeRateRow(qtype, s) }
        }
    }
}

@Composable
private fun PartBar(fraction: Float) {
    val t = LocalTokens.current
    MiniBar(
        progress = fraction,
        modifier = Modifier.fillMaxWidth(),
        height = 8.dp,
        color = t.colors.blue,
    )
}

/** 一行题型正确率：名称（内容）、rate %、权重 %（考纲）。 */
@Composable
private fun QtypeRateRow(qtype: QtypeRateUi, strings: Strings) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().padding(top = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EText(
            text = qtype.name[strings.lang].ifBlank { qtype.qtypeId },
            modifier = Modifier.weight(1f),
            style = TextStyles.Small,
            color = t.colors.ink2,
            maxLines = 1,
        )
        EText(
            text = strings.format("exam.prep.qtype_rate", qtype.ratePercent),
            style = TextStyles.Label,
            color = t.colors.ink,
            maxLines = 1,
        )
        EText(
            text = strings.format("exam.prep.qtype_weight", qtype.weightPercent),
            style = TextStyles.Micro,
            color = t.colors.muted,
            maxLines = 1,
        )
    }
}

/** 近 4 周预计分数卡：标题、变化量、静态折线（金色虚线是及格线）。 */
@Composable
internal fun HistoryCard(points: List<ScorePointUi>, pass: Float?) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val delta = historyDelta(points)
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EText(
                    text = s["exam.prep.history_title"],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                if (delta != null) {
                    Chip(
                        text = s.format("exam.prep.history_delta", signedGain(delta)),
                        tone = ChipTone.Brand,
                    )
                }
            }
            if (points.isEmpty()) {
                EText(text = s["exam.prep.history_empty"], style = TextStyles.Body, color = t.colors.muted)
            } else {
                ScoreLineChart(points, pass, Modifier.fillMaxWidth().height(ChartHeight))
            }
        }
    }
}

/** 简单折线：横轴日期（0–1）、纵轴分数（0–1）；不播放动画。 */
@Composable
private fun ScoreLineChart(points: List<ScorePointUi>, pass: Float?, modifier: Modifier) {
    val t = LocalTokens.current
    val line = t.colors.brand
    val grid = t.colors.line
    val passColor = t.colors.gold
    val dotCenter = t.colors.card
    Canvas(modifier) {
        val padX = 6.dp.toPx()
        val padY = 8.dp.toPx()
        val width = size.width - padX * 2
        val height = size.height - padY * 2
        if (width <= 0f || height <= 0f) return@Canvas
        for (index in 0..2) {
            val y = padY + height * index / 2f
            drawLine(grid, Offset(padX, y), Offset(padX + width, y), strokeWidth = 1.dp.toPx())
        }
        if (pass != null) {
            val y = padY + height * (1f - pass)
            drawLine(
                color = passColor,
                start = Offset(padX, y),
                end = Offset(padX + width, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
            )
        }
        if (points.size > 1) {
            val path = Path()
            points.forEachIndexed { index, point ->
                val x = padX + width * point.x
                val y = padY + height * (1f - point.y)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = line,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        points.forEach { point ->
            val center = Offset(padX + width * point.x, padY + height * (1f - point.y))
            drawCircle(color = line, radius = 4.dp.toPx(), center = center)
            drawCircle(color = dotCenter, radius = 1.5.dp.toPx(), center = center)
        }
    }
}

private val DetailScoreStyle = TextStyles.PageTitle.copy(
    fontSize = 40.sp,
    lineHeight = 42.sp,
    fontWeight = FontWeight.Black,
)
private val ChartHeight = 120.dp
