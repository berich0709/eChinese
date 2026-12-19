package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Links
import com.echinese.feature.profile.LanguageMenuSheet
import com.echinese.feature.profile.ReminderSheet
import com.echinese.feature.profile.SoundSheet
import kotlinx.coroutines.launch

/** 设置页需要的不可变状态：设置、会话（登录方式 / 退出）、服务端配置与版本号。 */
internal data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val session: Session? = null,
    val displayName: String = "",
    val level: Int? = null,
    val config: AppConfig = AppConfig(),
    val versionCode: Int = 0,
)

/** 设置页打开的底部面板。 */
internal enum class SettingsSheet { Language, Theme, DarkMode, Sound, Reminder, AudioRate, Contact }

/**
 * 设置页（产品设计 v1，docs/sop/19 第 07 节）：学习 / AI / 提醒 / 离线与存储 / 外观 / 账号与安全 / 关于与帮助 七组。
 *
 * 只读 [SettingsUiState]，所有修改都以 [SettingsChange] 向上回调（单向数据流）；语言 / 皮肤 / 声音 / 提醒
 * 复用现有的底部面板。隐私政策 / 用户协议没有可用的链接字段（AppConfig.support 只有联系渠道）时整行隐藏。
 * 深色模式（XLG-CS-1）已接上：跟随系统 / 浅色 / 深色写回 UserSettings.darkMode。未接线的字号 / 繁简 /
 * 视频清晰度 / 复习提醒先不渲染行与面板（P1-11，产品决定 12-15），字段与持久化保留。
 */
@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    nav: Navigator,
    links: Links,
    onChange: (SettingsChange) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: suspend (currentPassword: String) -> DeleteAccountResult,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val settings = state.settings
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var logout by remember { mutableStateOf(false) }
    var deleteSheet by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }
    var deleteBusy by remember { mutableStateOf(false) }
    var deleteErrorKey by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.xs,
                bottom = t.spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            item(key = "settings-top") { SettingsTopBar(nav) }
            item(key = "settings-learning") {
                LearningGroup(state, onOpen = { sheet = it }, onChange = onChange)
            }
            item(key = "settings-ai") { AiGroup(settings, onChange) }
            item(key = "settings-reminder") {
                ReminderGroup(settings, onOpen = { sheet = it })
            }
            item(key = "settings-offline") {
                OfflineGroup(state, nav, onChange = onChange)
            }
            item(key = "settings-appearance") {
                AppearanceGroup(state, onOpen = { sheet = it }, onChange = onChange)
            }
            item(key = "settings-account") {
                AccountGroup(
                    session = state.session,
                    nav = nav,
                    onOpenLogout = { logout = true },
                    onOpenDelete = {
                        deletePassword = ""
                        deleteErrorKey = null
                        deleteSheet = true
                    },
                )
            }
            item(key = "settings-about") {
                AboutGroup(
                    state = state,
                    onOpen = { sheet = it },
                    onOpenUrl = { url ->
                        if (!links.open(url)) toast = s["profile.settings.about.open_failed"]
                    },
                )
            }
        }
        when (sheet) {
            SettingsSheet.Language -> LanguageMenuSheet(
                uiLang = settings.uiLang,
                explainLang = settings.explainLang,
                pinyinDisplay = settings.pinyinDisplay,
                onDismiss = { sheet = null },
                onUiLang = { lang -> onChange(SettingsChange.UiLang(lang)) },
                onExplainLang = { lang -> onChange(SettingsChange.ExplainLang(lang)) },
                onPinyinDisplay = { value -> onChange(SettingsChange.PinyinDisplay(value)) },
                uiLangs = state.config.uiLangs,
                explainLangs = state.config.explainLangs,
                langNames = state.config.langNames,
            )

            SettingsSheet.Theme -> ThemeSheet(
                skinId = settings.skinId,
                config = state.config,
                onDismiss = { sheet = null },
                onSkin = { skinId ->
                    sheet = null
                    onChange(SettingsChange.SkinId(skinId))
                },
            )

            SettingsSheet.DarkMode -> ChoiceSheet(
                title = s["profile.settings.appearance.dark"],
                options = DarkModeSetting.entries.map { s[it.labelKey] },
                selectedIndex = DarkModeSetting.from(settings.darkMode).ordinal,
                onDismiss = { sheet = null },
            ) { index ->
                sheet = null
                onChange(SettingsChange.DarkMode(DarkModeSetting.entries[index].value))
            }

            SettingsSheet.Sound -> SoundSheet(
                soundOn = settings.soundOn,
                hapticsOn = settings.hapticsOn,
                onDismiss = { sheet = null },
                onSoundOn = { onChange(SettingsChange.SoundOn(it)) },
                onHapticsOn = { onChange(SettingsChange.HapticsOn(it)) },
            )

            SettingsSheet.Reminder -> ReminderSheet(
                minuteOfDay = settings.reminderMinuteOfDay,
                onDismiss = { sheet = null },
                onMinuteSelected = { onChange(SettingsChange.ReminderMinute(it)) },
            )

            SettingsSheet.AudioRate -> ChoiceSheet(
                title = s["profile.settings.audio_rate"],
                options = AUDIO_RATE_OPTIONS.map { audioRateText(it) },
                selectedIndex = AUDIO_RATE_OPTIONS.indexOfFirst { isSameAudioRate(it, settings.audioRate) }
                    .coerceAtLeast(0),
                onDismiss = { sheet = null },
            ) { index ->
                sheet = null
                onChange(SettingsChange.AudioRate(AUDIO_RATE_OPTIONS[index]))
            }

            SettingsSheet.Contact -> ContactSheet(
                support = state.config.support,
                displayName = state.displayName,
                level = state.level,
                links = links,
                onDismiss = { sheet = null },
                onMissing = { message -> toast = message },
            )

            null -> Unit
        }
        MeLogoutSheet(
            visible = logout,
            onDismiss = { logout = false },
            onSignOut = {
                logout = false
                onSignOut()
            },
        )
        DeleteAccountSheet(
            visible = deleteSheet,
            password = deletePassword,
            onPasswordChange = {
                deletePassword = it
                deleteErrorKey = null
            },
            busy = deleteBusy,
            errorKey = deleteErrorKey,
            onDismiss = {
                if (!deleteBusy) {
                    deleteSheet = false
                    deletePassword = ""
                    deleteErrorKey = null
                }
            },
            onSubmit = {
                if (!deleteBusy && deletePassword.isNotEmpty()) {
                    scope.launch {
                        deleteBusy = true
                        deleteErrorKey = null
                        when (val result = onDeleteAccount(deletePassword)) {
                            is DeleteAccountResult.Done -> {
                                deleteBusy = false
                                deleteSheet = false
                                deletePassword = ""
                                toast = deleteDoneText(s, result.dueAt)
                            }

                            is DeleteAccountResult.Failed -> {
                                deleteBusy = false
                                deleteErrorKey = result.messageKey
                            }
                        }
                    }
                }
            },
        )
        Toast(message = toast.orEmpty(), visible = toast != null, onDismiss = { toast = null })
    }
}
