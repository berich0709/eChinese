package com.echinese.shell

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontFamily
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionDeviceTier
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.motionLevelFor
import com.echinese.core.designsystem.components.video.LocalVideoFullscreenHost
import com.echinese.core.designsystem.slot.LocalAiSlotHost
import com.echinese.core.designsystem.slot.LocalBackInterceptors
import com.echinese.core.designsystem.slot.LocalVideoPositions
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.account.Session
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.engine.step.stem.LocalAutoplayAudioSetting
import com.echinese.feature.account.onboard.createPurposeAskedStore
import com.echinese.feature.account.onboarding.LocalOnboardingStore
import com.echinese.feature.account.onboarding.OnboardingGate
import com.echinese.feature.account.onboarding.OnboardingStep
import com.echinese.feature.learn.LocalPerfLog
import com.echinese.feature.profile.LocalConfigRepository
import com.echinese.shell.ai.ShellAiSlotHost
import com.echinese.shell.nav.NavHost
import com.echinese.shell.nav.NavState
import com.echinese.shell.tabs.fallbackTab
import com.echinese.shell.tabs.planTabs
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 应用根界面：主题 + 文案 + 导航宿主。Tab 与二级页全部来自 [Plugins]（新增板块不改这里）。
 * 系统返回键由平台壳调 [AppGraph.nav] 的 backOrExit()。
 *
 * 首次启动顺序：欢迎（[Route.WelcomeRoute]，首次引导门）→ 登录（可关闭，游客也可直接学）→ 学习目的与目标
 * （[Route.GoalRoute]）→ 定级测试说明（[Route.QuickCheckRoute]）→ 课时播放器播定级题组 → 结果页 → 学习页；
 * 之后启动直接进学习页。登录不再是强制门：所有模式都从未登录开始，需要账号时从设置 / 触发页进登录页。
 * 目标里还没有学习目的的老用户，首次打开会补问一次（可跳过，记在本机 kv）。
 * 欢迎 / 登录不在导航栈里，避免未登录时露出底下的 Tab；目标页和课时播放器是正常二级页，系统返回可用。
 */
@Composable
fun App(
    graph: AppGraph,
    motionOverride: MotionLevel? = null,
    /** 界面字体（Android 壳从 res/font 提供圆体）；null 用系统字体（截图测试）。 */
    fontFamily: FontFamily? = null,
    /** 宋体（标题、课名、汉字；Android 壳从 res/font 提供子集）；null 用系统 Serif。 */
    serifFontFamily: FontFamily? = null,
) {
    val settings by graph.repos.settings.settings.collectAsState()
    val session by graph.repos.account.session.collectAsState()
    // 暗色独立于亮色皮肤：深色模式开 → dark，关 → 用户选的亮色皮肤，跟随系统（默认）看系统是否深色。
    val systemDark = isSystemInDarkTheme()
    // 回到前台（窗口重新获得焦点）时补发学习记录：engine 的课时页不感知生命周期，
    // 由根组合观察 LocalWindowInfo，平台壳不需要额外接线（CT-3）。
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(graph, windowInfo) {
        snapshotFlow { windowInfo.isWindowFocused }
            .distinctUntilChanged()
            .collect { focused -> if (focused) graph.onAppForeground() }
    }
    // 推送提示：前台收到的数据消息，显示服务端下发的 title（不是界面文案）。
    val pushToast by graph.pushToast.collectAsState()
    // 启动续期发现会话失效：显示一次「登录已过期，请重新登录」。
    val sessionExpired by graph.sessionExpired.collectAsState()
    val config by graph.repos.config.config.collectAsState()
    // Y-01：服务端可下发某种语言的覆盖表（也可以是内置没有的新语言）。先发缓存再拉远端，
    // 没有缓存 / 断网时是空表，Strings 用内置三语按 id → en 回退。
    val overrides by graph.uiStrings.strings(settings.uiLang).collectAsState(emptyMap())
    val strings = remember(settings.uiLang, overrides) {
        Strings(settings.uiLang, Plugins.strings, overrides)
    }
    // 首次流程只看这个账号在本机有没有目标（study.goal）：没有目标就进目标页，
    // 定级测试与结果页由目标页（GoalPlanEntry）自己串起来；有目标直接进学习页。
    val studyGoal by graph.repos.study.goal().collectAsState()
    val studyReady by graph.studyReady.collectAsState()
    val hasGoal = studyGoal != null
    // 每日学习提醒：设置变化就重排本机通知；桌面 / 测试环境注入的是 NoopReminders。
    LaunchedEffect(settings.reminderMinuteOfDay) {
        graph.platform.reminders.schedule(settings.reminderMinuteOfDay)
    }
    val onboarding = graph.onboarding
    val onboardingDone by onboarding.done.collectAsState()
    // 老用户补问学习目的只问一次：有数据库时持久化，没有时（截图测试）用内存版。
    val purposeAsked = remember(graph) { createPurposeAskedStore(graph.db) }
    val registered = remember(graph) { Plugins.tabs(graph) }
    // 学习目的决定 Tab 顺序（sop/16 §7.3）：没有该目的的配置时退回 AppConfig.tabs。
    val tabOrder = remember(config, studyGoal) { tabOrderFor(config, studyGoal?.purposes.orEmpty()) }
    val tabs = remember(registered, tabOrder, session) { planTabs(registered, tabOrder, session) }
    val screens = remember(graph) { Plugins.screens(graph) }
    val welcomeEntry = remember(screens) { screens.firstOrNull { it.route.isInstance(Route.WelcomeRoute) } }
    // 当前 Tab 被配置移除（例如退出登录后班级 Tab 消失）时切到新列表的第一个，避免停在不可见页。
    LaunchedEffect(tabs) {
        fallbackTab(tabs, graph.nav.currentTab)?.let(graph.nav::switchTab)
    }
    // 动效按设备档位和省流量设置分级（低端机关闭动效）；测试可以强制指定
    val motion = motionOverride ?: motionLevelFor(MotionDeviceTier.valueOf(graph.platform.device.tier.name), settings.dataSaver)
    // 欢迎页是首次启动的引导门：看过引导后不再显示；退出登录会清掉标记并回到这里。
    val showWelcome = showWelcomeGate(graph.welcomeEnabled, welcomeEntry != null, onboardingDone)
    val navSnapshot by graph.nav.state.collectAsState()
    val onboardingGate = remember(graph) { OnboardingGate(initialUserId = session?.userId) }
    // AI 插槽宿主（sop/19 第 08 节）：页面只放 AiSlot，开关 / 取数 / 卡片都收起在这里。
    val aiSlotHost = remember(graph) {
        ShellAiSlotHost(graph.ai, graph.repos.config, graph.repos.settings, graph.platform.analytics)
    }
    // 视频续播位置（MD-2 ④）：同一份按 owner 隔离的本机 kv；换账号后换一份实例（P1-13 异步落库按 owner 丢弃）。
    val videoPositions = remember(graph, session?.userId) { graph.videoPositions() }
    // 视频全屏层挂在应用根部（MD-2 ③），与播放器同一窗口，系统栏 / 返回键才受控。
    val videoFullscreenHost = remember { ShellVideoFullscreenHost() }

    // P1-14：登录成功后回到学习 Tab 只在会话从「无 / 游客」变成「已登录」时发生一次。
    // 首次组合（进程恢复出来的已登录会话、Activity 重建）不跳，避免把恢复出来的二级页 / 其他 Tab 清掉。
    val signedIn = isSignedIn(session)
    val previousSignedIn = remember { mutableStateOf(signedIn) }
    LaunchedEffect(session?.userId, signedIn) {
        val wasSignedIn = previousSignedIn.value
        previousSignedIn.value = signedIn
        if (shouldJumpToLearnTab(wasSignedIn, signedIn)) graph.nav.switchTab(NavState.LEARN_TAB)
    }
    // 推送（需求池 17）：进入首页且有会话时请求一次通知权限（Android 13+）；
    // FcmPushService 记住已经问过，用户拒绝后不再弹框。
    LaunchedEffect(session?.userId) {
        if (session != null) graph.platform.push.requestPermission()
    }
    // 首次流程：这个账号在本机还没有目标时自动进目标页；目标页的「继续」自己接定级测试说明页。
    // 未登录（游客）时 OnboardingGate 返回 null，不打扰学习。
    LaunchedEffect(showWelcome, session?.userId, studyReady, hasGoal, navSnapshot.top) {
        if (showWelcome || !studyReady) return@LaunchedEffect
        when (onboardingGate.next(session?.userId, hasGoal, navSnapshot.top)) {
            OnboardingStep.Goal -> graph.nav.go(Route.GoalRoute(onboarding = true))
            null -> Unit
        }
    }
    // 老用户补问学习目的：目标里还没有目的时首次打开直接进学习目的页；选过或跳过之后记一笔，不再问。
    LaunchedEffect(session?.userId, studyReady, studyGoal, navSnapshot.top) {
        if (!studyReady) return@LaunchedEffect
        val top = navSnapshot.top
        if (!needsPurposePrompt(studyGoal, session?.userId, top, asked = purposeAsked.asked())) {
            return@LaunchedEffect
        }
        purposeAsked.markAsked()
        graph.nav.go(Route.GoalRoute())
    }
    // 欢迎页的「开始」：onboarding/done 已由 WelcomeEntry 写入；随后按正常导航打开登录页（可关闭）。
    val welcomeNav = remember(graph) {
        object : Navigator {
            override fun go(route: Route) = graph.nav.go(route)
            override fun back() = Unit
            override fun switchTab(tab: String) = graph.nav.switchTab(tab)
            override fun replaceAll(tab: String, routes: List<Route>) = graph.nav.replaceAll(tab, routes)
            override fun popTo(inclusive: Boolean, predicate: (Route) -> Boolean) =
                graph.nav.popTo(inclusive, predicate)
        }
    }
    CompositionLocalProvider(
        LocalOnboardingStore provides onboarding,
        LocalVideoPositions provides videoPositions,
        LocalVideoFullscreenHost provides videoFullscreenHost,
        LocalBackInterceptors provides graph.nav,
        // repos「我的」页的设置面板通过环境取同一份 repos.config（Plugins 注册行不能改）。
        LocalConfigRepository provides graph.repos.config,
        LocalAiSlotHost provides aiSlotHost,
        // PF-1 ⑤：学习页的耗时日志出口；Android 调试包实现 tag = EchinesePerf，release 是 Noop。
        LocalPerfLog provides graph.perfLog,
        // P1-11 ②：自动播放发音的设置；课时页把它转成「当前步骤可以自动播一次」的作用域。
        LocalAutoplayAudioSetting provides settings.autoplayAudio,
    ) {
        ETheme(
            tokens = Skins.resolve(settings.skinId, config.skinThemes, settings.darkMode, systemDark),
            strings = strings,
            motion = motion,
            fontFamily = fontFamily,
            serifFontFamily = serifFontFamily,
            explainLang = settings.explainLang,
        ) {
            Box(Modifier.fillMaxSize()) {
                if (showWelcome) {
                    welcomeEntry!!.Content(Route.WelcomeRoute, welcomeNav)
                } else {
                    NavHost(tabs, screens, graph.nav, session)
                }
                // 前台推送 Toast：同一条消息重复到达时用 id 重新计时（Toast 内部按 message 重启延时）。
                pushToast?.let { toast ->
                    key(toast.id) {
                        Toast(
                            message = toast.title,
                            visible = true,
                            onDismiss = graph::dismissPushToast,
                            // 下发的 route 能解析成导航目标才可点；解析不了不传 onClick。
                            onClick = pushToastOnClick(graph, toast),
                        )
                    }
                }
                // 启动续期失败提示（sop/22）：会话被后端判定失效后只提示一次。
                if (sessionExpired) {
                    Toast(
                        message = strings["account.session.expired"],
                        visible = true,
                        onDismiss = graph::dismissSessionExpired,
                    )
                }
                // 视频全屏层画在所有导航 / Tab / 提示之上（MD-2 ③）。
                videoFullscreenHost.Overlay(Modifier.fillMaxSize())
            }
        }
    }
}

/**
 * 欢迎页门的纯判断：Demo / Real 模式、注册了欢迎页、且还没离开过引导时显示欢迎页。
 * 退出登录清掉 onboarding/done 后这里自然变回 true（App 根界面据此切回欢迎页）。
 * 拆成普通函数是为了能在 shell 单测里直接验证。
 */
internal fun showWelcomeGate(
    welcomeEnabled: Boolean,
    hasWelcomeScreen: Boolean,
    onboardingDone: Boolean,
): Boolean = welcomeEnabled && hasWelcomeScreen && !onboardingDone

/** P1-14：已登录 = 有会话且不是游客。游客的本地会话不算已登录。 */
internal fun isSignedIn(session: Session?): Boolean = session != null && !session.guest

/**
 * P1-14：只有会话从「无 / 游客」变成「已登录」的那一次才切到学习 Tab。
 * 首次组合（[wasSignedIn] 由初始会话状态决定）与已登录账号之间切换都不跳。
 */
internal fun shouldJumpToLearnTab(wasSignedIn: Boolean, nowSignedIn: Boolean): Boolean =
    !wasSignedIn && nowSignedIn

/**
 * 前台推送 Toast 的点击动作（Z-13）：route 能解析成导航目标时返回跳转动作（Toast 据此可点），
 * route 为空或解析失败时返回 null（Toast 不传 onClick，提示条不可点，也不拦截下面页面的点击）。
 * 拆成普通函数是为了能在 commonTest 里验证「可点并导航 / 不可点」，界面只负责把它交给 Toast。
 */
internal fun pushToastOnClick(graph: AppGraph, toast: PushToast): (() -> Unit)? =
    toast.route?.let { r -> graph.links.route(r)?.let { target -> { graph.nav.go(target) } } }

/**
 * 按主学习目的选择 Tab 顺序：`tabsByPurpose[主目的]`，没有该目的时用服务端下发的默认 [AppConfig.tabs]。
 * 纯函数，App 与 shell 单测共用；不认识的 purpose 由 [Purpose.primary] 归到 exam。
 */
internal fun tabOrderFor(config: AppConfig, purposes: List<String>): List<String> =
    config.tabsByPurpose[Purpose.primary(purposes)] ?: config.tabs

/**
 * 老用户补问学习目的的判断（纯函数）：登录后、目标里没有目的、本机还没问过、且停在 Tab 根页时才问。
 * 已经选了目的、正在新建目标的引导里（栈顶是二级页）、或还没登录都不打扰。
 */
internal fun needsPurposePrompt(
    goal: Goal?,
    sessionUserId: String?,
    top: Route?,
    asked: Boolean,
): Boolean {
    if (sessionUserId == null || asked) return false
    if (goal == null || goal.purposes.isNotEmpty()) return false
    return top == null
}
