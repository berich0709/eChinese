package com.echinese.core.designsystem.components.text

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.theme.LocalUiFont
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 字号阶梯（来自原型）。字体用系统自带字体，不打包字体文件（包体约束）。
 * 汉字相关样式（Hanzi*）比同字号的拉丁文字低一档字重，视觉更平衡。
 */
object TextStyles {
    val PageTitle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp)
    val H1 = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 31.sp)
    val Question = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 29.sp)
    val H2 = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 24.sp)
    val Title = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp)
    val Body = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
    val Small = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
    val Label = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 16.sp, letterSpacing = 0.8.sp)
    val Micro = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 14.sp, letterSpacing = 0.6.sp)
    val Button = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
    val Pinyin = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp)
    val HanziXL = TextStyle(fontSize = 70.sp, fontWeight = FontWeight.SemiBold, lineHeight = 78.sp)
    val HanziL = TextStyle(fontSize = 54.sp, fontWeight = FontWeight.SemiBold, lineHeight = 60.sp)
    val HanziM = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, lineHeight = 36.sp)
    val HanziS = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp)
}

/** 统一的文本组件。颜色默认 ink；不要在业务代码里直接用 BasicText 写死样式。 */
@Composable
fun EText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyles.Body,
    color: Color = LocalTokens.current.colors.ink,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(
            color = color,
            textAlign = align ?: TextAlign.Unspecified,
            fontFamily = style.fontFamily ?: LocalUiFont.current,
        ),
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}
