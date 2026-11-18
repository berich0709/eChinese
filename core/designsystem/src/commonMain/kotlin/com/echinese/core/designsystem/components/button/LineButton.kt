package com.echinese.core.designsystem.components.button

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette

/** 线框按钮的取色；独立成纯函数方便单测覆盖（原型 .btn-line）。 */
internal data class LineButtonStyle(val face: Color, val edge: Color, val content: Color)

internal fun lineButtonStyle(colors: Palette): LineButtonStyle =
    LineButtonStyle(face = colors.card, edge = colors.line, content = colors.ink)

private val LineButtonTextStyle = TextStyles.Body.copy(fontWeight = FontWeight.Bold)
private val LineButtonDepth = 3.dp
private val LeadingIconSize = 24.dp

/**
 * 线框按钮（原型 .btn-line）：白底、2dp 灰色描边、3dp 同色「厚度」。
 * [leadingIcon] 是可选前置图标，尺寸 24dp，跟随文字颜色。
 */
@Composable
fun LineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val t = LocalTokens.current
    val style = lineButtonStyle(t.colors)
    val shape = RoundedCornerShape(t.radii.lg)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sink = if (pressed) LineButtonDepth - 1.dp else 0.dp
    Box(
        modifier
            .fillMaxWidth()
            .height(t.buttonHeight + LineButtonDepth)
            .clip(shape)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        // 厚度层（原型 box-shadow 0 3px 0 var(--line)）
        Box(
            Modifier
                .fillMaxWidth()
                .height(t.buttonHeight)
                .offset(y = LineButtonDepth)
                .background(style.edge, shape),
        )
        // 按钮面
        Row(
            Modifier
                .fillMaxWidth()
                .height(t.buttonHeight)
                .offset(y = sink)
                .background(style.face, shape)
                .border(2.dp, style.edge, shape)
                .padding(horizontal = t.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Image(
                    painter = rememberVectorPainter(leadingIcon),
                    contentDescription = null,
                    modifier = Modifier.size(LeadingIconSize),
                    colorFilter = ColorFilter.tint(style.content),
                )
            }
            EText(text, style = LineButtonTextStyle, color = style.content, maxLines = 1)
        }
    }
}
