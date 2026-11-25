package com.echinese.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.LangCode
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * 「我的」Tab（原型 #s-me）：头像与目标、四格统计、课程与权益 / 下载 / 班级 / 扫码、
 * 语言 / 主题、退出登录。整页一个 LazyColumn。
 *
 * 选择面板由页面内的 [ProfileScreen] 状态控制，不走路由；语言面板选完后留在面板里，
 * 主题面板选完后关闭，两者都由调用方写回设置。
 */
@Composable
internal fun ProfileScreen(
    state: ProfileUiState,
    nav: Navigator,
    onUiLangSelected: (LangCode) -> Unit,
    onExplainLangSelected: (LangCode) -> Unit,
    onPinyinDisplaySelected: (String) -> Unit,
    onSkinSelected: (String) -> Unit,
    onSignOut: () -> Unit,
    onDiscardSignOut: () -> Unit = onSignOut,
    onSoundOnChanged: (Boolean) -> Unit = {},
    onHapticsOnChanged: (Boolean) -> Unit = {},
    onReminderMinuteSelected: (Int?) -> Unit = {},
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val debugInfo = LocalProfileDebugInfo.current
    var sheet by remember { mutableStateOf<ProfileSheet?>(null) }
    var demoLogout by remember { mutableStateOf(false) }
    var debugSheet by remember { mutableStateOf(false) }
    var versionLongPresses by remember { mutableStateOf(0) }

    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.xs,
                bottom = t.spacing.xxl,
            ),
        ) {
            item(key = "profile-header") {
                ProfileHeader(
                    state = state,
                    strings = strings,
                    onSignIn = { nav.go(Route.LoginRoute("save_progress")) },
                )
            }
            item(key = "profile-stats") {
                ProfileStats(state, strings)
            }
            // 练习 Tab 归位的内容：生词本、拼音表。没有拼音表数量语义，第二行只显示入口箭头。
            item(key = "profile-menu-learning") {
                MenuGroup(Modifier.padding(top = t.spacing.md)) {
                    MenuRow(
                        icon = EIcons.Cards,
                        label = strings["profile.row.words"],
                        value = strings.format("profile.words_count", state.wordCount),
                        onClick = { nav.go(Route.ReviewRoute(REVIEW_SOURCE_WORDS)) },
                        first = true,
                    )
                    MenuRow(
                        icon = EIcons.Speaker,
                        label = strings["profile.row.pinyin"],
                        onClick = { nav.go(Route.PinyinChartRoute) },
                    )
                }
            }
            item(key = "profile-menu-main") {
                MenuGroup(Modifier.padding(top = t.spacing.md)) {
                    MenuRow(
                        icon = EIcons.Key,
                        label = strings["profile.row.access"],
                        value = strings.format("profile.access_active", state.entitlementCount),
                        first = true,
                    )
                    MenuRow(
                        icon = EIcons.Download,
                        label = strings["profile.row.downloads"],
                        value = strings.format("profile.mb", downloadMegabytes(state.usedBytes)),
                        onClick = { nav.go(Route.DownloadsRoute) },
                    )
                    val org = state.orgShortName
                    MenuRow(
                        icon = EIcons.Class,
                        label = strings["profile.row.class"],
                        value = org,
                        onClick = org?.let { { nav.go(Route.TabRoute(CLASS_TAB)) } },
                    )
                    MenuRow(
                        icon = EIcons.Qr,
                        label = strings["profile.row.scan"],
                        onClick = { nav.go(Route.ScanRoute) },
                    )
                }
            }
            item(key = "profile-menu-settings") {
                MenuGroup(Modifier.padding(top = t.spacing.md)) {
                    MenuRow(
                        icon = EIcons.Globe,
                        label = strings["profile.lang.title"],
                        value = languageName(state.uiLang, state.langNames),
                        onClick = { sheet = ProfileSheet.Language },
                        first = true,
                    )
                    MenuRow(
                        icon = EIcons.Palette,
                        label = strings["profile.row.theme"],
                        value = strings["profile.skin.${Skins.byId(state.skinId).skinId}"],
                        onClick = { sheet = ProfileSheet.Theme },
                    )
                    MenuRow(
                        icon = EIcons.Speaker,
                        label = strings["profile.row.sound"],
                        onClick = { sheet = ProfileSheet.Sound },
                    )
                    MenuRow(
                        icon = EIcons.Bell,
                        label = strings["profile.row.reminder"],
                        value = reminderValueText(state.reminderMinuteOfDay, strings),
                        onClick = { sheet = ProfileSheet.Reminder },
                    )
                }
            }
            item(key = "profile-logout") {
                MenuGroup(Modifier.padding(top = t.spacing.md)) {
                    MenuRow(
                        icon = EIcons.Logout,
                        label = strings["profile.logout"],
                        onClick = {
                            if (isDemoAccount(state.session)) demoLogout = true else onSignOut()
                        },
                        danger = true,
                        showChevron = false,
                        first = true,
                    )
                }
            }
            if (debugInfo != null) {
                item(key = "profile-version") {
                    ProfileVersionFooter(
                        versionCode = debugInfo.appVersionCode,
                        onLongPress = {
                            versionLongPresses += 1
                            if (versionLongPresses >= DEBUG_LONG_PRESS_COUNT) {
                                versionLongPresses = 0
                                debugSheet = true
                            }
                        },
                    )
                }
            }
        }

        sheet?.let { kind ->
            when (kind) {
                ProfileSheet.Language -> LanguageMenuSheet(
                    uiLang = state.uiLang,
                    explainLang = state.explainLang,
                    pinyinDisplay = state.pinyinDisplay,
                    onDismiss = { sheet = null },
                    onUiLang = onUiLangSelected,
                    onExplainLang = onExplainLangSelected,
                    onPinyinDisplay = onPinyinDisplaySelected,
                    uiLangs = state.uiLangs,
                    explainLangs = state.explainLangs,
                    langNames = state.langNames,
                )

                ProfileSheet.Theme -> ThemeSheet(
                    skinId = state.skinId,
                    onDismiss = { sheet = null },
                    onSkin = { id ->
                        sheet = null
                        onSkinSelected(id)
                    },
                )

                ProfileSheet.Sound -> SoundSheet(
                    soundOn = state.soundOn,
                    hapticsOn = state.hapticsOn,
                    onDismiss = { sheet = null },
                    onSoundOn = onSoundOnChanged,
                    onHapticsOn = onHapticsOnChanged,
                )

                ProfileSheet.Reminder -> ReminderSheet(
                    minuteOfDay = state.reminderMinuteOfDay,
                    onDismiss = { sheet = null },
                    onMinuteSelected = onReminderMinuteSelected,
                )
            }
        }

        if (demoLogout) {
            DemoLogoutSheet(
                onDismiss = { demoLogout = false },
                onSave = {
                    demoLogout = false
                    onSignOut()
                },
                onDiscard = {
                    demoLogout = false
                    onDiscardSignOut()
                },
            )
        }

        if (debugSheet && debugInfo != null) {
            ProfileDebugSheet(info = debugInfo, onDismiss = { debugSheet = false })
        }
    }
}

/** 头像、姓名、目标；游客时姓名显示「游客」并给出登录入口。 */
@Composable
private fun ProfileHeader(
    state: ProfileUiState,
    strings: Strings,
    onSignIn: () -> Unit,
) {
    val t = LocalTokens.current
    val displayName = state.session?.displayName?.trim().orEmpty()
    val guest = displayName.isEmpty()
    val name = if (guest) strings["profile.guest"] else displayName
    val initial = name.firstOrNull()?.uppercaseChar()?.toString().orEmpty().ifEmpty { "?" }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs, bottom = t.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.lg),
    ) {
        Avatar(initial)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            EText(name, style = TextStyles.Question, color = t.colors.ink, maxLines = 1)
            state.goal?.let { goal ->
                EText(
                    text = goalText(goal, strings),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
        if (guest) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(t.radii.sm))
                    .clickable(role = Role.Button, onClick = onSignIn)
                    .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
            ) {
                EText(strings["profile.sign_in"], style = TextStyles.Label, color = t.colors.brandInk, maxLines = 1)
            }
        }
    }
}

/** 品牌色圆形底 + 姓名首字母，外面的浅色圆环对应原型 4px brand-soft 描边。 */
@Composable
private fun Avatar(initial: String) {
    val t = LocalTokens.current
    Box(
        Modifier.size(AVATAR_RING).clip(CircleShape).background(t.colors.brandSoft),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(AVATAR_SIZE).clip(CircleShape).background(t.colors.brand),
            contentAlignment = Alignment.Center,
        ) {
            EText(initial, style = TextStyles.PageTitle, color = t.colors.onBrand, maxLines = 1)
        }
    }
}

private const val ME_TAB = "me"
private const val CLASS_TAB = "class"

/** 复习来源：生词本（feature:practice 的复习页按 source 取题）。 */
private const val REVIEW_SOURCE_WORDS = "words"
private val AVATAR_RING = 74.dp
private val AVATAR_SIZE = 66.dp
