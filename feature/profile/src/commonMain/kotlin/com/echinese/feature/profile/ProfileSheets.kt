package com.echinese.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins

/** 「我的」页里的两个面板：语言二级菜单与主题选择；只存在于页面状态，不注册路由。 */
internal enum class ProfileSheet {
    Language,
    Theme,
}

/** 主题选择面板（designsystem 的 [BottomSheet]）：选项来自 [Skins.all]。 */
@Composable
internal fun ThemeSheet(
    skinId: String,
    onDismiss: () -> Unit,
    onSkin: (String) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = strings["profile.row.theme"],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(t.spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Skins.all.forEach { skin ->
                OptionRow(
                    label = strings["profile.skin.${skin.skinId}"],
                    selected = skin.skinId == skinId,
                    swatch = skin.colors.brand,
                    onClick = { onSkin(skin.skinId) },
                )
            }
        }
    }
}

/** 一行选项：当前项品牌色浅底 + 描边 + 勾；语言与主题两个面板共用。 */
@Composable
internal fun OptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    swatch: Color? = null,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.lg)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) t.colors.brandSoft else t.colors.card)
            .then(if (selected) Modifier.border(OPTION_BORDER, t.colors.brand, shape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        if (swatch != null) {
            Box(
                Modifier
                    .size(SWATCH_SIZE)
                    .clip(CircleShape)
                    .background(swatch),
            )
        }
        EText(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyles.Body,
            color = if (selected) t.colors.brandInk else t.colors.ink,
            maxLines = 1,
        )
        if (selected) {
            EIcon(EIcons.Check, t.colors.brand, size = CHECK_SIZE)
        }
    }
}

private val OPTION_BORDER = 2.dp
private val SWATCH_SIZE = 16.dp
private val CHECK_SIZE = 20.dp
