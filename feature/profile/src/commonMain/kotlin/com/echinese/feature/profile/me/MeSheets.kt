package com.echinese.feature.profile.me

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
import androidx.compose.runtime.remember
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
import com.echinese.core.model.config.AppConfig

/*
 * 「我的」页的主题选择面板。
 * 原先在 ProfileSheets.kt 里，与旧设置页的其它面板共用；旧 ProfileScreen 删除后只把「我的」仍在用的
 * ThemeSheet / OptionRow 搬到 me 包。
 */

/**
 * 主题选择面板（designsystem 的 [BottomSheet]）：选项来自 [Skins.available]，
 * 也就是 config.skins 里内置的 + 服务端下发的皮肤；内置显示文案键，服务端皮肤显示 SkinSpec.name。
 */
@Composable
internal fun ThemeSheet(
    skinId: String,
    config: AppConfig,
    onDismiss: () -> Unit,
    onSkin: (String) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val choices = remember(config) {
        Skins.available(config).map { (id, name) ->
            SkinChoice(id, name, Skins.resolve(id, config.skinThemes).colors.brand)
        }
    }
    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = strings["profile.row.theme"],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(t.spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            choices.forEach { choice ->
                OptionRow(
                    label = choice.name ?: strings["profile.skin.${choice.id}"],
                    selected = choice.id == skinId,
                    swatch = choice.color,
                    onClick = { onSkin(choice.id) },
                )
            }
        }
    }
}

/** 面板里的一行皮肤：id、服务端显示名（内置为 null）、品牌色色块。 */
private data class SkinChoice(val id: String, val name: String?, val color: Color)

/** 一行选项：当前项品牌色浅底 + 描边 + 勾。 */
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
