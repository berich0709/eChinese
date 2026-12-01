package com.echinese.core.designsystem.theme

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.CompositionLocalProvider
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.designsystem.tokens.Tokens
import com.echinese.core.model.LangCode

/**
 * 界面字体（拉丁字母用圆体，见 docs/体感规范.md 第 4 节）。字体文件由平台壳提供（Android：res/font），
 * 设计系统不打包资源；为 null 时用系统字体。缺少的字形（汉字）由系统自动回退。
 */
val LocalUiFont = staticCompositionLocalOf<FontFamily?> { null }

/**
 * 宋体（产品设计 v1：标题、课名、汉字）。安卓系统大多没有中文宋体，由平台壳打包子集字体提供
 * （androidApp res/font/noto_serif_sc_*，GB2312 一级字 + 拼音 + 标点，OFL 许可见 docs/licenses）；为 null 时用系统 Serif。
 * TextStyles 里 fontFamily = FontFamily.Serif 的样式由 EText 换成这里的字体。
 */
val LocalSerifFont = staticCompositionLocalOf<FontFamily?> { null }

/** 应用主题：提供 token（皮肤）、文案（界面语言）、动效分级、界面字体。不使用 Material。 */
@Composable
fun ETheme(
    tokens: Tokens = Skins.default,
    strings: Strings = Strings.Empty,
    motion: MotionLevel = MotionLevel.Full,
    fontFamily: FontFamily? = null,
    /** 宋体（标题、汉字）；为 null 时用系统 Serif。 */
    serifFontFamily: FontFamily? = null,
    /** 讲解语言（LocalExplainLang）；不传时跟界面语言一致。 */
    explainLang: LangCode? = null,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalTokens provides tokens,
        LocalStrings provides strings,
        LocalExplainLang provides (explainLang ?: strings.lang),
        LocalMotion provides motion,
        LocalUiFont provides fontFamily,
        LocalSerifFont provides serifFontFamily,
        LocalTextSelectionColors provides TextSelectionColors(tokens.colors.brand, tokens.colors.brandSoft),
        content = content,
    )
}
