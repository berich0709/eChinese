package com.echinese.feature.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 林老师的圆形头像：品牌色底 + 白色「林」字（字来自文案表 [AiStrings]，不写死）。
 * 以后换插画只改这一个组件，Tab 与对话页同步换。
 */
@Composable
internal fun TeacherAvatar(size: Dp = 54.dp) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val style = if (size >= 44.dp) TextStyles.H2 else TextStyles.Title
    Box(
        Modifier.size(size).clip(CircleShape).background(t.colors.brand),
        contentAlignment = Alignment.Center,
    ) {
        EText(s["ai.teacher.initial"], style = style, color = t.colors.onBrand, maxLines = 1)
    }
}

/**
 * 顶部黄条：离线 / 次数用完 / 服务不可用。
 * 浅黄底 + 深黄字（原型 .fb 的黄色提示），文案由调用方从 LocalStrings 取好传入。
 */
@Composable
internal fun AiNoticeBar(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.md)
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = t.spacing.sm)
            .clip(shape)
            .background(t.colors.goldSoft)
            .border(1.dp, t.colors.gold, shape)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EIcon(icon, t.colors.goldDark, size = 18.dp)
        EText(text, Modifier.weight(1f), style = TextStyles.Small, color = t.colors.goldDark)
    }
}
