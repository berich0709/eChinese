package com.echinese.core.designsystem.components.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

internal val SettingsRowHorizontal = 12.dp
internal val SettingsRowVertical = 10.dp
internal val SettingsRowGap = 8.dp
private val SettingsChevronSize = 14.dp

/**
 * 设置行（原型 .grp .g）：左边说明文字、右边当前值；[onClick] 非空时整行可点，并在值后面加一个
 * muted 的 › 箭头（原型里可跳转的行都有这个箭头）。行与行之间的分隔线由 [settingsDivider] 画在行底部，
 * 所以 [SettingsRow] 要放在 [SettingsGroup] 里。
 *
 * [value] 只传值本身（如「印尼语」「20:00」），箭头由组件画。
 */
@Composable
fun SettingsRow(
    label: String,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    val click = onClick
    Row(
        modifier
            .fillMaxWidth()
            .settingsDivider(t.colors.line)
            .pressable(source, enabled = click != null)
            .then(
                if (click != null) {
                    Modifier.clickable(
                        interactionSource = source,
                        indication = null,
                        role = Role.Button,
                        onClick = click,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = SettingsRowHorizontal, vertical = SettingsRowVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SettingsRowGap),
    ) {
        EText(label, Modifier.weight(1f), style = TextStyles.Small, color = t.colors.ink, maxLines = 2)
        if (value != null) {
            EText(value, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
        }
        if (click != null) EIcon(EIcons.ChevR, t.colors.muted, size = SettingsChevronSize)
    }
}
