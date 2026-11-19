package com.echinese.core.designsystem.components.button

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette

/** 考试按钮的取色与描边；独立成纯函数方便单测覆盖（原型 .xbtn / .xbtn.pri）。 */
internal data class ExamButtonStyle(val container: Color, val content: Color, val border: Color?)

internal fun examButtonStyle(primary: Boolean, colors: Palette): ExamButtonStyle =
    if (primary) {
        ExamButtonStyle(container = colors.exam, content = colors.onBrand, border = null)
    } else {
        ExamButtonStyle(container = colors.card, content = colors.ink, border = colors.line)
    }

private val ExamButtonTextStyle = TextStyles.Small.copy(fontWeight = FontWeight.Bold)
private val ExamButtonHeight = 46.dp
private val ExamButtonIconSize = 18.dp

/**
 * 考试专用扁平按钮（原型 .xbtn）：46dp 高、1dp 描边，没有 3D 厚度；按下有下沉 + 缩放（[pressable]）。
 * [primary] 对应 .xbtn.pri（深蓝底、白字、无描边）；[leadingIcon] / [trailingIcon] 为 18dp 图标。
 */
@Composable
fun ExamButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
) {
    val t = LocalTokens.current
    val style = examButtonStyle(primary, t.colors)
    val shape = RoundedCornerShape(t.radii.md)
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .height(ExamButtonHeight)
            .pressable(source)
            .clip(shape)
            .background(style.container, shape)
            .then(if (style.border != null) Modifier.border(1.dp, style.border, shape) else Modifier)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = t.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            ExamIcon(leadingIcon, style.content)
        }
        EText(text, style = ExamButtonTextStyle, color = style.content, maxLines = 1)
        if (trailingIcon != null) {
            ExamIcon(trailingIcon, style.content)
        }
    }
}

@Composable
private fun ExamIcon(icon: ImageVector, tint: Color) {
    Image(
        painter = rememberVectorPainter(icon),
        contentDescription = null,
        modifier = Modifier.size(ExamButtonIconSize),
        colorFilter = ColorFilter.tint(tint),
    )
}
