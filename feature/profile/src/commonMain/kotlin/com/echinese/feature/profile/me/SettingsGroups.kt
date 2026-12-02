package com.echinese.feature.profile.me

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.settings.SettingsGroup
import com.echinese.core.designsystem.components.settings.SettingsRow
import com.echinese.core.designsystem.components.settings.SettingsToggle
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.feature.profile.PinyinDisplay
import com.echinese.feature.profile.reminderValueText

/*
 * 设置页的 7 个分组与顶栏。拆出 SettingsScreen.kt，避免单文件超过 400 行（lint L3）。
 * 每个分组只读 SettingsUiState / UserSettings，事件以 SettingsChange 向上传。
 */

/** 顶栏：‹ 返回 + 居中的「设置」+ 与图标按钮等宽的占位，保证标题居中。 */
@Composable
internal fun SettingsTopBar(nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            icon = EIcons.ChevL,
            contentDescription = s["profile.lang.back"],
            onClick = { nav.back() },
        )
        EText(
            text = s["profile.settings.title"],
            modifier = Modifier.weight(1f),
            style = TextStyles.H2,
            color = t.colors.ink,
            align = TextAlign.Center,
            maxLines = 1,
        )
        Spacer(Modifier.size(TopBarAction))
    }
}

/** 学习组：讲解语言、拼音显示、汉字、音频语速、自动播放发音、音效与震动。 */
@Composable
internal fun LearningGroup(
    state: SettingsUiState,
    onOpen: (SettingsSheet) -> Unit,
    onChange: (SettingsChange) -> Unit,
) {
    val s = LocalStrings.current
    val settings = state.settings
    SettingsGroup(title = s["profile.settings.group.learning"]) {
        SettingsRow(
            label = s["profile.settings.explain_lang"],
            value = languageName(settings.explainLang, state.config.langNames),
            onClick = { onOpen(SettingsSheet.Language) },
        )
        SettingsRow(
            label = s["profile.lang.pinyin"],
            value = s[PinyinDisplay.from(settings.pinyinDisplay).labelKey],
            onClick = { onOpen(SettingsSheet.Language) },
        )
        SettingsRow(
            label = s["profile.settings.script"],
            value = s[ScriptSetting.from(settings.script).labelKey],
            onClick = { onOpen(SettingsSheet.Script) },
        )
        SettingsRow(
            label = s["profile.settings.audio_rate"],
            value = audioRateText(settings.audioRate),
            onClick = { onOpen(SettingsSheet.AudioRate) },
        )
        SettingsToggle(
            label = s["profile.settings.autoplay"],
            checked = settings.autoplayAudio,
            onChange = { onChange(SettingsChange.AutoplayAudio(it)) },
        )
        SettingsRow(
            label = s["profile.row.sound"],
            value = s[if (settings.soundOn) "profile.me.sound.on" else "profile.me.sound.off"],
            onClick = { onOpen(SettingsSheet.Sound) },
        )
    }
}

/** AI 组：总开关与卡片默认展开。 */
@Composable
internal fun AiGroup(settings: UserSettings, onChange: (SettingsChange) -> Unit) {
    val s = LocalStrings.current
    SettingsGroup(title = s["profile.settings.group.ai"]) {
        SettingsToggle(
            label = s["profile.settings.ai.enabled"],
            checked = settings.aiEnabled,
            onChange = { onChange(SettingsChange.AiEnabled(it)) },
        )
        SettingsToggle(
            label = s["profile.settings.ai.expanded"],
            checked = settings.aiExpanded,
            onChange = { onChange(SettingsChange.AiExpanded(it)) },
        )
    }
}

/** 提醒组：每日学习提醒时间与复习到期提醒。 */
@Composable
internal fun ReminderGroup(
    settings: UserSettings,
    onOpen: (SettingsSheet) -> Unit,
    onChange: (SettingsChange) -> Unit,
) {
    val s = LocalStrings.current
    SettingsGroup(title = s["profile.settings.group.reminder"]) {
        SettingsRow(
            label = s["profile.settings.reminder.daily"],
            value = reminderValueText(settings.reminderMinuteOfDay, s),
            onClick = { onOpen(SettingsSheet.Reminder) },
        )
        SettingsToggle(
            label = s["profile.settings.reminder.review"],
            checked = settings.reviewReminder,
            onChange = { onChange(SettingsChange.ReviewReminder(it)) },
        )
    }
}

/** 离线与存储组：占用占位「—」跳 StorageRoute（页面在 E-1），自动下载与清晰度。 */
@Composable
internal fun OfflineGroup(
    state: SettingsUiState,
    nav: Navigator,
    onOpen: (SettingsSheet) -> Unit,
    onChange: (SettingsChange) -> Unit,
) {
    val s = LocalStrings.current
    val settings = state.settings
    SettingsGroup(title = s["profile.settings.group.offline"]) {
        SettingsRow(
            label = s["profile.settings.offline.used"],
            value = s["profile.settings.value.none"],
            onClick = { nav.go(Route.StorageRoute) },
        )
        SettingsToggle(
            label = s["profile.settings.offline.auto_next"],
            checked = settings.autoDownloadNextUnit,
            onChange = { onChange(SettingsChange.AutoDownloadNextUnit(it)) },
        )
        SettingsToggle(
            label = s["profile.settings.offline.wifi_only"],
            checked = settings.wifiOnlyDownload,
            onChange = { onChange(SettingsChange.WifiOnlyDownload(it)) },
        )
        SettingsRow(
            label = s["profile.settings.offline.video_quality"],
            value = s[VideoQualitySetting.from(settings.videoQuality).labelKey],
            onClick = { onOpen(SettingsSheet.VideoQuality) },
        )
    }
}

/** 外观组：界面语言、字号、深色模式、皮肤。 */
@Composable
internal fun AppearanceGroup(
    state: SettingsUiState,
    onOpen: (SettingsSheet) -> Unit,
    onChange: (SettingsChange) -> Unit,
) {
    val s = LocalStrings.current
    val settings = state.settings
    SettingsGroup(title = s["profile.settings.group.appearance"]) {
        SettingsRow(
            label = s["profile.lang.ui"],
            value = languageName(settings.uiLang, state.config.langNames),
            onClick = { onOpen(SettingsSheet.Language) },
        )
        SettingsRow(
            label = s["profile.settings.appearance.font_size"],
            value = s[FontSizeSetting.from(settings.fontScale).labelKey],
            onClick = { onOpen(SettingsSheet.FontSize) },
        )
        SettingsRow(
            label = s["profile.settings.appearance.dark"],
            value = s[DarkModeSetting.from(settings.darkMode).labelKey],
            onClick = { onOpen(SettingsSheet.DarkMode) },
        )
        SettingsRow(
            label = s["profile.row.theme"],
            value = skinName(settings.skinId, state.config, s),
            onClick = { onOpen(SettingsSheet.Theme) },
        )
    }
}

/** 账号与安全组：登录方式、退出登录、注销账号。 */
@Composable
internal fun AccountGroup(
    session: Session?,
    nav: Navigator,
    onOpenLogout: () -> Unit,
    onOpenDelete: () -> Unit,
) {
    val s = LocalStrings.current
    val signedIn = canSignOut(session)
    SettingsGroup(title = s["profile.settings.group.account"]) {
        SettingsRow(
            label = s["profile.settings.account.method"],
            value = s[loginMethodKey(session)],
            onClick = if (session == null || session.guest) {
                { nav.go(Route.LoginRoute("save_progress")) }
            } else {
                null
            },
        )
        if (!signedIn) {
            SettingsRow(
                label = s["profile.settings.account.sign_in"],
                onClick = { nav.go(Route.LoginRoute("save_progress")) },
            )
        } else {
            SettingsRow(
                label = s["profile.logout"],
                onClick = onOpenLogout,
            )
            // 游客没有后端账号，不显示注销入口。
            if (session?.guest == false) {
                SettingsRow(
                    label = s["profile.settings.account.delete"],
                    onClick = onOpenDelete,
                )
            }
        }
    }
}

/**
 * 关于与帮助组：联系老师（support 有渠道才显示）、隐私政策 / 用户协议（SupportContact 有地址才显示，
 * 用平台 links 打开）、版本号。
 */
@Composable
internal fun AboutGroup(
    state: SettingsUiState,
    onOpen: (SettingsSheet) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val s = LocalStrings.current
    val support = state.config.support
    SettingsGroup(title = s["profile.settings.group.about"]) {
        if (support.any) {
            SettingsRow(
                label = s["profile.me.row.contact"],
                value = contactValue(support, s),
                onClick = { onOpen(SettingsSheet.Contact) },
            )
        }
        support.privacyUrl?.takeIf { it.isNotBlank() }?.let { url ->
            SettingsRow(
                label = s["profile.settings.about.privacy"],
                onClick = { onOpenUrl(url) },
            )
        }
        support.termsUrl?.takeIf { it.isNotBlank() }?.let { url ->
            SettingsRow(
                label = s["profile.settings.about.terms"],
                onClick = { onOpenUrl(url) },
            )
        }
        SettingsRow(
            label = s["profile.settings.about.version"],
            value = s.format("profile.settings.about.version_value", state.versionCode),
        )
    }
}

/** 单选面板：标题 + 若干 [OptionRow]；选中后关闭面板，具体写回由调用方处理。 */
@Composable
internal fun ChoiceSheet(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val t = LocalTokens.current
    BottomSheet(onDismiss = onDismiss) {
        EText(title, style = TextStyles.H2, color = t.colors.ink, maxLines = 1)
        Spacer(Modifier.size(t.spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            options.forEachIndexed { index, label ->
                OptionRow(
                    label = label,
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

private val TopBarAction = 40.dp
