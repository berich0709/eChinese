package com.echinese.shell.nav

import com.echinese.core.model.route.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavStateTest {
    private val course = Route.CourseRoute("course-1")
    private val lesson = Route.LessonRoute("course-1", "node-1", "lesson-1")
    private val scan = Route.ScanRoute

    @Test
    fun `初始显示学习 Tab 的根页`() {
        val state = NavState()
        assertEquals(NavState.LEARN_TAB, state.currentTab)
        assertTrue(state.stack.isEmpty())
        assertNull(state.top)
    }

    @Test
    fun `go 把普通 Route 压入当前 Tab 的栈`() {
        val state = NavState()
        state.go(course)
        state.go(lesson)
        assertEquals(listOf(course, lesson), state.stack)
        assertEquals(lesson, state.top)
    }

    @Test
    fun `back 先按二级页逐级出栈`() {
        val state = NavState()
        state.go(course)
        state.go(lesson)

        assertTrue(state.backOrExit())
        assertEquals(listOf(course), state.stack)
        assertTrue(state.backOrExit())
        assertTrue(state.stack.isEmpty())

        // 学习 Tab 已在根页：返回 false，由平台壳退出 App。
        assertFalse(state.backOrExit())
    }

    @Test
    fun `非学习 Tab 的根页 back 回到学习 Tab`() {
        val state = NavState()
        state.switchTab("practice")
        assertEquals("practice", state.currentTab)

        assertTrue(state.backOrExit())
        assertEquals(NavState.LEARN_TAB, state.currentTab)
        assertTrue(state.stack.isEmpty())
        assertFalse(state.backOrExit())
    }

    @Test
    fun `非学习 Tab 有二级页时先出栈再回学习`() {
        val state = NavState()
        state.switchTab("practice")
        state.go(course)

        assertTrue(state.backOrExit())
        assertEquals("practice", state.currentTab)
        assertTrue(state.stack.isEmpty())

        assertTrue(state.backOrExit())
        assertEquals(NavState.LEARN_TAB, state.currentTab)
    }

    @Test
    fun `切换 Tab 保留各自的返回栈`() {
        val state = NavState()
        state.go(course)
        state.switchTab("practice")
        state.go(lesson)

        state.switchTab("learn")
        assertEquals(listOf(course), state.stack)

        state.switchTab("practice")
        assertEquals(listOf(lesson), state.stack)
    }

    @Test
    fun `再次点当前 Tab 清空到根页`() {
        val state = NavState()
        state.go(course)
        state.switchTab(NavState.LEARN_TAB)

        assertTrue(state.stack.isEmpty())
        assertNull(state.top)

        state.switchTab("practice")
        state.go(lesson)
        state.switchTab("practice")
        assertTrue(state.stack.isEmpty())
    }

    @Test
    fun `go TabRoute 等同 switchTab`() {
        val state = NavState()
        state.go(course)

        state.go(Route.TabRoute("practice"))
        assertEquals("practice", state.currentTab)
        assertTrue(state.stack.isEmpty())

        state.switchTab(NavState.LEARN_TAB)
        assertEquals(listOf(course), state.stack)
    }

    @Test
    fun `对外快照不会被后续导航修改`() {
        val state = NavState()
        val before = state.state.value

        state.go(scan)

        assertTrue(before.stack.isEmpty())
        assertNull(before.top)
        assertEquals(listOf(scan), state.stack)
    }

    @Test
    fun `未注册的 Route 可以正常压栈和出栈`() {
        val state = NavState()
        state.go(scan)

        assertEquals(scan, state.top)
        assertTrue(state.backOrExit())
        assertNull(state.top)
    }

    @Test
    fun `replaceAll 清空所有 Tab 的栈并压入 routes`() {
        val state = NavState()
        state.go(course)
        state.switchTab("profile")
        state.go(Route.PlanResultRoute)
        state.switchTab("practice")
        state.go(lesson)

        val start = Route.CourseLessonRoute("course-1", "lesson-1")
        state.replaceAll(NavState.LEARN_TAB, listOf(start, scan))

        assertEquals(NavState.LEARN_TAB, state.currentTab)
        assertEquals(listOf(start, scan), state.stack)
        assertTrue(state.stack("profile").isEmpty(), "其他 Tab 的栈一并清掉")
        assertTrue(state.stack("practice").isEmpty(), "其他 Tab 的栈一并清掉")
        // 其他 Tab 的条目整个消失，不是留一个空栈。
        assertEquals(mapOf(NavState.LEARN_TAB to listOf(start, scan)), state.stacks)
    }

    @Test
    fun `replaceAll 不带 routes 回到 Tab 根页`() {
        val state = NavState()
        state.go(course)
        state.switchTab("profile")
        state.go(Route.PlanResultRoute)

        state.replaceAll(NavState.LEARN_TAB)

        assertEquals(NavState.LEARN_TAB, state.currentTab)
        assertTrue(state.stack.isEmpty())
        assertTrue(state.stack("profile").isEmpty())
    }

    @Test
    fun `replaceAll 过滤 TabRoute`() {
        val state = NavState()
        val start = Route.CourseLessonRoute("course-1", "lesson-1")

        state.replaceAll(
            NavState.LEARN_TAB,
            listOf(Route.TabRoute("practice"), start, Route.TabRoute("exam")),
        )

        assertEquals(NavState.LEARN_TAB, state.currentTab, "栈里的 TabRoute 不能把当前 Tab 改掉")
        assertEquals(listOf(start), state.stack)
    }

    @Test
    fun `popTo 截断到匹配页 inclusive 连它一起弹掉`() {
        val state = NavState()
        state.go(course)
        state.go(lesson)
        state.go(scan)

        state.popTo { it == lesson }
        assertEquals(listOf(course, lesson), state.stack, "不含匹配页时保留到匹配页为止")

        state.popTo(inclusive = true) { it == lesson }
        assertEquals(listOf(course), state.stack, "inclusive 把匹配页也弹掉")
    }

    @Test
    fun `popTo 找不到时清空当前 Tab 的栈`() {
        val state = NavState()
        state.go(course)
        state.go(lesson)
        state.switchTab("profile")
        state.go(Route.PlanResultRoute)

        state.popTo { it == scan }

        assertTrue(state.stack.isEmpty(), "找不到目标页时清到根页")
        assertEquals(listOf(course, lesson), state.stack("learn"), "只影响当前 Tab")
    }

    @Test fun 返回拦截优先于出栈且页面主动返回不受拦截() {
        val nav = NavState()
        nav.go(Route.PaperRoute("p1"))
        var asked = 0
        val unregister = nav.register { asked++ }
        assertTrue(nav.backOrExit())
        assertEquals(1, asked)
        assertEquals(Route.PaperRoute("p1"), nav.top, "系统返回被拦截，页面还在")
        nav.back()
        assertEquals(null, nav.top, "页面主动返回直接出栈")
        unregister()
        assertFalse(nav.backOrExit(), "拦截注销后学习 Tab 根页返回即退出")
    }

    @Test fun 后登记的拦截器优先() {
        val nav = NavState()
        val calls = mutableListOf<String>()
        nav.register { calls += "a" }
        val second = nav.register { calls += "b" }
        nav.backOrExit()
        second()
        nav.backOrExit()
        assertEquals(listOf("b", "a"), calls)
    }

    @Test fun 页面绑定的拦截器只在页面位于栈顶时生效() {
        val nav = NavState()
        nav.go(course)
        nav.go(lesson)
        var asked = 0
        val unregister = nav.register(BackPage(NavState.LEARN_TAB, lesson)) { asked++ }

        assertTrue(nav.backOrExit())
        assertEquals(1, asked, "课时页在栈顶：系统返回交给页面的拦截器")
        assertEquals(lesson, nav.top, "被拦截时不出栈")

        // 页面主动返回（保存并退出）：直接出栈到详情页，不经过拦截。
        nav.back()
        assertEquals(course, nav.top)

        // 旧页在退出过渡里还留在组合里、还没注销拦截器：它已经不是显示的页面，系统返回不能交给它。
        assertTrue(nav.backOrExit())
        assertEquals(1, asked, "出栈后的旧页拦截器被忽略")
        assertNull(nav.top, "返回键继续出栈到根页")
        unregister()
    }

    @Test fun 页面拦截器注销后返回直接出栈() {
        val nav = NavState()
        nav.go(course)
        var asked = 0
        val unregister = nav.register(BackPage(NavState.LEARN_TAB, course)) { asked++ }
        assertTrue(nav.backOrExit())
        assertEquals(1, asked)
        assertEquals(course, nav.top)

        unregister()
        assertTrue(nav.backOrExit())
        assertEquals(1, asked, "注销后同页也不再拦截")
        assertNull(nav.top)
    }

    @Test fun 不在栈顶的页面拦截器被忽略() {
        val nav = NavState()
        nav.go(scan)
        nav.go(Route.PaperRoute("p1"))
        var asked = 0
        val unregister = nav.register(BackPage(NavState.LEARN_TAB, scan)) { asked++ }

        assertTrue(nav.backOrExit())
        assertEquals(0, asked, "拦截器属于下面那页：当前栈顶是试卷页")
        assertEquals(scan, nav.top, "出栈的是栈顶的试卷页")
        unregister()
    }

    @Test fun 别的Tab登记的页面拦截器不拦当前Tab() {
        val nav = NavState()
        nav.go(course)
        var asked = 0
        val unregister = nav.register(BackPage("practice", course)) { asked++ }

        assertTrue(nav.backOrExit())
        assertEquals(0, asked, "同一 Route 在别的 Tab 上不是当前页面")
        assertNull(nav.top)
        unregister()
    }

    @Test fun 应用根部不带页面绑定的拦截器始终有效且后登记优先() {
        val nav = NavState()
        val paper = Route.PaperRoute("p1")
        nav.go(paper)
        var pageAsked = 0
        var rootAsked = 0
        val unregisterPage = nav.register(BackPage(NavState.LEARN_TAB, paper)) { pageAsked++ }
        // 视频全屏层在应用根部登记（不带页面）：比页面后登记，先收到系统返回。
        val unregisterRoot = nav.register { rootAsked++ }

        assertTrue(nav.backOrExit())
        assertEquals(1, rootAsked, "根部的拦截器优先")
        assertEquals(0, pageAsked)
        assertEquals(paper, nav.top)

        unregisterRoot()
        assertTrue(nav.backOrExit())
        assertEquals(1, pageAsked, "根部拦截器注销后交给页面的拦截器")
        assertEquals(paper, nav.top)

        unregisterPage()
        assertTrue(nav.backOrExit())
        assertNull(nav.top)
    }

    /** XLG-FX-9 ①：每次登记 / 注销 / backOrExit 都打一行，页面对得上（真机用它核对登记是否释放）。 */
    @Test fun 返回拦截器登记注销与系统返回都会打调试日志() {
        val logs = mutableListOf<String>()
        val nav = NavState(perf = { logs += it })
        nav.go(course)
        nav.go(lesson)

        val unregister = nav.register(BackPage(NavState.LEARN_TAB, lesson)) {}
        assertTrue(nav.backOrExit())
        unregister()

        val page = "learn/LessonRoute(courseId=course-1, nodeId=node-1, lessonId=lesson-1)"
        assertEquals(
            listOf(
                "back registrations=1 pages=[$page] event=register",
                "back registrations=1 pages=[$page] event=backOrExit",
                "back registrations=0 pages=[] event=unregister",
            ),
            logs,
        )
    }

    /** 应用根部（视频全屏层）打印 root，Tab 根页打印 tab/tab，两者可以区分。 */
    @Test fun 日志里的根部登记与Tab根页登记可区分() {
        val logs = mutableListOf<String>()
        val nav = NavState(perf = { logs += it })

        val unregisterTab = nav.register(BackPage(NavState.LEARN_TAB, null)) {}
        val unregisterRoot = nav.register {}
        assertEquals("back registrations=1 pages=[learn/tab] event=register", logs[0])
        assertEquals("back registrations=2 pages=[learn/tab,root] event=register", logs[1])

        unregisterRoot()
        assertEquals("back registrations=1 pages=[learn/tab] event=unregister", logs[2])
        unregisterTab()
        assertEquals("back registrations=0 pages=[] event=unregister", logs[3])
    }
}
