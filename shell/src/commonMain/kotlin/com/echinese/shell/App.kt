package com.echinese.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionDeviceTier
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.motionLevelFor
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.shell.nav.NavHost
import com.echinese.shell.tabs.fallbackTab
import com.echinese.shell.tabs.planTabs

/**
 * 应用根界面：主题 + 文案 + 导航宿主。Tab 与二级页全部来自 [Plugins]（新增板块不改这里）。
 * 系统返回键由平台壳调 [AppGraph.nav] 的 backOrExit()。
 */
@Composable
fun App(graph: AppGraph, motionOverride: MotionLevel? = null) {
    val settings by graph.repos.settings.settings.collectAsState()
    val session by graph.repos.account.session.collectAsState()
    val config by graph.repos.config.config.collectAsState()
    val registered = remember(graph) { Plugins.tabs(graph) }
    val tabs = remember(registered, config.tabs, session) { planTabs(registered, config.tabs, session) }
    val screens = remember(graph) { Plugins.screens(graph) }
    // 当前 Tab 被配置移除（例如退出登录后班级 Tab 消失）时切到新列表的第一个，避免停在不可见页。
    LaunchedEffect(tabs) {
        fallbackTab(tabs, graph.nav.currentTab)?.let(graph.nav::switchTab)
    }
    // 动效按设备档位和省流量设置分级（低端机关闭动效）；测试可以强制指定
    val motion = motionOverride ?: motionLevelFor(MotionDeviceTier.valueOf(graph.platform.device.tier.name), settings.dataSaver)
    ETheme(tokens = Skins.byId(settings.skinId), strings = Strings(settings.uiLang, Plugins.strings), motion = motion) {
        NavHost(tabs, screens, graph.nav, session)
    }
}
