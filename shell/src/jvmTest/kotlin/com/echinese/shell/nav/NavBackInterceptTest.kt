package com.echinese.shell.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.LocalBackInterceptors
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.App
import com.echinese.shell.AppGraph
import com.echinese.shell.GraphScope
import com.echinese.shell.Plugins
import com.echinese.shell.ShellVideoFullscreenHost
import kotlin.reflect.KClass
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * XLG-FX-6：系统返回键只交给「当前显示的页面」登记的拦截器（[NavState.backOrExit]）。
 *
 * - 课时页「保存并退出」后旧页还在播退出过渡、仍留在组合里；它的拦截器不能再吞掉返回键。
 * - 页面里的返回拦截（考试页）在页面是栈顶时照旧生效。
 * - 应用根部登记的拦截（视频全屏层）照旧优先，返回先退出全屏、不出栈。
 */
@OptIn(ExperimentalTestApi::class)
class NavBackInterceptTest {
    private val graphs = GraphScope()

    @AfterTest
    fun closeGraphs() = graphs.closeAll()

    /**
     * 复现步骤：学习页 → 课时详情页 → 课时页 → ✕ → 保存并退出 → 回到详情页 → 系统返回应回到学习页。
     *
     * 关键在「立刻」：不等待退出过渡播完（旧页还留在组合里），系统返回也不能被它吞掉。
     */
    @Test
    fun `保存并退出课时后系统返回回到上一级`() {
        val graph = graphs.track(AppGraph(fakePlatform()))
        runBlocking {
            graph.onboarding.complete()
            graph.repos.account.signIn(Session("u-back", displayName = "Back"))
            graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10))
        }
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val strings = Strings(Langs.ID, Plugins.strings)
            setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Full) } }
            waitForIdle()
            waitForText(strings["learn.study.today.continue"].uppercase())

            graph.nav.go(Route.CourseLessonRoute(DEMO_COURSE, DEMO_LESSON))
            waitForIdle()
            graph.nav.go(Route.LessonRoute(DEMO_COURSE, PlayIds.NODE, PlayIds.lesson(DEMO_LESSON)))
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
                onAllNodesWithContentDescription(strings["lesson.close"]).fetchSemanticsNodes().isNotEmpty()
            }

            onAllNodesWithContentDescription(strings["lesson.close"])[0].performClick()
            waitForIdle()
            onAllNodesWithText(strings["lesson.exit_save"])[0].performClick()
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) { graph.nav.top is Route.CourseLessonRoute }
            assertEquals(Route.CourseLessonRoute(DEMO_COURSE, DEMO_LESSON), graph.nav.top, "保存并退出后回到课时详情页")

            // 不 waitForIdle：旧页还在退出过渡里（仍留在组合、拦截器还没注销），系统返回照常出栈。
            assertTrue(graph.nav.backOrExit(), "系统返回应被处理")
            assertNull(graph.nav.top, "详情页返回回到学习页")
            assertEquals(NavState.LEARN_TAB, graph.nav.currentTab)

            // 过渡被打断（课时退出 → 详情 → 学习页）后界面照样收敛，学习页内容可见。
            waitForIdle()
            waitForText(strings["learn.study.today.continue"].uppercase())
        }
    }

    /** 退出过渡播完后，旧页的拦截器确实已注销（DisposableEffect.onDispose），不会残留。 */
    @Test
    fun `保存并退出课时后旧页的拦截器随组合释放`() {
        val graph = graphs.track(AppGraph(fakePlatform()))
        runBlocking {
            graph.onboarding.complete()
            graph.repos.account.signIn(Session("u-back", displayName = "Back"))
            graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10))
        }
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val strings = Strings(Langs.ID, Plugins.strings)
            setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Full) } }
            waitForIdle()
            waitForText(strings["learn.study.today.continue"].uppercase())

            graph.nav.go(Route.CourseLessonRoute(DEMO_COURSE, DEMO_LESSON))
            waitForIdle()
            graph.nav.go(Route.LessonRoute(DEMO_COURSE, PlayIds.NODE, PlayIds.lesson(DEMO_LESSON)))
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
                onAllNodesWithContentDescription(strings["lesson.close"]).fetchSemanticsNodes().isNotEmpty()
            }
            onAllNodesWithContentDescription(strings["lesson.close"])[0].performClick()
            waitForIdle()
            onAllNodesWithText(strings["lesson.exit_save"])[0].performClick()
            waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) { graph.nav.top is Route.CourseLessonRoute }
            waitForIdle()

            // 过渡播完：唯一登记的拦截器（课时页）已注销，系统返回直接出栈。
            assertTrue(graph.nav.backOrExit())
            assertNull(graph.nav.top)
        }
    }

    /** 考试页：页面里的 InterceptBack 在页面是栈顶时照旧先拦截（弹退出确认），确认后页面主动返回。 */
    @Test
    fun `页面里的返回拦截在页面是栈顶时仍然生效`() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState()
        var asked = 0
        val screens = listOf(InterceptPage(Route.PaperRoute::class) { asked++ })
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, Plugins.strings), motion = MotionLevel.Full) {
                    NavHost(emptyList(), screens, state)
                }
            }
        }
        state.go(Route.PaperRoute("p1"))
        waitForIdle()

        assertTrue(state.backOrExit())
        assertEquals(1, asked, "考试页在栈顶：系统返回先交给页面（弹退出确认）")
        assertEquals(Route.PaperRoute("p1"), state.top, "被拦截时不出栈")

        // 页面主动返回（确认退出后）：直接出栈，不经过拦截。
        state.back()
        waitForIdle()
        assertNull(state.top)

        // 再进一次同一类页面，返回拦截照旧生效。
        state.go(Route.PaperRoute("p2"))
        waitForIdle()
        assertTrue(state.backOrExit())
        assertEquals(2, asked)
        assertEquals(Route.PaperRoute("p2"), state.top)
    }

    /** 视频全屏层：应用根部登记的拦截器照旧优先，返回先退出全屏、不出栈；退出后返回恢复出栈。 */
    @Test
    fun `应用根部的返回拦截（视频全屏层）仍然优先`() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = NavState()
        val fullscreenHost = ShellVideoFullscreenHost()
        var fullscreen by mutableStateOf(false)
        var exits = 0
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, Plugins.strings), motion = MotionLevel.Full) {
                    // App 根部就是提供 LocalBackInterceptors（不带页面绑定）的（见 App 的 CompositionLocalProvider）。
                    CompositionLocalProvider(LocalBackInterceptors provides state) {
                        Box(Modifier.fillMaxSize()) {
                            NavHost(emptyList(), emptyList(), state)
                            // 视频页把全屏内容交给根部宿主（与 VideoPlayer + App 的 Overlay 同一套）。
                            if (fullscreen) fullscreenHost.Show { InterceptBack { exits++ } }
                            fullscreenHost.Overlay(Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        state.go(Route.ScanRoute)
        waitForIdle()

        fullscreen = true
        waitForIdle()
        assertTrue(state.backOrExit())
        assertEquals(1, exits, "全屏层在应用根部登记：返回先退出全屏")
        assertEquals(Route.ScanRoute, state.top, "退出全屏不出栈")

        fullscreen = false
        fullscreenHost.hide()
        waitForIdle()
        assertTrue(state.backOrExit())
        assertNull(state.top, "全屏退出后返回照常出栈")
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        const val DEMO_COURSE = "hsk3"
        const val DEMO_LESSON = "L-3-01"
        const val DEMO_LEVEL = 3
        const val WAIT_TIMEOUT_MILLIS = 30_000L
    }
}

/** 测试用页面：像考试页一样在页面里登记返回拦截。 */
private class InterceptPage(
    override val route: KClass<out Route>,
    private val onBack: () -> Unit,
) : ScreenEntry {
    @Composable
    override fun Content(route: Route, nav: Navigator) {
        InterceptBack { onBack() }
        EText("page")
    }
}
