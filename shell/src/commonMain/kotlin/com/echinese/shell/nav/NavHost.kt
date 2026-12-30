package com.echinese.shell.nav

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.motion.PageMotion
import com.echinese.core.designsystem.slot.BackInterceptors
import com.echinese.core.designsystem.slot.LocalBackInterceptors
import com.echinese.core.designsystem.slot.LocalHasShellBackBar
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.delay

/**
 * 导航宿主：按 [NavState] 的当前快照渲染一个 Tab 根页或栈顶二级页，并在页面之间播放过渡。
 * 壳层形态（[ScreenEntry.shellMode]）、底栏归属（[ScreenEntry.ownerTab]）、皮肤强度（[ScreenEntry.skinTier]）
 * 与角标流（[TabEntry.badgeCount]）全部由插件自声明驱动，不在 shell 硬编码业务路由。
 */
@Composable
fun NavHost(
    tabs: List<TabEntry>,
    screens: List<ScreenEntry>,
    state: NavState,
    session: Session? = null,
    chrome: LearnerChromeState? = null,
) {
    val snapshot by state.state.collectAsState()
    val level = LocalMotion.current
    val spec = remember(level) { MotionSpec.of(level) }
    val frame = remember(snapshot, screens) { navFrameOf(snapshot, screens) }
    val page = frame.page
    val isTabRoot = page.route == null
    val entry = remember(page.route, screens) {
        page.route?.let { target -> screens.firstOrNull { it.route.isInstance(target) } }
    }
    val currentTabEntry = remember(page.tab, tabs) { tabs.firstOrNull { it.type == page.tab } }
    val shellMode = remember(isTabRoot, entry) { resolveShellMode(isTabRoot, entry) }
    val showTabBar = if (chrome != null) {
        isTabRoot && shellMode == ScreenShellMode.Browse
    } else {
        isTabRoot || !page.fullScreen
    }
    val topBarMode: ScreenShellMode? = when {
        chrome == null || shellMode == ScreenShellMode.Immersive -> null
        isTabRoot -> if (currentTabEntry?.showGlobalTopBar == false) null else shellMode
        entry?.hasCustomTopBar == true -> null
        shellMode == ScreenShellMode.Browse -> ScreenShellMode.Reading
        else -> shellMode
    }
    val hasShellBackBar = topBarMode == ScreenShellMode.Reading && !isTabRoot
    val activeTab = remember(snapshot.currentTab, isTabRoot, entry) {
        resolveActiveTab(snapshot.currentTab, isTabRoot, entry)
    }
    val skinTier = remember(isTabRoot, entry) { resolveSkinTier(isTabRoot, entry) }
    val nav = remember(state) { NavGate(state) }
    val rawTokens = LocalTokens.current
    val t = remember(rawTokens, skinTier) { rawTokens.forSkinTier(skinTier) }

    val tabBadges = buildMap {
        for (tab in tabs) {
            val flow = remember(tab) { tab.badgeCount() }
            if (flow != null) {
                val count by flow.collectAsState(initial = 0)
                if (count > 0) put(tab.type, count)
            }
        }
    }

    var previousFrame by remember { mutableStateOf<NavFrame?>(null) }
    LaunchedEffect(frame, spec) {
        val before = previousFrame
        previousFrame = frame
        if (before == null) return@LaunchedEffect
        val millis = navTransition(before, frame).durationMillis(spec)
        if (millis <= 0) return@LaunchedEffect
        nav.locked = true
        try {
            delay(millis.toLong())
        } finally {
            nav.locked = false
        }
    }

    CompositionLocalProvider(
        LocalBackInterceptors provides state,
        LocalHasShellBackBar provides hasShellBackBar,
        LocalTokens provides t,
    ) {
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxSize()) {
                if (chrome != null && topBarMode != null) {
                    LearnerTopBar(
                        mode = topBarMode,
                        session = session,
                        chrome = chrome,
                    )
                }
                if (chrome != null && shellMode != ScreenShellMode.Immersive && !chrome.online) {
                    LearnerOfflineStrip()
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = page,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = { pageTransform(spec.page) },
                        contentKey = { it.key },
                        label = "nav.page",
                    ) { target ->
                        val back = remember(state, target.tab, target.route) {
                            PageBackInterceptors(state, BackPage(target.tab, target.route))
                        }
                        CompositionLocalProvider(LocalBackInterceptors provides back) {
                            PageContent(target, tabs, screens, nav)
                        }
                    }
                }
                if (showTabBar) {
                    TabBar(
                        tabs = tabs,
                        currentTab = activeTab,
                        onSelect = nav::switchTab,
                        session = session,
                        badges = tabBadges,
                    )
                }
            }
            NavSheetOverlay(
                sheet = frame.sheet,
                screens = screens,
                nav = nav,
                state = state,
                motion = spec.overlay,
            )
        }
    }
}

internal class PageBackInterceptors(
    private val state: NavState,
    private val page: BackPage,
) : BackInterceptors {
    override fun register(onBack: () -> Unit): () -> Unit = state.register(page, onBack)
}

@Composable
private fun PageContent(
    page: NavPage,
    tabs: List<TabEntry>,
    screens: List<ScreenEntry>,
    nav: Navigator,
) {
    val route = page.route
    val entry = route?.let { target -> screens.firstOrNull { it.route.isInstance(target) } }
    val tab = tabs.firstOrNull { it.type == page.tab }
    when {
        route != null && entry != null -> entry.Content(route, nav)
        route != null -> UnsupportedScreen(onBack = nav::back)
        tab != null -> tab.Root(nav)
        else -> UnsupportedScreen(onBack = null)
    }
}

private fun AnimatedContentTransitionScope<NavPage>.pageTransform(motion: PageMotion): ContentTransform {
    val direction = pageDirection(initialState, targetState)
    val duration = motion.durationMillis
    val easing = LinearOutSlowInEasing
    val slide = motion.slideFraction
    val fullScreen = motion.fullScreenFraction
    return when (direction) {
        NavPageDirection.None -> EnterTransition.None togetherWith ExitTransition.None
        NavPageDirection.Tab ->
            if (motion.tabFadeMillis <= 0) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val fade = tween<Float>(motion.tabFadeMillis, easing = easing)
                fadeIn(fade) togetherWith fadeOut(fade)
            }

        NavPageDirection.Push -> {
            if (duration <= 0) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val enter = tween<IntOffset>(duration, easing = easing)
                val fade = tween<Float>(duration, easing = easing)
                (slideInHorizontally(enter) { (it * slide).toInt() } + fadeIn(fade)) togetherWith
                    (slideOutHorizontally(enter) { -(it * slide / 3f).toInt() } + fadeOut(fade))
            }
        }

        NavPageDirection.Return -> {
            if (duration <= 0) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val enter = tween<IntOffset>(duration, easing = easing)
                val fade = tween<Float>(duration, easing = easing)
                (slideInHorizontally(enter) { -(it * slide / 3f).toInt() } + fadeIn(fade)) togetherWith
                    (slideOutHorizontally(enter) { (it * slide).toInt() } + fadeOut(fade))
            }
        }

        NavPageDirection.FullScreenIn -> {
            if (duration <= 0) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val enter = tween<IntOffset>(duration, easing = easing)
                val fade = tween<Float>(duration, easing = easing)
                (slideInVertically(enter) { (it * fullScreen).toInt() } + fadeIn(fade)) togetherWith fadeOut(fade)
            }
        }

        NavPageDirection.FullScreenOut -> {
            if (duration <= 0) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val exit = tween<IntOffset>(duration, easing = easing)
                val fade = tween<Float>(duration, easing = easing)
                fadeIn(fade) togetherWith (slideOutVertically(exit) { (it * fullScreen).toInt() } + fadeOut(fade))
            }
        }
    }
}

private class NavGate(private val delegate: Navigator) : Navigator {
    var locked: Boolean = false

    override fun go(route: Route) {
        if (!locked) delegate.go(route)
    }

    override fun back() {
        if (!locked) delegate.back()
    }

    override fun switchTab(tab: String) {
        if (!locked) delegate.switchTab(tab)
    }

    override fun replaceAll(tab: String, routes: List<Route>) {
        if (!locked) delegate.replaceAll(tab, routes)
    }

    override fun popTo(inclusive: Boolean, predicate: (Route) -> Boolean) {
        if (!locked) delegate.popTo(inclusive, predicate)
    }
}

@Composable
private fun UnsupportedScreen(onBack: (() -> Unit)?) {
    val t = LocalTokens.current
    Box(
        Modifier.fillMaxSize().background(t.colors.bg).padding(t.spacing.page),
        contentAlignment = Alignment.Center,
    ) {
        ECard(
            modifier = Modifier.fillMaxWidth(),
            raised = true,
            padding = PaddingValues(t.spacing.xxl),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EText(
                    text = str("nav.unsupported.title"),
                    style = TextStyles.H1,
                    color = t.colors.ink,
                )
                EText(
                    text = str("nav.unsupported.body"),
                    style = TextStyles.Body.copy(textAlign = TextAlign.Center),
                    color = t.colors.muted,
                )
                if (onBack != null) GhostButton(str("nav.back"), onClick = onBack)
            }
        }
    }
}
