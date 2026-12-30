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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontFamily
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.video.LocalVideoFullscreenHost
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.LocalCourseSearchTrigger
import com.echinese.core.designsystem.motion.MotionDeviceTier
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.motionLevelFor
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
import com.echinese.feature.profile.security.ConsentGate
import com.echinese.shell.ai.ShellAiSlotHost
import com.echinese.shell.nav.LearnerChromeState
import com.echinese.shell.nav.NavHost
import com.echinese.shell.nav.NavState
import com.echinese.shell.tabs.fallbackTab
import com.echinese.shell.tabs.planTabs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * 应用根界面：双家族十主题 + 文案 + 插件自声明导航宿主 + 法务同意门控 + 云端 AI 单题解析宿主。
 */
@Composable
fun App(
    graph: AppGraph,
    motionOverride: MotionLevel? = null,
    fontFamily: FontFamily? = null,
    serifFontFamily: FontFamily? = null,
) {
    val settings by graph.repos.settings.settings.collectAsState()
    val session by graph.repos.account.session.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(graph, windowInfo) {
        snapshotFlow { windowInfo.isWindowFocused }
            .distinctUntilChanged()
            .collect { focused -> if (focused) graph.onAppForeground() else graph.onAppBackground() }
    }
    val pushToast by graph.pushToast.collectAsState()
    val sessionExpired by graph.sessionExpired.collectAsState()
    val config by graph.repos.config.config.collectAsState()
    val overrides by graph.uiStrings.strings(settings.uiLang).collectAsState(emptyMap())
    val strings = remember(settings.uiLang, overrides) {
        Strings(settings.uiLang, Plugins.strings, overrides)
    }
    val studyGoal by graph.repos.study.goal().collectAsState()
    val studyReady by graph.studyReady.collectAsState()
    val hasGoal = studyGoal != null
    LaunchedEffect(settings.reminderMinuteOfDay) {
        graph.platform.reminders.schedule(settings.reminderMinuteOfDay)
    }
    val onboarding = graph.onboarding
    val onboardingDone by onboarding.done.collectAsState()
    val purposeAsked = remember(graph) { createPurposeAskedStore(graph.db) }
    val registered = remember(graph) { Plugins.tabs(graph) }
    val tabOrder = remember(config, studyGoal) { tabOrderFor(config, studyGoal?.purposes.orEmpty()) }
    val tabs = remember(registered, tabOrder, session) { planTabs(registered, tabOrder, session) }
    val screens = remember(graph) { Plugins.screens(graph) }
    val welcomeEntry = remember(screens) { screens.firstOrNull { it.route.isInstance(Route.WelcomeRoute) } }
    LaunchedEffect(tabs) {
        fallbackTab(tabs, graph.nav.currentTab)?.let(graph.nav::switchTab)
    }
    val motion = motionOverride ?: motionLevelFor(MotionDeviceTier.valueOf(graph.platform.device.tier.name), settings.dataSaver)
    val showWelcome = showWelcomeGate(graph.welcomeEnabled, welcomeEntry != null, onboardingDone)
    val navSnapshot by graph.nav.state.collectAsState()
    val onboardingGate = remember(graph) { OnboardingGate(initialUserId = session?.userId) }
    val aiSlotHost = remember(graph) {
        ShellAiSlotHost(
            graph.ai,
            graph.repos.config,
            graph.repos.settings,
            graph.platform.analytics,
            graph.aiAvailabilityCache,
            graph.repos.cloudLearningAi,
            { graph.repos.account.session.value },
        )
    }
    val videoPositions = remember(graph, session?.userId) { graph.videoPositions() }
    val videoFullscreenHost = remember { ShellVideoFullscreenHost() }

    val signedIn = isSignedIn(session)
    val previousSignedIn = remember { mutableStateOf(signedIn) }
    LaunchedEffect(session?.userId, signedIn) {
        val wasSignedIn = previousSignedIn.value
        previousSignedIn.value = signedIn
        if (shouldJumpToLearnTab(wasSignedIn, signedIn) && graph.nav.currentTab != NavState.LEARN_TAB) {
            graph.nav.switchTab(NavState.LEARN_TAB)
        }
    }
    LaunchedEffect(session?.userId) {
        if (session != null) graph.platform.push.requestPermission()
    }
    val cloudOnboardingUserId by graph.cloudNeedsOnboardingUserId.collectAsState()
    LaunchedEffect(showWelcome, cloudOnboardingUserId, navSnapshot.top) {
        val pendingUserId = cloudOnboardingUserId ?: return@LaunchedEffect
        if (showWelcome) return@LaunchedEffect
        graph.consumeCloudOnboardingPrompt(pendingUserId)
        if (navSnapshot.top !is Route.OnboardingRoute) {
            graph.nav.go(Route.OnboardingRoute)
        }
    }
    LaunchedEffect(showWelcome, session?.userId, studyReady, hasGoal, navSnapshot.top, graph.cloudModeEnabled) {
        if (graph.cloudModeEnabled || showWelcome || !studyReady) return@LaunchedEffect
        when (onboardingGate.next(session?.userId, hasGoal, navSnapshot.top)) {
            OnboardingStep.Goal -> graph.nav.go(Route.GoalRoute(onboarding = true))
            null -> Unit
        }
    }
    LaunchedEffect(session?.userId, studyReady, studyGoal, navSnapshot.top, graph.cloudModeEnabled) {
        if (graph.cloudModeEnabled || !studyReady) return@LaunchedEffect
        val top = navSnapshot.top
        if (!needsPurposePrompt(studyGoal, session?.userId, top, asked = purposeAsked.asked())) {
            return@LaunchedEffect
        }
        purposeAsked.markAsked()
        graph.nav.go(Route.GoalRoute())
    }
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
    val online by graph.platform.device.online.collectAsState()
    val knowledgeStates by graph.repos.study.knowledgeStates().collectAsState(emptyMap())
    val nowMs = graph.platform.clock.nowMs()
    val cloudDueCount by graph.cloudReviewDueCount.collectAsState()
    val localReviewDueCount = remember(knowledgeStates, signedIn) {
        if (!signedIn && knowledgeStates.isEmpty()) {
            0
        } else {
            knowledgeStates.values.count { state ->
                val dueAt = state.due
                !state.familiar && (dueAt == null || dueAt <= nowMs)
            }
        }
    }
    val reviewDueCount = if (signedIn && cloudDueCount != null) cloudDueCount!! else localReviewDueCount
    var courseSearchTrigger by remember { mutableIntStateOf(0) }
    val uiScope = rememberCoroutineScope()
    var cmsNotifIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(graph, settings.uiLang, online) {
        if (!online) return@LaunchedEffect
        val list = runCatching {
            graph.repos.cms?.notifications(locale = settings.uiLang, limit = 12)
        }.getOrNull().orEmpty()
        if (list.isNotEmpty()) {
            cmsNotifIds = list.map { it.id }.toSet()
        }
    }
    val totalNotifItems = if (cmsNotifIds.isNotEmpty()) {
        val unreadCms = cmsNotifIds.count { it !in settings.readNotificationIds }
        unreadCms
    } else {
        val base = if (reviewDueCount > 0) 3 else 2
        (base - settings.readNotificationIds.size).coerceAtLeast(0)
    }
    val unreadNotifications = if (settings.notificationsReadAt != null && cmsNotifIds.isEmpty()) {
        0
    } else if (cmsNotifIds.isNotEmpty()) {
        totalNotifItems
    } else {
        totalNotifItems
    }
    val shellChrome = remember(graph, online, settings.uiLang, reviewDueCount, unreadNotifications) {
        LearnerChromeState(
            online = online,
            uiLang = settings.uiLang,
            reviewDueCount = reviewDueCount,
            unreadNotifications = unreadNotifications,
            onSelectLocale = { nextLang ->
                uiScope.launch {
                    graph.repos.settings.update { cur ->
                        cur.copy(
                            uiLang = nextLang,
                            explainLang = nextLang,
                            explainFollowUi = true,
                        )
                    }
                }
            },
            onSearch = {
                graph.nav.go(Route.GlobalSearchRoute())
                courseSearchTrigger++
            },
            onNotifications = {
                graph.nav.go(Route.NotificationsRoute)
            },
            onOpenAuth = { graph.nav.go(Route.LoginRoute("register_first")) },
            onOpenMe = { graph.nav.switchTab("me") },
            onBrandHome = { graph.nav.switchTab(NavState.LEARN_TAB) },
            onReadingBack = {
                if (!graph.nav.backOrExit()) {
                    graph.nav.switchTab(NavState.LEARN_TAB)
                }
            },
        )
    }
    CompositionLocalProvider(
        LocalOnboardingStore provides onboarding,
        LocalVideoPositions provides videoPositions,
        LocalVideoFullscreenHost provides videoFullscreenHost,
        LocalBackInterceptors provides graph.nav,
        LocalConfigRepository provides graph.repos.config,
        LocalAiSlotHost provides aiSlotHost,
        LocalPerfLog provides graph.perfLog,
        LocalAutoplayAudioSetting provides settings.autoplayAudio,
        LocalCourseSearchTrigger provides courseSearchTrigger,
    ) {
        ETheme(
            tokens = Skins.resolve(settings.skinId, config.skinThemes, settings.darkMode, systemDark),
            strings = strings,
            motion = motion,
            fontFamily = fontFamily,
            serifFontFamily = serifFontFamily,
            explainLang = settings.effectiveExplainLang,
        ) {
            Box(Modifier.fillMaxSize()) {
                if (showWelcome) {
                    welcomeEntry!!.Content(Route.WelcomeRoute, welcomeNav)
                } else {
                    NavHost(tabs, screens, graph.nav, session, chrome = shellChrome)
                }
                ConsentGate(
                    session = session,
                    authApi = graph.authApi,
                    uiLang = settings.uiLang,
                    enabled = !showWelcome,
                    cmsApi = graph.repos.cms,
                )
                pushToast?.let { toast ->
                    key(toast.id) {
                        Toast(
                            message = toast.title,
                            visible = true,
                            onDismiss = graph::dismissPushToast,
                            onClick = pushToastOnClick(graph, toast),
                        )
                    }
                }
                if (sessionExpired) {
                    Toast(
                        message = strings["account.session.expired"],
                        visible = true,
                        onDismiss = graph::dismissSessionExpired,
                    )
                }
                videoFullscreenHost.Overlay(Modifier.fillMaxSize())
            }
        }
    }
}

internal fun showWelcomeGate(
    welcomeEnabled: Boolean,
    hasWelcomeScreen: Boolean,
    onboardingDone: Boolean,
): Boolean = welcomeEnabled && hasWelcomeScreen && !onboardingDone

internal fun isSignedIn(session: Session?): Boolean = session != null && !session.guest

internal fun shouldJumpToLearnTab(wasSignedIn: Boolean, nowSignedIn: Boolean): Boolean =
    !wasSignedIn && nowSignedIn

internal fun pushToastOnClick(graph: AppGraph, toast: PushToast): (() -> Unit)? =
    toast.route?.let { r -> graph.links.route(r)?.let { target -> { graph.nav.go(target) } } }

internal fun tabOrderFor(config: AppConfig, purposes: List<String>): List<String> =
    config.tabsByPurpose[Purpose.primary(purposes)] ?: config.tabs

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
