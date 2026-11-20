package com.echinese.core.designsystem.components.button

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.tokens.LocalTokens

private val IconButtonSize = 40.dp
private val IconButtonIconSize = 24.dp

/**
 * 方形图标按钮（原型 .iconbtn）：40dp 热区、圆角、无底色，图标默认用 muted 色；按下有下沉 + 缩放（[pressable]）。
 * 深色背景等场景可以传入 [tint] 覆盖（原型深色头部写的是 color:#fff）。
 * [contentDescription] 传给无障碍服务，纯装饰图标传 null。
 */
@Composable
fun IconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalTokens.current.colors.muted,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.sm)
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(IconButtonSize)
            .pressable(source)
            .clip(shape)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = rememberVectorPainter(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(IconButtonIconSize),
            colorFilter = ColorFilter.tint(tint),
        )
    }
}
