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
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.feature.profile.reminderValueText

/*
 * 「我的」页的设置菜单与显示名。
 * 原先在 ProfileParts.kt / ProfileModel.kt 里；旧 ProfileScreen 删除后，只保留 MeScreen 仍在用的部分，
 * 搬到 me 包，避免业务页面互相引用已删除的旧设置页。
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

/** 周报 / 收藏 / 语言 / 主题 / 音效 / 提醒六个入口，一张分组卡。 */
@Composable
internal fun MeMenu(state: MeUiState, nav: Navigator, onOpen: (MeSheet) -> Unit) {
    val s = LocalStrings.current
    val level = state.goal?.level ?: DEFAULT_LEVEL
    val openReport: (() -> Unit)? = if (state.week.isNotBlank()) {
        { nav.go(Route.WeeklyReportRoute(state.week)) }
    } else {
        null
    }
    MenuGroup {
        MenuRow(
            icon = EIcons.Book,
            label = s["profile.me.row.report"],
            value = state.weekNumber?.let { s.format("profile.me.row.report_value", it) },
            onClick = openReport,
            first = true,
        )
        MenuRow(
            icon = EIcons.Star,
            label = s["profile.me.row.favorites"],
            value = s.format("profile.me.row.favorites_value", state.favorites),
            onClick = { nav.go(Route.PointsRoute(level, FAVORITE_KIND)) },
        )
        // IM 一期：support 全空时整行不出现（不内置聊天，只做深链）。
        if (state.config.support.any) {
            MenuRow(
                icon = EIcons.Wa,
                label = s["profile.me.row.contact"],
                onClick = { onOpen(MeSheet.Contact) },
            )
        }
        MenuRow(
            icon = EIcons.Globe,
            label = s["profile.me.row.language"],
            value = languageName(state.settings.uiLang, state.langNames),
            onClick = { onOpen(MeSheet.Language) },
        )
        MenuRow(
            icon = EIcons.Palette,
            label = s["profile.row.theme"],
            value = skinName(state.settings.skinId, state.config, s),
            onClick = { onOpen(MeSheet.Theme) },
        )
        MenuRow(
            icon = EIcons.Speaker,
            label = s["profile.me.row.sound"],
            value = if (state.settings.soundOn) s["profile.me.sound.on"] else s["profile.me.sound.off"],
            onClick = { onOpen(MeSheet.Sound) },
        )
        MenuRow(
            icon = EIcons.Bell,
            label = s["profile.me.row.reminder"],
            value = reminderValueText(state.settings.reminderMinuteOfDay, s),
            onClick = { onOpen(MeSheet.Reminder) },
        )
    }
}

/** 没有目标时收藏页落到 HSK 1（服务端没有目标就没有级别，这里给一个安全的兜底）。 */
private const val DEFAULT_LEVEL = 1

/** PointsRoute.kind：收藏筛选。 */
private const val FAVORITE_KIND = "favorite"

private val MENU_GAP = 14.dp
private val MENU_ICON_TILE = 36.dp
private val MENU_ICON = 20.dp
private val MENU_CHEVRON = 18.dp
private val MENU_ROW_VERTICAL = 13.dp
private val MENU_BORDER = 2.dp
private val MENU_DIVIDER = 1.dp
