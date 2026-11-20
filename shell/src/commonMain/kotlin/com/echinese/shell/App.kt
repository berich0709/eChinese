package com.echinese.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionDeviceTier
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.motionLevelFor
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.route.Route
import com.echinese.feature.account.demo.QuickCheckLoginGate
import com.echinese.feature.profile.LocalAppProgress
import com.echinese.shell.nav.NavHost
import com.echinese.shell.nav.NavState
import com.echinese.shell.tabs.fallbackTab
import com.echinese.shell.tabs.planTabs

/**
 * 应用根界面：主题 + 文案 + 导航宿主。Tab 与二级页全部来自 [Plugins]（新增板块不改这里）。
 * 系统返回键由平台壳调 [AppGraph.nav] 的 backOrExit()。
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
    val hasProgress by graph.localProgress.hasProgress.collectAsState()
    // 每日学习提醒：设置变化就重排本机通知；桌面 / 测试环境注入的是 NoopReminders。
    LaunchedEffect(settings.reminderMinuteOfDay) {
        graph.platform.reminders.schedule(settings.reminderMinuteOfDay)
    }
    val registered = remember(graph) { Plugins.tabs(graph) }
    val tabs = remember(registered, config.tabs, session) { planTabs(registered, config.tabs, session) }
    val screens = remember(graph) { Plugins.screens(graph) }
    // 当前 Tab 被配置移除（例如退出登录后班级 Tab 消失）时切到新列表的第一个，避免停在不可见页。
    LaunchedEffect(tabs) {
        fallbackTab(tabs, graph.nav.currentTab)?.let(graph.nav::switchTab)
    }
    // 动效按设备档位和省流量设置分级（低端机关闭动效）；测试可以强制指定
    val motion = motionOverride ?: motionLevelFor(MotionDeviceTier.valueOf(graph.platform.device.tier.name), settings.dataSaver)
    // 登录门：没有登录时整屏显示登录页（演示模式可用演示账号一键登录）；登录成功后回到学习 Tab
    val loginEntry = remember(screens) { screens.firstOrNull { it.route.isInstance(Route.LoginRoute()) } }
    val gated = requireLogin && session == null && loginEntry != null
    // 登录门：启动时已经登录（持久化会话）不算一次登录，不会自动进入快速测试。
    val quickCheckGate = remember(graph) { QuickCheckLoginGate(session?.userId) }
    LaunchedEffect(session?.userId, requireLogin) {
        // 会话为空 → 非空这一次变化：先回到学习 Tab，再按本机进度决定是否进入快速测试。
        // Mock（单测）模式没有登录门，允许直接进 App；快速测试只在演示 / 正式模式的登录成功后进入。
        val openQuickCheck = requireLogin && quickCheckGate.shouldOpen(session?.userId, hasProgress)
        if (session != null) {
            graph.nav.switchTab(NavState.LEARN_TAB)
            if (openQuickCheck) graph.nav.go(Route.QuickCheckRoute())
        }
    }
    CompositionLocalProvider(LocalAppProgress provides graph.localProgress) {
        ETheme(tokens = Skins.byId(settings.skinId), strings = Strings(settings.uiLang, Plugins.strings), motion = motion, fontFamily = fontFamily) {
            if (gated) loginEntry!!.Content(Route.LoginRoute("start"), graph.nav)
            else NavHost(tabs, screens, graph.nav, session)
        }
    }
}
