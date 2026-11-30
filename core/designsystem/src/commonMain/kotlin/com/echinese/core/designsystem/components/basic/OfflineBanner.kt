package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

private val OfflinePaddingHorizontal = 10.dp
private val OfflinePaddingVertical = 6.dp

/**
 * 离线横幅（原型 .offline）：墨色底条、纸色文字、10dp 圆角，放在页面顶部。
 * 只负责显示；离线状态由页面（core:data 的离线状态）决定。文案由调用方从 LocalStrings 取好后传入，
 * 例如「离线中 · 已下载的内容可以照常学，联网后自动同步」。
 */
@Composable
fun OfflineBanner(text: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.sm)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.colors.ink, shape)
            .padding(horizontal = OfflinePaddingHorizontal, vertical = OfflinePaddingVertical),
    ) {
        EText(text, style = TextStyles.Small, color = t.colors.card, maxLines = 2)
    }
}
