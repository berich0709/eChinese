package com.echinese.core.designsystem.components.seal

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

private val SealBorderWidth = 3.dp
private val SealBaseSize = 64.dp
private const val SealRotation = -6f

/**
 * 朱红印章（原型 .seal）：宋体字、朱红（colors.bad）方框、整体旋转 -6°。
 * 用来代替庆祝动画（课完成、定级结果）：[text] 一般是一个字，如「完」「优」。
 * [size] 是印章外框边长，字号按 64dp ↔ 30sp 等比缩放；边框固定 3dp、圆角取 radii.xs。
 */
@Composable
fun Seal(text: String, size: Dp = SealBaseSize, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.xs)
    val scale = size / SealBaseSize
    val style = remember(scale) {
        TextStyles.HanziM.copy(
            fontSize = TextStyles.HanziM.fontSize * scale,
            fontWeight = FontWeight.Black,
        )
    }
    Box(
        modifier
            .size(size)
            .graphicsLayer { rotationZ = SealRotation }
            .border(SealBorderWidth, t.colors.bad, shape),
        contentAlignment = Alignment.Center,
    ) {
        EText(text, style = style, color = t.colors.bad, maxLines = 1)
    }
}
