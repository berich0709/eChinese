package com.echinese.core.designsystem.components.text

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.theme.LocalSerifFont
import com.echinese.core.designsystem.theme.LocalUiFont
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette

/**
 * 字号阶梯（来自原型）。字体由 ETheme 的 LocalUiFont 提供，设计系统本身不打包字体（包体约束）。
 * 汉字相关样式（Hanzi*）比同字号的拉丁文字低一档字重，视觉更平衡。
 *
 * 样式里不写颜色：正文默认 muted、标题 / 数字默认 ink，调用方可以覆盖（见 [defaultTextColor]）。
 * 正文（Body / Small）是 Medium，标题、按钮、数字保持 Bold 及以上，见 docs/体感规范.md 第 4 节。
 */
object TextStyles {
    val PageTitle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp)
    val H1 = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 31.sp)
    val Question = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 29.sp)
    val H2 = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 24.sp)
    val Title = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp)
    val Body = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp)
    val Small = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp)
    val Label = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 16.sp, letterSpacing = 0.8.sp)
    val Micro = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 14.sp, letterSpacing = 0.6.sp)
    val Button = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
    val Pinyin = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp)
    val HanziXL = TextStyle(fontFamily = FontFamily.Serif, fontSize = 70.sp, fontWeight = FontWeight.SemiBold, lineHeight = 78.sp)
    val HanziL = TextStyle(fontFamily = FontFamily.Serif, fontSize = 54.sp, fontWeight = FontWeight.SemiBold, lineHeight = 60.sp)
    val HanziM = TextStyle(fontFamily = FontFamily.Serif, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, lineHeight = 36.sp)
    val HanziS = TextStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
    /** 宋体标题（产品设计 v1）：页面大标题、课名、书名。Android 用系统 Noto Serif CJK，不打包字体；没有时系统回退黑体。 */
    val SerifDisplay = TextStyle(fontFamily = FontFamily.Serif, fontSize = 26.sp, fontWeight = FontWeight.Black, lineHeight = 32.sp)
    val SerifTitle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp)
    val SerifSmall = TextStyle(fontFamily = FontFamily.Serif, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp)
}

/**
 * 统一的文本组件。颜色：正文（Medium）默认 muted，标题 / 按钮 / 数字默认 ink；
 * 调用方显式传入 [color] 时以调用方为准。不要在业务代码里直接用 BasicText 写死样式。
 */
@Composable
fun EText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyles.Body,
    color: Color = defaultTextColor(style, LocalTokens.current.colors),
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(
            color = color,
            textAlign = align ?: TextAlign.Unspecified,
            fontFamily = resolveFontFamily(style.fontFamily, LocalUiFont.current, LocalSerifFont.current),
        ),
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

/**
 * 富文本重载（Z-1）：AI 课文的新词金线等局部样式用 [AnnotatedString]；
 * 字体解析、默认颜色、行数截断与字符串版本完全一致，局部 SpanStyle 的颜色优先于默认颜色。
 */
@Composable
fun EText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyles.Body,
    color: Color = defaultTextColor(style, LocalTokens.current.colors),
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(
            color = color,
            textAlign = align ?: TextAlign.Unspecified,
            fontFamily = resolveFontFamily(style.fontFamily, LocalUiFont.current, LocalSerifFont.current),
        ),
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

/**
 * 正文（Medium 字重，即 [TextStyles.Body] / [TextStyles.Small]）默认用 muted 灰，
 * 标题、按钮、数字等更粗的样式默认用 ink。颜色不在样式里写死，调用方仍然可以覆盖。
 */
internal fun defaultTextColor(style: TextStyle, colors: Palette): Color =
    if (style.fontWeight == FontWeight.Medium) colors.muted else colors.ink

/** 样式没指定字体 → 界面字体；指定了系统 Serif → 打包的宋体（有的话）；其它照样式。 */
internal fun resolveFontFamily(style: FontFamily?, ui: FontFamily?, serif: FontFamily?): FontFamily? = when (style) {
    null -> ui
    FontFamily.Serif -> serif ?: FontFamily.Serif
    else -> style
}
