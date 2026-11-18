package com.echinese.core.designsystem.theme

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.designsystem.tokens.Tokens

/** 应用主题：提供 token（皮肤）、文案（界面语言）、动效分级。不使用 Material。 */
@Composable
fun ETheme(
    tokens: Tokens = Skins.default,
    strings: Strings = Strings.Empty,
    motion: MotionLevel = MotionLevel.Full,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalTokens provides tokens,
        LocalStrings provides strings,
        LocalMotion provides motion,
        LocalTextSelectionColors provides TextSelectionColors(tokens.colors.brand, tokens.colors.brandSoft),
        content = content,
    )
}
