package com.echinese.core.designsystem.components.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

private val GroupTitleBottom = 6.dp
private val GroupTitleStart = 2.dp

/**
 * 设置分组（原型 .grp）：1dp 描边、圆角、分组标题 + 若干 [SettingsRow] / [SettingsToggle]。
 * 行与行之间的 1dp 分隔线由每一行自己画（见 [settingsDivider]），最后一行与分组描边重合。
 * [title] 为 null 时只画分组本身（例如设置页里不需要小标题的组）。
 */
@Composable
fun SettingsGroup(title: String? = null, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.md)
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            EText(
                text = title,
                modifier = Modifier.padding(start = GroupTitleStart, bottom = GroupTitleBottom),
                style = TextStyles.Micro,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(t.colors.card)
                .border(1.dp, t.colors.line, shape),
        ) {
            content()
        }
    }
}

/**
 * 分组内每行底部的 1dp 分隔线（原型 .grp .g 的 border-bottom）。
 * 线画在行的最底部，最后一行会与分组自己的描边重合，所以不需要「最后一行去掉分隔线」的特殊处理。
 */
internal fun Modifier.settingsDivider(color: Color): Modifier = drawBehind {
    val thickness = 1.dp.toPx()
    val y = size.height - thickness / 2f
    drawLine(color = color, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = thickness)
}
