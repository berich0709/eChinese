package com.echinese.feature.profile.me

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 「提分曲线」卡：近 8 周预计分数折线、首尾变化 Chip、金色虚线及格线。
 * 折线是静态 Canvas（不做持续动画），数据不足两个点时给一句说明；标题与说明都带「估算」。
 */
@Composable
internal fun CurveCard(curve: ScoreCurveUi) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EText(
                    text = s["profile.me.curve.title"],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                curve.delta?.let { delta ->
                    Chip(
                        text = s.format("profile.me.curve.chip", signedInt(delta)),
                        tone = ChipTone.Brand,
                    )
                }
            }
            if (curve.points.size < 2) {
                EText(
                    text = s["profile.me.curve.empty"],
                    style = TextStyles.Body,
                    color = t.colors.muted,
                )
            } else {
                ScoreCurve(curve, Modifier.fillMaxWidth().height(ChartHeight))
            }
            EText(
                text = curve.passLine
                    ?.let { pass -> s.format("profile.me.curve.caption", pass) }
                    ?: s["profile.me.curve.caption_no_pass"],
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
    }
}

/** 简单折线：横轴日期（0–1）、纵轴分数（0–1）；虚线是及格线。 */
@Composable
private fun ScoreCurve(curve: ScoreCurveUi, modifier: Modifier) {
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
        curve.passFraction?.let { pass ->
            val y = padY + height * (1f - pass)
            drawLine(
                color = passColor,
                start = Offset(padX, y),
                end = Offset(padX + width, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
            )
        }
        val path = Path()
        curve.points.forEachIndexed { index, point ->
            val x = padX + width * point.x
            val y = padY + height * (1f - point.y)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = line,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        curve.points.forEach { point ->
            val center = Offset(padX + width * point.x, padY + height * (1f - point.y))
            drawCircle(color = line, radius = 4.dp.toPx(), center = center)
            drawCircle(color = dotCenter, radius = 1.5.dp.toPx(), center = center)
        }
    }
}

private val ChartHeight = 96.dp
