package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette

/** 胶囊标签的语义（原型 .chip.free / .prem / .pend / .brand / .grey）。 */
enum class ChipTone { Free, Prem, Pend, Brand, Grey }

/** 标签的取色结果；独立成纯函数方便单测覆盖五种语义。 */
internal data class ChipStyle(val container: Color, val content: Color, val border: Color?)

/** 原型里 prem / pend 的深金色（#9A6200 / #8A5A00）不在 token 色板内，这里用 goldDark 近似。 */
internal fun chipStyle(tone: ChipTone, colors: Palette): ChipStyle = when (tone) {
    ChipTone.Free -> ChipStyle(colors.okBg, colors.okDark, null)
    ChipTone.Prem -> ChipStyle(colors.goldSoft, colors.goldDark, null)
    ChipTone.Pend -> ChipStyle(colors.goldSoft, colors.goldDark, colors.gold)
    ChipTone.Brand -> ChipStyle(colors.brandSoft, colors.brandInk, null)
    ChipTone.Grey -> ChipStyle(colors.line, colors.muted, null)
}

/**
 * 单行胶囊标签（原型 .chip）：11sp 加粗、token 小圆角、上下 4dp / 左右 8dp。
 * 文案由调用方传入（已经是当前语言的界面文案），组件本身不写死任何字符串。
 * [icon] 可选前置图标（如 Premium 的锁），图标尺寸 14dp。
 * 传了 [onClick] 时变成可点的筛选胶囊（按下有下沉 + 缩放）；不传时是纯展示标签。
 */
@Composable
fun Chip(
    text: String,
    modifier: Modifier = Modifier,
    tone: ChipTone = ChipTone.Brand,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val style = chipStyle(tone, t.colors)
    val border = style.border
    val shape = RoundedCornerShape(t.radii.sm)
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .pressable(source, enabled = onClick != null)
            .clip(shape)
            .background(style.container, shape)
            .then(
                if (border != null) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = border,
                            cornerRadius = CornerRadius(t.radii.sm.toPx()),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                            ),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(
                painter = rememberVectorPainter(icon),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
        }
        EText(text, style = TextStyles.Micro, color = style.content, maxLines = 1)
    }
}
