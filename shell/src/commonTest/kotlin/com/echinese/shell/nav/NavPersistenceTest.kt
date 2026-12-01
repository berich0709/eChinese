package com.echinese.shell.nav

import com.echinese.core.model.route.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Z-1：Activity 重建 / 进程恢复后回到上次停留的二级页，返回先回该 Tab 的根页。 */
class NavPersistenceTest {
    @Test
    fun 恢复书页后返回回到书房根页而不是退出() {
        val first = NavState()
        first.switchTab("studyroom")
        first.go(Route.BookRoute("words"))

        val restored = NavState()
        assertTrue(restored.restoreFromJson(first.saveToJson()))
        assertEquals("studyroom", restored.currentTab)
        assertEquals(Route.BookRoute("words"), restored.top)

        assertTrue(restored.backOrExit(), "返回应出栈到书房根页")
        assertEquals("studyroom", restored.currentTab)
        assertNull(restored.top)

        assertTrue(restored.backOrExit(), "书房根页再返回回学习 Tab")
        assertEquals(NavState.LEARN_TAB, restored.currentTab)
        assertFalse(restored.backOrExit(), "学习根页才退出 App")
    }

    @Test
    fun 多Tab栈和普通二级页可以往返() {
        val first = NavState()
        first.go(Route.CourseLessonRoute("hsk3", "L-3-01"))
        first.go(Route.PointRoute("W-你好"))
        first.switchTab("me")
        first.go(Route.SettingsRoute)

        val raw = first.saveToJson()
        val restored = NavState()
        assertTrue(restored.restoreFromJson(raw))
        assertEquals("me", restored.currentTab)
        assertEquals(listOf<Route>(Route.SettingsRoute), restored.stack("me"))
        assertEquals(
            listOf(Route.CourseLessonRoute("hsk3", "L-3-01"), Route.PointRoute("W-你好")),
            restored.stack("learn"),
        )
        assertEquals(raw, restored.saveToJson(), "保存 / 恢复是稳定的往返")
    }

    @Test
    fun 损坏或空的快照保持默认导航() {
        val state = NavState()
        assertFalse(state.restoreFromJson(null))
        assertFalse(state.restoreFromJson(""))
        assertFalse(state.restoreFromJson("{not-json"))
        assertEquals(NavState.LEARN_TAB, state.currentTab)
        assertNull(state.top)
    }
}
