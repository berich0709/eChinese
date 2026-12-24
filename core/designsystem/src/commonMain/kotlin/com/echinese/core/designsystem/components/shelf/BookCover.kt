package com.echinese.core.designsystem.components.shelf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette

/** 书的封面四色（原型 .book.red / .green / .inkc / .ochre）；颜色全部取自 [Palette]。 */
enum class CoverTone { Red, Green, Ink, Ochre }

/**
 * 封面底色：四种语义各自绑定一个 token，换肤时只换 token。
 * 独立成纯函数，单测直接断言四色都来自色板。
 */
internal fun coverBackground(tone: CoverTone, colors: Palette): Color = when (tone) {
    CoverTone.Red -> colors.coverRed
    CoverTone.Green -> colors.coverGreen
    CoverTone.Ink -> colors.coverInk
    CoverTone.Ochre -> colors.coverOchre
}

/**
 * 封面底部细进度条的进度：null 表示这本书没有进度（不画进度条）；
 * 越界和 NaN 收敛到 0f–1f，避免把非法数据画到屏幕上。
 */
internal fun coverProgress(progress: Float?): Float? = progress?.let {
    if (it.isNaN()) 0f else it.coerceIn(0f, 1f)
}

private val BookTitleStyle = TextStyles.SerifSmall

/** 书名下方的说明（原型 .book .bn：11px、85% 不透明）；字号取 TextStyles.Micro，字重按原型降到常规。 */
private val BookCaptionStyle = TextStyles.Micro.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp)

private val BookPaddingTop = 9.dp
private val BookPaddingBottom = 8.dp
private val BookPaddingStart = 12.dp
private val BookPaddingEnd = 8.dp
private val SpineWidth = 5.dp
private const val SpineAlpha = 0.18f
private val ProgressBarHeight = 3.dp
private const val ProgressTrackAlpha = 0.25f
private val RibbonWidth = 7.dp
private val RibbonHeight = 26.dp
private val RibbonEndInset = 9.dp
private const val RibbonNotch = 0.78f

/** 书名要避开的书签宽度（书签本体 + 右边距 - 列已有的右内边距）。 */
private val RibbonTitleClearance = RibbonWidth + RibbonEndInset - BookPaddingEnd

/**
 * 一本书的封面（原型 .book）：3:4、左侧书脊阴影、右上金色书签、底部细进度条。
 * 书名的换行由数据决定（如「HSK 3\n考纲」），最多两行；说明最多两行。
 * 圆角取 token：[CoverTone] 与书脊无关，左边（书脊）用 radii.xs，右边（翻口）用 radii.sm。
 * 整本书可点，按下与其它组件一致地下沉 + 缩放（[pressable]）。
 */
@Composable
fun BookCover(
    title: String,
    caption: String? = null,
    tone: CoverTone,
    progress: Float? = null,
    bookmark: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(
        topStart = t.radii.xs,
        bottomStart = t.radii.xs,
        topEnd = t.radii.sm,
        bottomEnd = t.radii.sm,
    )
    val source = remember { MutableInteractionSource() }
    val fraction = coverProgress(progress)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .pressable(source)
            .clip(shape)
            .background(coverBackground(tone, c), shape)
            .drawBehind {
                // 顶部柔和纸面反光，增强精装书皮立体层次
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to c.onCover.copy(alpha = 0.10f),
                        0.45f to Color.Transparent,
                        1f to c.ink.copy(alpha = 0.10f),
                    ),
                )
                // 左侧书脊阴影（原型 box-shadow: inset 5px 0 0 rgba(0,0,0,.18)）+ 书脊高光折痕
                val spinePx = SpineWidth.toPx()
                drawRect(
                    color = c.ink.copy(alpha = SpineAlpha),
                    size = Size(spinePx, size.height),
                )
                drawLine(
                    color = c.onCover.copy(alpha = 0.20f),
                    start = Offset(spinePx + 1.dp.toPx(), 0f),
                    end = Offset(spinePx + 1.dp.toPx(), size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(
                    start = BookPaddingStart,
                    top = BookPaddingTop,
                    end = BookPaddingEnd,
                    bottom = BookPaddingBottom,
                ),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            EText(
                text = title,
                // 书签在右上角：书名右侧让出书签宽度，长书名不会被金色书签压住。
                modifier = Modifier.padding(end = if (bookmark) RibbonTitleClearance else 0.dp),
                style = BookTitleStyle,
                color = c.onCover,
                maxLines = 2,
            )
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                if (caption != null) {
                    EText(caption, style = BookCaptionStyle, color = c.onCover.copy(alpha = CAPTION_ALPHA), maxLines = 2)
                }
                if (fraction != null) BookProgress(fraction, c.onCover)
            }
        }
        if (bookmark) BookRibbon(c.gold, Modifier.align(Alignment.TopEnd))
    }
}

/** 封面底部 3dp 细进度条：轨道是封面字的 25%，已读部分是封面字色（原型 .book .pb）。 */
@Composable
private fun BookProgress(fraction: Float, color: Color) {
    val shape = RoundedCornerShape(LocalTokens.current.radii.pill)
    Box(
        Modifier
            .fillMaxWidth()
            .height(ProgressBarHeight)
            .clip(shape)
            .background(color.copy(alpha = ProgressTrackAlpha), shape),
    ) {
        if (fraction > 0f) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(color))
        }
    }
}

/** 右上角金色书签（原型 .book .rib）：7×26dp、距右边 9dp，底边是向上的三角缺口。 */
@Composable
private fun BookRibbon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.padding(end = RibbonEndInset).size(RibbonWidth, RibbonHeight)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h)
            lineTo(w / 2f, h * RibbonNotch)
            lineTo(0f, h)
            close()
        }
        drawPath(path, color)
    }
}

private const val CAPTION_ALPHA = 0.85f
