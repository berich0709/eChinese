package com.echinese.feature.profile.me

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.DemoDataTools
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.overlay.ConfirmSheet
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.platform.api.Links
import com.echinese.core.platform.api.NoopLinks
import com.echinese.feature.profile.LanguageMenuSheet
import com.echinese.feature.profile.ReminderSheet
import com.echinese.feature.profile.SoundSheet
import com.echinese.feature.profile.reminderValueText
import kotlinx.coroutines.launch

/** 「我的」页里的面板：语言（界面 / 讲解 / 拼音）、主题、声音与震动、每日提醒、联系老师。 */
private enum class MeSheet { Language, Theme, Sound, Reminder, Contact }

/**
 * P24 我的：头部、目标卡、本周记录、提分曲线、周报 / 收藏 / 设置入口；
 * 演示包（[DemoDataTools] 不为 null）还在底部显示演示专区：载入 3 周记录 / 清空记录。
 * 整页一个 LazyColumn；设置面板只存在于页面状态，不走路由（与 v1 设置页一致）。
 */
@Composable
internal fun MeScreen(
    state: MeUiState,
    nav: Navigator,
    demo: DemoDataTools?,
    account: AccountRepository,
    onSignOut: (saveProgress: Boolean) -> Unit,
    onUiLang: (LangCode) -> Unit,
    onExplainLang: (LangCode) -> Unit,
    onPinyinDisplay: (String) -> Unit,
    onSkin: (String) -> Unit,
    onSoundOn: (Boolean) -> Unit,
    onHapticsOn: (Boolean) -> Unit,
    onReminderMinute: (Int?) -> Unit,
    links: Links = NoopLinks,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    var sheet by remember { mutableStateOf<MeSheet?>(null) }
    var logoutSheet by remember { mutableStateOf<LogoutSheet?>(null) }
    var demoBusy by remember { mutableStateOf<DemoAction?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var openLearnAfterToast by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val demoTools = demo
    // 演示数据工具只写本机学习记录；成功后仓库的 Flow 会自己刷新，这里只负责忙碌态与提示。
    val onLoadDemo: () -> Unit = {
        if (demoTools != null && demoBusy == null) {
            openLearnAfterToast = false
            demoBusy = DemoAction.Load
            scope.launch {
                val ok = runDemoAction { demoTools.loadDemoHistory() }
                demoBusy = null
                toast = s[if (ok) "profile.me.demo.loaded" else "profile.me.demo.failed"]
            }
        }
    }
    val onClearDemo: () -> Unit = {
        if (demoTools != null && demoBusy == null) confirmClear = true
    }
    val onClearConfirmed: () -> Unit = {
        confirmClear = false
        if (demoTools != null && demoBusy == null) {
            openLearnAfterToast = false
            demoBusy = DemoAction.Clear
            scope.launch {
                val ok = runDemoAction { demoTools.clearAll() }
                demoBusy = null
                toast = s[if (ok) "profile.me.demo.cleared" else "profile.me.demo.failed"]
                // 清空后学习首页应回到新用户流程（V-10 的「设定目标」引导卡）；
                // 等提示条播完再切 Tab，保证用户能看到「已清空」。
                openLearnAfterToast = ok
            }
        }
    }
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        if (state.loaded) {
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
                item(key = "me-header") { MeHeader(state, nav) }
                item(key = "me-goal") { GoalCard(state, nav) }
                item(key = "me-week") { WeekCard(state) }
                item(key = "me-curve") { CurveCard(state.curve) }
                item(key = "me-menu") { MeMenu(state, nav, onOpen = { sheet = it }) }
                // 退出登录：菜单下面、演示专区上面；没有会话时 MeLogoutRow 整行不渲染。
                item(key = "me-logout") { MeLogoutRow(account, onOpen = { logoutSheet = it }) }
                if (demoSectionVisible(demoTools)) {
                    item(key = "me-demo") {
                        DemoSection(
                            demo = demoTools,
                            busy = demoBusy,
                            onLoad = onLoadDemo,
                            onClear = onClearDemo,
                        )
                    }
                }
            }
        }
        sheet?.let { kind ->
            when (kind) {
                MeSheet.Language -> LanguageMenuSheet(
                    uiLang = state.settings.uiLang,
                    explainLang = state.settings.explainLang,
                    pinyinDisplay = state.settings.pinyinDisplay,
                    onDismiss = { sheet = null },
                    onUiLang = onUiLang,
                    onExplainLang = onExplainLang,
                    onPinyinDisplay = onPinyinDisplay,
                    uiLangs = state.uiLangs,
                    explainLangs = state.explainLangs,
                    langNames = state.langNames,
                )

                MeSheet.Theme -> ThemeSheet(
                    skinId = state.settings.skinId,
                    config = state.config,
                    onDismiss = { sheet = null },
                    onSkin = { skinId ->
                        sheet = null
                        onSkin(skinId)
                    },
                )

                MeSheet.Sound -> SoundSheet(
                    soundOn = state.settings.soundOn,
                    hapticsOn = state.settings.hapticsOn,
                    onDismiss = { sheet = null },
                    onSoundOn = onSoundOn,
                    onHapticsOn = onHapticsOn,
                )

                MeSheet.Reminder -> ReminderSheet(
                    minuteOfDay = state.settings.reminderMinuteOfDay,
                    onDismiss = { sheet = null },
                    onMinuteSelected = onReminderMinute,
                )

                MeSheet.Contact -> ContactSheet(
                    support = state.config.support,
                    displayName = state.displayName,
                    level = state.goal?.level,
                    links = links,
                    onDismiss = { sheet = null },
                    onMissing = { message -> toast = message },
                )
            }
        }
        MeLogoutSheet(kind = logoutSheet, onDismiss = { logoutSheet = null }, onSignOut = onSignOut)
        if (confirmClear) {
            ConfirmSheet(
                title = s["profile.me.demo.clear_title"],
                message = s["profile.me.demo.clear_message"],
                primaryText = s["profile.me.demo.cancel"],
                onPrimary = { confirmClear = false },
                onDismiss = { confirmClear = false },
                dangerText = s["profile.me.demo.clear_confirm"],
                onDanger = onClearConfirmed,
            )
        }
        Toast(
            message = toast.orEmpty(),
            visible = toast != null,
            onDismiss = {
                toast = null
                if (openLearnAfterToast) {
                    openLearnAfterToast = false
                    // 先切到学习 Tab；再调一次让它清空自己的返回栈回到根页
                    // （NavState：再次点当前 Tab 清空到根），保证看到的是首页的「设定目标」引导卡。
                    nav.switchTab(LEARN_TAB)
                    nav.switchTab(LEARN_TAB)
                }
            },
        )
    }
}

/** 头像、昵称（没有昵称时「游客」）与登录入口。 */
@Composable
private fun MeHeader(state: MeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val name = state.displayName.trim().ifBlank { s["profile.me.guest"] }
    val initial = name.firstOrNull()?.uppercaseChar()?.toString().orEmpty().ifEmpty { "?" }
    Row(
        Modifier.fillMaxWidth().padding(top = t.spacing.xs, bottom = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.lg),
    ) {
        Box(
            Modifier.size(AvatarSize).clip(CircleShape).background(t.colors.brand),
            contentAlignment = Alignment.Center,
        ) {
            EText(initial, style = TextStyles.PageTitle, color = t.colors.onBrand, maxLines = 1)
        }
        EText(
            text = name,
            modifier = Modifier.weight(1f),
            style = TextStyles.Question,
            color = t.colors.ink,
            maxLines = 1,
        )
        if (state.guest) {
            SmallButton(
                text = s["profile.me.sign_in"],
                onClick = { nav.go(Route.LoginRoute("save_progress")) },
                primary = true,
            )
        }
    }
}

/** 目标卡：HSK 等级、考试日期、每天分钟数；整卡点进目标设置页。 */
@Composable
private fun GoalCard(state: MeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = { nav.go(Route.GoalRoute()) },
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = s["profile.me.goal.title"],
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                if (state.goal == null) {
                    EText(
                        text = s["profile.me.goal.empty_title"],
                        style = TextStyles.Title,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    EText(
                        text = s["profile.me.goal.empty_desc"],
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                } else {
                    EText(
                        text = s.format("profile.me.goal.hsk", state.goal.level),
                        style = TextStyles.Title,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    EText(
                        text = goalSubtitle(state.goal, state.examMs, s),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
            EIcon(EIcons.ChevR, t.colors.muted, size = ChevronSize)
        }
    }
}

/** 目标卡的副行：「考试 2027年3月12日 · 每天 15 分钟」；没有日期时只显示每天分钟数。 */
internal fun goalSubtitle(goal: Goal, examMs: Long?, strings: Strings): String =
    if (examMs != null) {
        strings.format("profile.me.goal.sub", strings.formatDate(examMs), goal.dailyMinutes)
    } else {
        strings.format("profile.me.goal.sub_no_exam", goal.dailyMinutes)
    }

/** 周报 / 收藏 / 语言 / 主题 / 音效 / 提醒六个入口，一张分组卡。 */
@Composable
private fun MeMenu(state: MeUiState, nav: Navigator, onOpen: (MeSheet) -> Unit) {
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

private val AvatarSize = 56.dp
private val ChevronSize = 18.dp

/** 没有目标时收藏页落到 HSK 1（服务端没有目标就没有级别，这里给一个安全的兜底）。 */
private const val DEFAULT_LEVEL = 1

/** PointsRoute.kind：收藏筛选。 */
private const val FAVORITE_KIND = "favorite"

/** 学习 Tab 的 id（StudyTab.type）：清空记录 / 退出登录后清掉各 Tab 的返回栈。 */
internal const val LEARN_TAB = "learn"
