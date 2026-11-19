package com.echinese.core.designsystem.components.button

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette

/** 小按钮的取色与描边；独立成纯函数方便单测覆盖（原型 .smallbtn / .smallbtn.pri）。 */
internal data class SmallButtonStyle(val container: Color, val content: Color, val border: Color)

internal fun smallButtonStyle(primary: Boolean, colors: Palette): SmallButtonStyle =
    if (primary) {
        SmallButtonStyle(container = colors.card, content = colors.brandInk, border = colors.brand)
    } else {
        SmallButtonStyle(container = colors.card, content = colors.ink2, border = colors.line)
    }

/**
 * 小型描边按钮（原型 .smallbtn）：2dp 描边、10dp 圆角、6dp/10dp 内边距，没有 3D 厚度。
 * 按下有下沉 + 缩放（[pressable]）。[primary] 对应 .smallbtn.pri（品牌色描边 + 品牌深色文字）。
 */
@Composable
fun SmallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val t = LocalTokens.current
    val style = smallButtonStyle(primary, t.colors)
    val shape = RoundedCornerShape(t.radii.sm)
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressable(source)
            .clip(shape)
            .background(style.container, shape)
            .border(2.dp, style.border, shape)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        EText(text, style = TextStyles.Micro, color = style.content, maxLines = 1)
    }
}
