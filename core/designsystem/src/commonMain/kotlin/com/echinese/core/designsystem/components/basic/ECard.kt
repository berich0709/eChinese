package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 描边卡片（原型 .card）。[raised] 为 true 时底部带 3dp 的同色「厚度」（原型里可点击的卡片，如 .ocard / .stile）。
 * 不用阴影：阴影在低端机上开销大，用描边和厚度表现层级。
 * 传了 [onClick] 时可点，按下与按钮一致地下沉 + 缩放（[pressable]）；不可点的卡片没有任何手势。
 */
@Composable
fun ECard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    raised: Boolean = false,
    borderColor: Color = LocalTokens.current.colors.line,
    background: Color = LocalTokens.current.colors.card,
    radius: Dp = LocalTokens.current.radii.xl,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val depth = if (raised) 3.dp else 0.dp
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .padding(bottom = depth)
            .pressable(source, enabled = onClick != null)
            .drawBehind {
                if (raised) {
                    drawRoundRect(borderColor, topLeft = Offset(0f, depth.toPx()), size = size, cornerRadius = CornerRadius(radius.toPx()))
                }
            }
            .clip(shape)
            .background(background, shape)
            .border(2.dp, borderColor, shape)
            .let { if (onClick != null) it.clickable(interactionSource = source, indication = null, onClick = onClick) else it }
            .padding(padding),
        content = content,
    )
}
