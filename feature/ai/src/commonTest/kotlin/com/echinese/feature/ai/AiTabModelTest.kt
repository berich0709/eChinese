package com.echinese.feature.ai

import com.echinese.core.data.ai.MockAiService
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.content.Course
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AI 老师 Tab 的状态：最近对话、快捷问题、当前课程。 */
class AiTabModelTest {
    private val clock = FakeClock(NOW_MS)
    private val online = MutableStateFlow(true)

    @Test
    fun 最近对话只含有消息的线程_按最后一条时间倒序() = runTest {
        val service = MockAiService(online, clock)
        service.append(FREE_THREAD, AiMessage(id = "", role = AiRole.User, text = "Halo", atMs = 0))
        clock.now += 1_000
        service.append(scenarioThread("u2"), AiMessage(id = "", role = AiRole.User, text = "我要茶", atMs = 0))
        val model = AiTabModel(service, online, backgroundScope)

        model.setScenarios(service.scenarios("hsk1"))
        settle()

        val recent = model.state.value.recent
        assertEquals(2, recent.size)
        assertEquals(scenarioThread("u2"), recent[0].threadId)
        assertEquals("u2", recent[0].scenarioId)
        assertEquals("我要茶", visibleReplyText(recent[0].preview))
        assertEquals(FREE_THREAD, recent[1].threadId)
        assertEquals(null, recent[1].scenarioId)
        assertEquals(1, recent[1].messageCount)
    }

    @Test
    fun 快捷问题写入自由问答线程() = runTest {
        val service = MockAiService(online, clock)
        val model = AiTabModel(service, online, backgroundScope)
        settle()

        assertTrue(model.state.value.canAsk)
        assertTrue(model.ask("Apa arti 菜单?"))
        settle()
        val thread = service.thread(FREE_THREAD).first()
        assertEquals(1, thread.size)
        assertEquals("Apa arti 菜单?", thread.single().text)
        assertEquals(AiRole.User, thread.single().role)
    }

    @Test
    fun 离线时快捷问题不写入线程() = runTest {
        val offline = MutableStateFlow(false)
        val service = MockAiService(offline, clock)
        val model = AiTabModel(service, offline, backgroundScope)
        settle()

        assertFalse(model.state.value.canAsk)
        assertFalse(model.ask("Halo"))
        settle()
        assertTrue(service.thread(FREE_THREAD).first().isEmpty())
    }

    @Test
    fun 当前课程优先取设置里的_否则第一门主线课() {
        val courses = listOf(
            Course("tones", "hsk", "special", "list", LocalizedText.Empty),
            Course("hsk2", "hsk", "main", "path", LocalizedText.Empty),
            Course("hsk3", "hsk", "main", "path", LocalizedText.Empty),
        )
        assertEquals("hsk3", pickCourseId(courses, "hsk3"))
        // 设置里的课程不在列表（被下架 / 换学科）时退回第一门主线课
        assertEquals("hsk2", pickCourseId(courses, "gone"))
        assertEquals("tones", pickCourseId(listOf(courses.first()), null))
        assertEquals(null, pickCourseId(emptyList(), null))
    }

    /** backgroundScope 的线程订阅不会被 advanceUntilIdle 自动推进，这里手动推进虚拟时间。 */
    private fun TestScope.settle() {
        advanceTimeBy(10_000)
        runCurrent()
    }

    private companion object {
        const val NOW_MS = 1_795_600_000_000L
    }
}
