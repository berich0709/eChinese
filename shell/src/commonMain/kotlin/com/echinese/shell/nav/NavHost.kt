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
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.delay

/**
 * 导航宿主：按 [NavState] 的当前快照渲染一个 Tab 根页或栈顶二级页，并在页面之间播放过渡。
 *
 * - 栈顶 Route 用 [ScreenEntry.route] 的类型匹配；没有注册的页面显示「暂不支持」占位页，而不是崩溃。
 * - 栈为空时渲染当前 Tab 的 [TabEntry.Root]；当前 Tab 没有注册时同样走占位页。
 * - [ScreenEntry.fullScreen] 为 true 的页面盖住底部 Tab 栏；未知 Route 按全屏页处理。
 * - 页面用 [AnimatedContent] 只保留「旧页 + 新页」两层，过渡结束立即释放旧页；
 *   方向由 [pageDirection] 推导：推入 / 返回 / 全屏上滑 / Tab 淡入淡出。
 * - [ScreenEntry.sheet] 为 true 的页面由 [NavSheetOverlay] 在上一页之上淡入并上滑，关闭时反向。
 * - 过渡窗口内忽略页面发起的导航，避免连点连续压栈。
 *
 * [session] 只用于 [TabEntry.visible] 的过滤（例如班级 Tab 只对机构学员显示）；
 * 不传时按游客/未登录处理，所有默认实现的 Tab 都会显示。
 */
@Composable
fun NavHost(
    tabs: List<TabEntry>,
    screens: List<ScreenEntry>,
    state: NavState,
    session: Session? = null,
) {
    val snapshot by state.state.collectAsState()
    val level = LocalMotion.current
    val spec = remember(level) { MotionSpec.of(level) }
    val frame = remember(snapshot, screens) { navFrameOf(snapshot, screens) }
    val page = frame.page
    val showTabBar = page.route == null || !page.fullScreen
    val nav = remember(state) { NavGate(state) }
    val t = LocalTokens.current

    // 页面 / 面板开始过渡后锁住导航；[MotionLevel.Off] 的时长为 0，不锁、直接到终态。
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

    CompositionLocalProvider(LocalBackInterceptors provides state) {
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = page,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = { pageTransform(spec.page) },
                        contentKey = { it.key },
                        label = "nav.page",
                    ) { target ->
                        // 这一页里的返回拦截器登记绑定到这一页：退出过渡期间它还在组合里，
                        // 但已经不是当前页面，系统返回不能再交给它（见 NavState.backOrExit）。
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
                        currentTab = snapshot.currentTab,
                        onSelect = nav::switchTab,
                        session = session,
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

/**
 * 一页的返回拦截登记：把这一页里 [com.echinese.core.designsystem.slot.InterceptBack] 的登记
 * 绑定到 [page]。页面在退出过渡期间仍留在组合里，但已经出栈 —— 这种登记会被
 * [NavState.backOrExit] 忽略，返回键交给新的栈顶页面。
 */
internal class PageBackInterceptors(
    private val state: NavState,
    private val page: BackPage,
) : BackInterceptors {
    override fun register(onBack: () -> Unit): () -> Unit = state.register(page, onBack)
}

/** 一帧页面的内容：二级页 → 对应 [ScreenEntry]；根页 → 当前 Tab 的 [TabEntry.Root]。 */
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

/**
 * 页面过渡：推入时新页从右侧 [PageMotion.slideFraction] 滑入、旧页向左移约 1/3 滑出并淡出；
 * 返回反向；全屏页从底部 [PageMotion.fullScreenFraction] 上滑；Tab 切换只淡入淡出。
 * 数值全部来自 [MotionSpec]；MotionLevel.Off 时直接换页。
 */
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

/**
 * 页面内容拿到的 [Navigator]：过渡窗口内忽略新的导航。
 *
 * 典型场景是从课时完成页先 `back()` 再 `go()` 下一课：两次调用在同一个事件回调里、
 * 动画还没开始，都会被放行；用户连点两次按钮时，第二次落在过渡窗口里，被忽略。
 */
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

/** 未注册 Route / Tab 的兜底页。文案来自 [NavStrings]。 */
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
                // iOS 没有系统返回键，占位页必须自带出口
                if (onBack != null) GhostButton(str("nav.back"), onClick = onBack)
            }
        }
    }
}
