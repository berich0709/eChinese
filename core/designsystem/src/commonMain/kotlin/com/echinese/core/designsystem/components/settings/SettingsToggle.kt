package com.echinese.core.designsystem.components.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

private val TrackWidth = 30.dp
private val TrackHeight = 17.dp
private val ThumbSize = 13.dp
private val ThumbInset = 2.dp

/**
 * 开关设置行（原型 .grp .g + .tg）：左边说明文字、右边 30×17dp 的开关。
 * 整行可点（语义是 Switch），状态变化由调用方持有（单向数据流），组件不自己保存 [checked]。
 * 不播放切换动画：开关是状态指示，不是装饰；动效只给按压反馈。
 */
@Composable
fun SettingsToggle(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .settingsDivider(t.colors.line)
            .pressable(source)
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                role = Role.Switch,
                onValueChange = onChange,
            )
            .padding(horizontal = SettingsRowHorizontal, vertical = SettingsRowVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EText(label, Modifier.weight(1f), style = TextStyles.Small, color = t.colors.ink, maxLines = 2)
        ToggleTrack(
            checked = checked,
            modifier = Modifier.padding(start = SettingsRowGap),
        )
    }
}

/** 开关轨道（原型 .tg）：品牌色 / 分隔线色，2dp 内边距，13dp 纸色圆钮。 */
@Composable
private fun ToggleTrack(checked: Boolean, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.pill)
    Box(
        modifier
            .width(TrackWidth)
            .height(TrackHeight)
            .clip(shape)
            .background(if (checked) t.colors.brand else t.colors.line, shape),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(ThumbInset)
                .size(ThumbSize)
                .clip(shape)
                .background(t.colors.card),
        )
    }
}
