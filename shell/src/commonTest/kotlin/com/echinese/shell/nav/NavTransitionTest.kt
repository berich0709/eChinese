package com.echinese.shell.nav

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavTransitionTest {
    private val course = Route.CourseRoute("course-1")
    private val lesson = Route.LessonRoute("course-1", "node-1", "lesson-1")
    private val picker = Route.CoursePickerRoute
    private val unlock = Route.UnlockRoute(listOf("offer-1"))

    private fun page(
        route: Route? = null,
        depth: Int = 0,
        fullScreen: Boolean = false,
        tab: String = "learn",
    ) = NavPage(tab = tab, route = route, depth = depth, fullScreen = fullScreen)

    private fun frame(page: NavPage, sheet: Route? = null) = NavFrame(page = page, sheet = sheet)

    @Test
    fun `推入普通二级页是推入方向`() {
        assertEquals(NavPageDirection.Push, pageDirection(page(), page(course, depth = 1)))
    }

    @Test
    fun `返回普通二级页是返回方向`() {
        assertEquals(NavPageDirection.Return, pageDirection(page(course, depth = 1), page()))
    }

    @Test
    fun `推入全屏页从底部上滑`() {
        assertEquals(NavPageDirection.FullScreenIn, pageDirection(page(), page(lesson, depth = 1, fullScreen = true)))
    }

    @Test
    fun `关闭全屏页从底部下滑`() {
        assertEquals(NavPageDirection.FullScreenOut, pageDirection(page(lesson, depth = 1, fullScreen = true), page()))
    }

    @Test
    fun `切换 Tab 只淡入淡出`() {
        assertEquals(NavPageDirection.Tab, pageDirection(page(), page(tab = "practice")))
    }

    @Test
    fun `切换 Tab 时目标栈更深也只是 Tab 淡入淡出`() {
        val target = page(tab = "practice", route = course, depth = 1)
        assertEquals(NavPageDirection.Tab, pageDirection(page(), target))
    }

    @Test
    fun `页面没有变化时不动画`() {
        assertEquals(NavPageDirection.None, pageDirection(page(course, depth = 1), page(course, depth = 1)))
    }

    @Test
    fun `栈深不变但换了路由按推入处理`() {
        assertEquals(NavPageDirection.Push, pageDirection(page(course, depth = 1), page(unlock, depth = 1)))
    }

    @Test
    fun `推入比当前页更浅的全屏页也按全屏处理`() {
        // back + go 在同一个回调里合成一帧：课时 → 登录页，深度变短，按全屏关闭处理
        val login = page(Route.LoginRoute(), depth = 1, fullScreen = true)
        assertEquals(NavPageDirection.FullScreenOut, pageDirection(page(lesson, depth = 2, fullScreen = true), login))
    }

    @Test
    fun `打开面板`() {
        assertEquals(NavSheetDirection.Open, sheetDirection(null, picker))
    }

    @Test
    fun `关闭面板`() {
        assertEquals(NavSheetDirection.Close, sheetDirection(picker, null))
    }

    @Test
    fun `面板之间直接切换按打开处理`() {
        assertEquals(NavSheetDirection.Open, sheetDirection(picker, unlock))
    }

    @Test
    fun `面板没有变化时不动画`() {
        assertEquals(NavSheetDirection.None, sheetDirection(picker, picker))
    }

    @Test
    fun `面板开合不影响下面页面的方向`() {
        val transition = navTransition(frame(page()), frame(page(), sheet = picker))
        assertEquals(NavPageDirection.None, transition.page)
        assertEquals(NavSheetDirection.Open, transition.sheet)
        assertTrue(transition.animated)

        val closed = navTransition(frame(page(course, depth = 1), sheet = picker), frame(page(course, depth = 1)))
        assertEquals(NavPageDirection.None, closed.page)
        assertEquals(NavSheetDirection.Close, closed.sheet)
    }

    @Test
    fun `没有页面和面板变化时不动画`() {
        assertFalse(navTransition(frame(page(course, depth = 1)), frame(page(course, depth = 1))).animated)
    }

    @Test
    fun `过渡时长只从 MotionSpec 读`() {
        assertEquals(280, NavTransition(page = NavPageDirection.Push).durationMillis(MotionSpec.Full))
        assertEquals(150, NavTransition(page = NavPageDirection.Tab).durationMillis(MotionSpec.Full))
        assertEquals(240, NavTransition(sheet = NavSheetDirection.Open).durationMillis(MotionSpec.Full))
        assertEquals(280, NavTransition(page = NavPageDirection.Push, sheet = NavSheetDirection.Open).durationMillis(MotionSpec.Full))
        assertEquals(160, NavTransition(page = NavPageDirection.Push).durationMillis(MotionSpec.Reduced))
        assertEquals(0, NavTransition(page = NavPageDirection.Push, sheet = NavSheetDirection.Open).durationMillis(MotionSpec.Off))
    }

    @Test
    fun `内容 key 用路由和栈深度`() {
        val first = page(course, depth = 1)
        assertNotEquals(first.key, first.copy(depth = 2).key, "同一路由再次进入（深度不同）要重新播放")
        assertNotEquals(first.key, first.copy(tab = "practice").key, "不同 Tab 的根页不能共用一个 key")
        assertEquals(first.key, first.copy(fullScreen = true).key, "fullScreen 只是显示标记，不参与 key")
    }

    @Test
    fun `sheet 页下面那一页要照常渲染且按真实栈深计算`() {
        val state = NavState()
        state.go(course)
        state.go(picker)
        val screens = listOf(
            NavTestScreen(Route.CourseRoute::class, fullScreen = false),
            NavTestScreen(Route.CoursePickerRoute::class, sheet = true),
        )

        val frame = navFrameOf(state.snapshot, screens)

        assertEquals(course, frame.page.route)
        assertEquals(1, frame.page.depth)
        assertFalse(frame.page.fullScreen)
        assertEquals(picker, frame.sheet)
    }

    @Test
    fun `根页上的 sheet 深度为 0`() {
        val state = NavState()
        state.go(picker)
        val screens = listOf(NavTestScreen(Route.CoursePickerRoute::class, sheet = true))

        val frame = navFrameOf(state.snapshot, screens)

        assertNull(frame.page.route)
        assertEquals(0, frame.page.depth)
        assertFalse(frame.page.fullScreen)
        assertEquals(picker, frame.sheet)
    }

    @Test
    fun `未注册的页面按全屏页处理`() {
        val state = NavState()
        state.go(Route.DownloadsRoute)

        val frame = navFrameOf(state.snapshot, emptyList())

        assertEquals(Route.DownloadsRoute, frame.page.route)
        assertTrue(frame.page.fullScreen)
        assertNull(frame.sheet)
    }

    @Test
    fun `replaceAll 只发一次状态更新只播一次过渡`() = runTest {
        val state = NavState()
        state.switchTab("profile")
        state.go(Route.PlanResultRoute)
        val screens = listOf(
            NavTestScreen(Route.PlanResultRoute::class, fullScreen = false),
            NavTestScreen(Route.CourseLessonRoute::class),
        )
        val before = navFrameOf(state.snapshot, screens)

        val frames = mutableListOf<NavFrame>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            state.state.collect { frames += navFrameOf(it, screens) }
        }
        frames.clear() // 丢掉订阅时立即收到的当前帧
        state.replaceAll(NavState.LEARN_TAB, listOf(Route.CourseLessonRoute("course-1", "lesson-1")))
        job.cancel()

        assertEquals(1, frames.size, "replaceAll 必须一次更新完，导航宿主只按前后两帧播一次过渡")
        val transition = navTransition(before, frames.single())
        assertEquals(NavPageDirection.Tab, transition.page, "从「我的」Tab 清栈回学习 Tab：只有一次 Tab 淡入淡出")
        assertEquals(NavSheetDirection.None, transition.sheet)
    }
}

private class NavTestScreen(
    override val route: KClass<out Route>,
    override val fullScreen: Boolean = true,
    override val sheet: Boolean = false,
) : ScreenEntry {
    @Composable
    override fun Content(route: Route, nav: Navigator) = Unit
}
