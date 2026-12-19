package com.echinese.engine.step.kit

import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.theme.LocalSerifFont
import com.echinese.core.designsystem.theme.LocalUiFont

/**
 * 拼音标签：居中在字格上方，可横向借用到字格外的空白，但不会把字格撑宽。
 * 浏览器版的长音节排法是「借邻空 → 横向压缩 ≥85% → 局部加宽字距」；这里只做前两步的
 * 「借邻空 + 横向压缩到可用宽度」，因为字距加宽与「拼音不撑开字距」冲突。
 * [fitWidth] 是字格宽度加相邻字间空隙，超过时等比横向压缩，不换行、不截断。
 */
@Composable
fun PinyinLabel(
    text: String,
    style: TextStyle,
    color: Color,
    fitWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val uiFont = LocalUiFont.current
    val serifFont = LocalSerifFont.current
    val measurer = rememberTextMeasurer()
    val measuredStyle = remember(style, uiFont, serifFont) {
        style.copy(
            fontFamily = when (style.fontFamily) {
                null -> uiFont
                FontFamily.Serif -> serifFont ?: FontFamily.Serif
                else -> style.fontFamily
            },
        )
    }
    val naturalWidthPx = remember(text, measuredStyle, density, measurer) {
        measurer.measure(text, measuredStyle, maxLines = 1).size.width.toFloat()
    }
    val fitWidthPx = with(density) { fitWidth.toPx() }
    val scale = remember(naturalWidthPx, fitWidthPx) { pinyinFitScale(naturalWidthPx, fitWidthPx) }
    val compress = if (scale < 1f) Modifier.graphicsLayer { scaleX = scale } else Modifier
    EText(
        text = text,
        modifier = modifier
            .wrapContentWidth(unbounded = true, align = Alignment.CenterHorizontally)
            .then(compress),
        style = style,
        color = color,
        align = TextAlign.Center,
        maxLines = 1,
    )
}

/** 宽度超过可用空间时只压缩、不放大；空文本保持原样。 */
internal fun pinyinFitScale(naturalWidthPx: Float, fitWidthPx: Float): Float =
    if (naturalWidthPx <= 0f || fitWidthPx <= 0f) 1f else (fitWidthPx / naturalWidthPx).coerceAtMost(1f)
