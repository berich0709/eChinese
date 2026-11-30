package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.AppConfig

/*
 * 「我的」模块还在用的通用菜单容器与显示名工具。
 * 我的页的学习 / 其他两组已改用 designsystem 的 SettingsGroup / SettingsRow（产品设计 v1），
 * 这里只保留「联系老师」面板仍在用的 MenuGroup / MenuRow，以及语言 / 皮肤显示名的纯函数。
 */

/** 菜单分组：白底、2dp 描边、18dp 圆角，行之间 1dp 分隔线。 */
@Composable
internal fun MenuGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.xl)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.colors.card)
            .border(MENU_BORDER, t.colors.line, shape),
        content = content,
    )
}

@Composable
internal fun MenuRow(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    danger: Boolean = false,
    showChevron: Boolean = onClick != null,
    first: Boolean = false,
) {
    val t = LocalTokens.current
    val divider = t.colors.line
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                if (!first) {
                    drawLine(divider, Offset.Zero, Offset(size.width, 0f), MENU_DIVIDER.toPx())
                }
            }
            .then(
                if (onClick != null) {
                    val source = remember { MutableInteractionSource() }
                    Modifier
                        .pressable(source)
                        .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = t.spacing.md, vertical = MENU_ROW_VERTICAL),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MENU_GAP),
    ) {
        Box(
            Modifier
                .size(MENU_ICON_TILE)
                .clip(RoundedCornerShape(t.radii.sm))
                .background(if (danger) t.colors.badBg else t.colors.brandSoft),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(icon, if (danger) t.colors.bad else t.colors.brandInk, size = MENU_ICON)
        }
        EText(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
            color = if (danger) t.colors.badDark else t.colors.ink,
            maxLines = 2,
        )
        value?.let {
            EText(it, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
        }
        if (showChevron) {
            EIcon(EIcons.ChevR, t.colors.muted, size = MENU_CHEVRON)
        }
    }
}

/**
 * 语言在选项和行值里显示服务端下发的本地名（config.langNames）；没有时显示语言代码本身。
 * 名称由数据决定，界面不再内置 id / en / zh 三行文案——服务端加语言只加一条配置。
 */
internal fun languageName(lang: LangCode, langNames: Map<LangCode, String>): String {
    val name = langNames[lang]
    return if (name.isNullOrBlank()) lang else name
}

/**
 * 皮肤在设置行和选项里的显示名：内置皮肤用文案键 `profile.skin.<id>`，
 * 服务端皮肤用 [AppConfig.skinThemes] 里的 name（空时显示 id）；未知 id 按回退后的内置皮肤显示。
 */
internal fun skinName(id: String?, config: AppConfig, strings: Strings): String {
    val resolved = Skins.resolve(id, config.skinThemes).skinId
    if (Skins.all.any { it.skinId == resolved }) return strings["profile.skin.$resolved"]
    val specName = config.skinThemes.firstOrNull { it.id == resolved }?.name.orEmpty()
    return specName.ifBlank { resolved }
}

private val MENU_GAP = 14.dp
private val MENU_ICON_TILE = 36.dp
private val MENU_ICON = 20.dp
private val MENU_CHEVRON = 18.dp
private val MENU_ROW_VERTICAL = 13.dp
private val MENU_BORDER = 2.dp
private val MENU_DIVIDER = 1.dp
