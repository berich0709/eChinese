package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.slot.LocalRemoteImage
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 圆形用户头像（REQ-016）：
 * 当 [url] 非空且平台通过 [LocalRemoteImage] 提供了图片加载器时展示远程图片，
 * 加载中 / 失败 / 地址为空或无渲染器时统一回退到品牌色首字母圆标。
 */
@Composable
fun AvatarImage(
    url: String?,
    initial: String,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    contentDescription: String? = null,
    initialStyle: TextStyle = TextStyles.HanziS,
) {
    val cleanUrl = url?.trim().orEmpty()
    val renderer = LocalRemoteImage.current
    val circleModifier = modifier.size(size).clip(CircleShape)
    if (cleanUrl.isNotEmpty() && renderer != null) {
        renderer.Image(
            url = cleanUrl,
            contentDescription = contentDescription,
            modifier = circleModifier,
            fallback = {
                InitialAvatarBadge(
                    initial = initial,
                    modifier = Modifier.size(size).clip(CircleShape),
                    style = initialStyle,
                )
            },
        )
    } else {
        InitialAvatarBadge(
            initial = initial,
            modifier = circleModifier,
            style = initialStyle,
        )
    }
}

@Composable
private fun InitialAvatarBadge(
    initial: String,
    modifier: Modifier,
    style: TextStyle,
) {
    val t = LocalTokens.current
    val letter = initial.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty().ifEmpty { "?" }
    Box(
        modifier = modifier.background(t.colors.brand),
        contentAlignment = Alignment.Center,
    ) {
        EText(letter, style = style, color = t.colors.onBrand, maxLines = 1)
    }
}
