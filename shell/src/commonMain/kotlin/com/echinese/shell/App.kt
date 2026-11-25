package com.echinese.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import com.echinese.core.data.settings.createOnboardingStore
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionDeviceTier
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.motionLevelFor
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.feature.account.onboarding.LocalOnboardingStore
import com.echinese.feature.account.onboarding.OnboardingGate
import com.echinese.feature.account.onboarding.OnboardingStep
import com.echinese.feature.profile.LocalAppProgress
import com.echinese.feature.profile.LocalConfigRepository
import com.echinese.shell.nav.NavHost
import com.echinese.shell.nav.NavState
import com.echinese.shell.tabs.fallbackTab
import com.echinese.shell.tabs.planTabs

/**
 * 应用根界面：主题 + 文案 + 导航宿主。Tab 与二级页全部来自 [Plugins]（新增板块不改这里）。
 * 系统返回键由平台壳调 [AppGraph.nav] 的 backOrExit()。
 *
 * 首次启动顺序：欢迎（[Route.WelcomeRoute]，整屏门）→ 登录（整屏门）→ 目标（[Route.GoalRoute]）
 * → 快速测试（[Route.QuickCheckRoute]）→ 学习页；之后启动直接进学习页。
 * 欢迎 / 登录不在导航栈里，避免未登录时露出底下的 Tab；目标和快速测试是正常二级页，系统返回可用。
 */
@Composable
fun App(
    graph: AppGraph,
    motionOverride: MotionLevel? = null,
    requireLogin: Boolean = graph.requireLogin,
    /** 界面字体（Android 壳从 res/font 提供圆体）；null 用系统字体（截图测试）。 */
    fontFamily: FontFamily? = null,
) {
    val settings by graph.repos.settings.settings.collectAsState()
    val session by graph.repos.account.session.collectAsState()
    val config by graph.repos.config.config.collectAsState()
    // Y-01：服务端可下发某种语言的覆盖表（也可以是内置没有的新语言）。先发缓存再拉远端，
    // 没有缓存 / 断网时是空表，Strings 用内置三语按 id → en 回退。
    val overrides by graph.uiStrings.strings(settings.uiLang).collectAsState(emptyMap())
    val strings = remember(settings.uiLang, overrides) {
        Strings(settings.uiLang, Plugins.strings, overrides)
    }
    // 契约 v2：设定过目标就算「已开始」（v1 本机进度保留兼容）；新用户只自动进目标页，
    // 快速测试与结果页由目标页（GoalPlanEntry）自己串起来。
    val v1Progress by graph.localProgress.hasProgress.collectAsState()
    val v2Goal by graph.v2.study.goal().collectAsState()
    val hasProgress = v1Progress || v2Goal != null
    // 每日学习提醒：设置变化就重排本机通知；桌面 / 测试环境注入的是 NoopReminders。
    LaunchedEffect(settings.reminderMinuteOfDay) {
        graph.platform.reminders.schedule(settings.reminderMinuteOfDay)
    }
    val onboarding = remember(graph) { createOnboardingStore(graph.db) }
    val onboardingDone by onboarding.done.collectAsState()
    val registered = remember(graph) { Plugins.tabs(graph) }
    val tabs = remember(registered, config.tabs, session) { planTabs(registered, config.tabs, session) }
    val screens = remember(graph) { Plugins.screens(graph) }
    val welcomeEntry = remember(screens) { screens.firstOrNull { it.route.isInstance(Route.WelcomeRoute) } }
    val loginEntry = remember(screens) { screens.firstOrNull { it.route.isInstance(Route.LoginRoute()) } }
    // 当前 Tab 被配置移除（例如退出登录后班级 Tab 消失）时切到新列表的第一个，避免停在不可见页。
    LaunchedEffect(tabs) {
        fallbackTab(tabs, graph.nav.currentTab)?.let(graph.nav::switchTab)
    }
    // 动效按设备档位和省流量设置分级（低端机关闭动效）；测试可以强制指定
    val motion = motionOverride ?: motionLevelFor(MotionDeviceTier.valueOf(graph.platform.device.tier.name), settings.dataSaver)
    // 欢迎与登录都是整屏门；看过引导后不再显示欢迎，登录关闭可以回到欢迎看语言。
    var welcomeAgain by remember { mutableStateOf(false) }
    val showWelcome = requireLogin && welcomeEntry != null && (!onboardingDone || welcomeAgain)
    val gated = requireLogin && session == null && loginEntry != null
    val navSnapshot by graph.nav.state.collectAsState()
    val onboardingGate = remember(graph) { OnboardingGate(initialUserId = session?.userId) }

    // 登录成功后回到学习 Tab；目标 / 快速测试由 onboardingGate 决定是否自动压栈。
    LaunchedEffect(session?.userId, requireLogin) {
        if (requireLogin && session != null) graph.nav.switchTab(NavState.LEARN_TAB)
    }
    // 新手引导：登录且没有本机进度时，目标 → 快速测试；每步每次登录只自动进入一次。
    LaunchedEffect(requireLogin, showWelcome, session?.userId, hasProgress, navSnapshot.top) {
        if (!requireLogin) return@LaunchedEffect
        when (onboardingGate.next(session?.userId, hasProgress, navSnapshot.top)) {
            OnboardingStep.Goal -> graph.nav.go(Route.GoalRoute(onboarding = true))
            OnboardingStep.QuickCheck -> Unit
            null -> Unit
        }
    }
    // 登录页的「关闭」在未登录时回到欢迎（上一步）；登录成功后 loginEntry 调用的 back 不再改变页面。
    val loginNav = remember(graph) {
        object : Navigator {
            override fun go(route: Route) = graph.nav.go(route)
            override fun back() {
                if (graph.repos.account.session.value == null) welcomeAgain = true else graph.nav.back()
            }
            override fun switchTab(tab: String) = graph.nav.switchTab(tab)
            override fun replaceAll(tab: String, routes: List<Route>) = graph.nav.replaceAll(tab, routes)
            override fun popTo(inclusive: Boolean, predicate: (Route) -> Boolean) =
                graph.nav.popTo(inclusive, predicate)
        }
    }
    // 欢迎页的「开始」：onboarding/done 已由 WelcomeEntry 写入，这里只关掉整屏门（不往导航栈压登录页）。
    val welcomeNav = remember(graph) {
        object : Navigator {
            override fun go(route: Route) {
                if (route is Route.LoginRoute) welcomeAgain = false else graph.nav.go(route)
            }
            override fun back() {
                welcomeAgain = false
            }
            override fun switchTab(tab: String) = graph.nav.switchTab(tab)
            override fun replaceAll(tab: String, routes: List<Route>) = graph.nav.replaceAll(tab, routes)
            override fun popTo(inclusive: Boolean, predicate: (Route) -> Boolean) =
                graph.nav.popTo(inclusive, predicate)
        }
    }
    CompositionLocalProvider(
        LocalAppProgress provides graph.localProgress,
        LocalOnboardingStore provides onboarding,
        // v2「我的」页的设置面板通过环境取同一份 repos.config（Plugins 注册行不能改）。
        LocalConfigRepository provides graph.repos.config,
    ) {
        ETheme(tokens = Skins.resolve(settings.skinId, config.skinThemes), strings = strings, motion = motion, fontFamily = fontFamily, explainLang = settings.explainLang) {
            when {
                showWelcome -> welcomeEntry!!.Content(Route.WelcomeRoute, welcomeNav)
                gated -> loginEntry!!.Content(Route.LoginRoute("start"), loginNav)
                else -> NavHost(tabs, screens, graph.nav, session)
            }
        }
    }
}
