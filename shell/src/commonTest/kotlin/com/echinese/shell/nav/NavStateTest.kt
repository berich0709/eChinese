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
    private val downloads = Route.DownloadsRoute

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

        state.go(downloads)

        assertTrue(before.stack.isEmpty())
        assertNull(before.top)
        assertEquals(listOf(downloads), state.stack)
    }

    @Test
    fun `未注册的 Route 可以正常压栈和出栈`() {
        val state = NavState()
        state.go(downloads)

        assertEquals(downloads, state.top)
        assertTrue(state.backOrExit())
        assertNull(state.top)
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
}
