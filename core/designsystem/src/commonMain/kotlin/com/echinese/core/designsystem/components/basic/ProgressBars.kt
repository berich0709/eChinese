package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.tokens.LocalTokens

/** 进度统一用 0f–1f；越界和 NaN 都收敛到合法区间，避免把非法数据画到屏幕上。 */
internal fun progressFraction(progress: Float): Float =
    if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)

/**
 * 课时顶部进度条（原型 .lbar）：14dp 高、轨道 line、进度 brand，
 * 进度条内部有一条 3dp 高的白色高光（左右各留 8dp）。
 */
@Composable
fun LinearBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    color: Color = LocalTokens.current.colors.brand,
    trackColor: Color = LocalTokens.current.colors.line,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.pill)
    val fraction = progressFraction(progress)
    val highlight = t.colors.onBrand.copy(alpha = 0.35f)
    Box(modifier.fillMaxWidth().height(height).clip(shape).background(trackColor, shape)) {
        if (fraction > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(color, shape)
                    .drawBehind {
                        val inset = 8.dp.toPx()
                        val barHeight = 3.dp.toPx()
                        val highlightWidth = size.width - inset * 2
                        if (highlightWidth > 0f) {
                            drawRoundRect(
                                color = highlight,
                                topLeft = Offset(inset, 3.dp.toPx()),
                                size = Size(highlightWidth, barHeight),
                                cornerRadius = CornerRadius(barHeight / 2f),
                            )
                        }
                    },
            )
        }
    }
}

/**
 * 小进度条（原型 .minibar 6dp / .mbar 10dp）：圆角胶囊、轨道 line、进度 brand。
 * 调用方通过 [height] 选择迷你（默认 6dp）或掌握度（10dp）两种规格。
 */
@Composable
fun MiniBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    color: Color = LocalTokens.current.colors.brand,
    trackColor: Color = LocalTokens.current.colors.line,
) {
    val shape = RoundedCornerShape(LocalTokens.current.radii.pill)
    val fraction = progressFraction(progress)
    Box(modifier.fillMaxWidth().height(height).clip(shape).background(trackColor, shape)) {
        if (fraction > 0f) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(shape).background(color, shape))
        }
    }
}

/**
 * 迷你进度环（原型 .ring-mini）：34dp 外径、5dp 环宽，brand 表示进度、line 表示剩余。
 * 环内可以放内容（例如等级或百分比），没有内容时中心透出页面背景。
 */
@Composable
fun RingProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    strokeWidth: Dp = 5.dp,
    color: Color = LocalTokens.current.colors.brand,
    trackColor: Color = LocalTokens.current.colors.line,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val fraction = progressFraction(progress)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Butt)
            drawCircle(color = trackColor, radius = (this.size.minDimension - stroke.width) / 2f, style = stroke)
            if (fraction > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = Offset(stroke.width / 2f, stroke.width / 2f),
                    size = Size(this.size.width - stroke.width, this.size.height - stroke.width),
                    style = stroke,
                )
            }
        }
        content()
    }
}
