package com.echinese.engine.step.stem.lookup

import com.echinese.core.model.Langs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 查词流程：每次点击都上报 lookup，成功/失败都更新不可变状态，关闭后清空。 */
class LookupControllerTest {
    private fun controller() = LookupController(CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun 点字上报lookup事件并填充面板() {
        val host = LookupTestHost()
        val controller = controller()
        val teaIndex = 10
        controller.onCharTap(host, teaIndex, LookupFixtures.chars[teaIndex])

        assertEquals(listOf("lookup" to mapOf("char" to "茶")), host.events)
        assertEquals(teaIndex, controller.state.selection?.index)
        assertEquals("茶", controller.state.selection?.char?.text)
        assertFalse(controller.state.loading)
        assertEquals("teh", controller.state.panel(Langs.ID)?.meaning)
        assertEquals(3, controller.state.panel(Langs.ID)?.words?.size)
    }

    @Test
    fun 查不到时面板为空但事件仍然记录() {
        val host = LookupTestHost(entry = null)
        val controller = controller()
        controller.onCharTap(host, 10, LookupFixtures.chars[10])

        assertEquals(1, host.events.size)
        assertFalse(controller.state.loading)
        assertNull(controller.state.panel(Langs.ID))
    }

    @Test
    fun 关闭面板清空选中和词条() {
        val host = LookupTestHost()
        val controller = controller()
        controller.onCharTap(host, 10, LookupFixtures.chars[10])
        controller.dismiss()

        assertNull(controller.state.selection)
        assertNull(controller.state.entry)
        assertFalse(controller.state.isOpen)
    }

    @Test
    fun 标点不触发查词() {
        val host = LookupTestHost()
        val controller = controller()
        controller.onCharTap(host, 3, LookupFixtures.chars[3])

        assertTrue(host.events.isEmpty())
        assertNull(controller.state.selection)
    }

    @Test
    fun 加入生词本只在有词条时生效() {
        val host = LookupTestHost()
        val controller = controller()
        controller.markAdded()
        assertFalse(controller.state.added)

        controller.onCharTap(host, 10, LookupFixtures.chars[10])
        controller.markAdded()
        assertTrue(controller.state.added)
    }

    @Test
    fun 考纲外的字没有考点id不能加入生词本() {
        val host = LookupTestHost(entry = LookupFixtures.tea.copy(pointId = null))
        val controller = controller()
        controller.onCharTap(host, 10, LookupFixtures.chars[10])

        controller.markAdded()

        assertFalse(controller.state.added)
    }
}
