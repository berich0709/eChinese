package com.echinese.engine.step.stem.tone

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** 原型 .tone-opt svg：110 × 64。 */
private val ContourWidth = 110.dp
private val ContourHeight = 64.dp

/** 原型 .opt .py：13.5px，灰色。 */
private val ToneLabelStyle = TextStyles.Small

/**
 * 声调曲线选项（option_tone_contour，type = "tone"）：五度标记法参考线 + 调型曲线。
 *
 * option：{"render": "tone", "tone": 2, "label": "chá"}。数据只给声调编号，
 * 曲线由 [toneShape] 生成；不认识的编号降级为只显示文字，不崩溃。
 */
object ToneContourOption : OptionRenderer {
    override val type = "tone"

    @Composable
    override fun Render(option: JsonObject, visual: OptionVisual, host: StepHost) {
        val t = LocalTokens.current
        val tone = Tone.from((option["tone"] as? JsonPrimitive)?.intOrNull)
        val label = ((option["label"] ?: option["text"]) as? JsonPrimitive)?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (tone != null) {
                ToneContourCanvas(tone, Modifier.size(ContourWidth, ContourHeight))
            }
            val caption = captionOf(label, tone)
            if (caption != null) {
                if (tone != null) Spacer(Modifier.height(t.spacing.xs))
                EText(
                    text = caption,
                    style = ToneLabelStyle,
                    color = t.colors.muted,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 标签是内容数据；声调编号也来自数据，紧跟标签显示，和原型 "chā · 1" 一致。 */
private fun captionOf(label: String?, tone: Tone?): String? = when {
    label != null && tone != null -> "$label · ${tone.number}"
    label != null -> label
    tone != null -> tone.number.toString()
    else -> null
}

@Composable
private fun ToneContourCanvas(tone: Tone, modifier: Modifier = Modifier) {
    val colors = LocalTokens.current.colors
    Canvas(modifier) {
        val sx = size.width / CONTOUR_VIEW_WIDTH
        val sy = size.height / CONTOUR_VIEW_HEIGHT
        CONTOUR_GRID_LEVELS.forEach { y ->
            drawLine(
                color = colors.line,
                start = Offset(CONTOUR_GRID_LEFT * sx, y * sy),
                end = Offset(CONTOUR_GRID_RIGHT * sx, y * sy),
                strokeWidth = 1.2f * sx,
            )
        }
        drawPath(
            path = toneShape(tone).toPath(sx, sy),
            color = colors.brand,
            style = Stroke(width = 4f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** viewBox 坐标 → 画布像素。 */
private fun ToneShape.toPath(sx: Float, sy: Float): Path = Path().apply {
    moveTo(start.x * sx, start.y * sy)
    segments.forEach { segment ->
        when (segment) {
            is ToneSegment.Line -> lineTo(segment.to.x * sx, segment.to.y * sy)
            is ToneSegment.Quad -> quadraticTo(
                segment.control.x * sx,
                segment.control.y * sy,
                segment.to.x * sx,
                segment.to.y * sy,
            )
        }
    }
}
