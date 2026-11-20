package com.echinese.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 每日学习提醒面板（designsystem 的 [BottomSheet]）：开关 + 五个常用时间。
 *
 * - 开关关闭 → null（取消本机闹钟）；打开 → 默认 20:00；
 * - 点任一常用时间直接选中并开启提醒；
 * - 选择只向上回调，写回设置与平台调度由 [ProfileTab] / shell 完成。
 *
 * designsystem 目前没有 Switch 组件：这里按原型 .sw（46×28、圆角 14、22dp 圆钮）画一个
 * 局部开关，颜色全部取 [LocalTokens]；没有动画，低端机不做过渡。
 */
@Composable
internal fun ReminderSheet(
    minuteOfDay: Int?,
    onDismiss: () -> Unit,
    onMinuteSelected: (Int?) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val enabled = minuteOfDay != null
    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = strings["profile.reminder.title"],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(t.spacing.xs))
        EText(
            text = strings["profile.reminder.desc"],
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 3,
        )
        Spacer(Modifier.height(t.spacing.lg))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            EText(
                text = strings["profile.reminder.switch"],
                modifier = Modifier.weight(1f),
                style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                color = t.colors.ink,
                maxLines = 1,
            )
            ReminderSwitch(
                checked = enabled,
                onCheckedChange = { on ->
                    onMinuteSelected(if (on) DEFAULT_REMINDER_MINUTE else null)
                },
            )
        }
        Spacer(Modifier.height(t.spacing.lg))
        EText(
            text = strings["profile.reminder.time"],
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(t.spacing.sm))
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            REMINDER_TIME_OPTIONS.forEach { minute ->
                OptionRow(
                    label = formatReminderMinute(minute),
                    selected = enabled && minute == minuteOfDay,
                    onClick = { onMinuteSelected(minute) },
                )
            }
        }
    }
}

/** 原型 .sw：46×28 轨道、14dp 圆角、22dp 白色圆钮、左右 3dp 内缩。 */
@Composable
private fun ReminderSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val t = LocalTokens.current
    Box(
        modifier = Modifier
            .size(SWITCH_WIDTH, SWITCH_HEIGHT)
            .clip(RoundedCornerShape(SWITCH_HEIGHT / 2))
            .background(if (checked) t.colors.brand else t.colors.line)
            .semantics { toggleableState = if (checked) ToggleableState.On else ToggleableState.Off }
            .clickable(role = Role.Switch, onClick = { onCheckedChange(!checked) }),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(horizontal = SWITCH_INSET)
                .size(SWITCH_KNOB)
                .clip(CircleShape)
                .background(t.colors.card),
        )
    }
}

private val SWITCH_WIDTH = 46.dp
private val SWITCH_HEIGHT = 28.dp
private val SWITCH_KNOB = 22.dp
private val SWITCH_INSET = 3.dp
