package com.echinese.feature.ai

import com.echinese.core.data.ai.MockAiService
import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** AI 对话页状态机：发送流程、流式、纠正入库、离线 / 次数、Tab 快捷问题留下的待回复消息。 */
class AiChatModelTest {
    private val clock = FakeClock(NOW_MS)
    private val online = MutableStateFlow(true)

    @Test
    fun 发送流程_用户消息_流式回复_老师消息入库() = runTest {
        val service = MockAiService(online, clock)
        val model = AiChatModel(service, online, backgroundScope, FREE_THREAD, null, Langs.ID, "hsk1")
        runCurrent()

        assertTrue(model.send("Apa arti 菜单?"))
        runCurrent()
        assertTrue(model.state.value.sending)
        assertTrue(model.state.value.streamingText.isEmpty())

        advanceTimeBy(120)
        runCurrent()
        val streaming = model.state.value
        assertTrue(streaming.streamingText.isNotEmpty())
        assertEquals(1, streaming.messages.size)
        assertEquals(AiRole.User, streaming.messages.single().role)

        settle()
        val state = model.state.value
        assertFalse(state.sending)
        assertTrue(state.streamingText.isEmpty())
        assertEquals(2, state.messages.size)
        assertEquals(AiRole.User, state.messages[0].role)
        assertEquals(AiRole.Assistant, state.messages[1].role)
        assertTrue(state.messages[1].text.isNotEmpty())
        // 老师消息写回本机线程，离开页面再回来还能看到
        val stored = service.thread(FREE_THREAD).first()
        assertEquals(state.messages.map { it.text }, stored.map { it.text })
        assertEquals(1, service.quota.value.used)
    }

    @Test
    fun 离线时不能发送_不写线程也不扣次数() = runTest {
        val offline = MutableStateFlow(false)
        val service = MockAiService(offline, clock)
        val model = AiChatModel(service, offline, backgroundScope, FREE_THREAD, null, Langs.ID, "hsk1")
        runCurrent()

        assertFalse(model.state.value.online)
        assertTrue(model.state.value.blocked)
        assertFalse(model.state.value.canSend)
        assertFalse(model.send("Halo"))

        settle()
        assertTrue(model.state.value.messages.isEmpty())
        assertEquals(0, service.quota.value.used)
        assertEquals(emptyList(), service.thread(FREE_THREAD).first())
    }

    @Test
    fun 情景对话的纠正随老师消息一起入库() = runTest {
        val service = MockAiService(online, clock)
        val thread = scenarioThread("u2")
        val model = AiChatModel(service, online, backgroundScope, thread, "u2", Langs.ID, "hsk1")
        runCurrent()

        assertTrue(model.send("我要茶"))
        settle()

        val reply = model.state.value.messages.last()
        assertEquals(AiRole.Assistant, reply.role)
        val correction = assertNotNull(reply.correction)
        assertEquals("我要茶", correction.original)
        assertTrue(correction.corrected.contains("一杯茶"))
        assertNotNull(correction.note)
        // 目标标记保留在存库文本里（AI-03 用），界面显示时去掉
        assertTrue(reply.text.contains("[goal:"))
        assertFalse(visibleReplyText(reply.text).contains("[goal:"))
    }

    @Test
    fun 次数用完后不能再发送() = runTest {
        val service = MockAiService(online, clock, limit = 1)
        val model = AiChatModel(service, online, backgroundScope, FREE_THREAD, null, Langs.ID, "hsk1")
        runCurrent()

        assertTrue(model.send("Halo"))
        settle()
        assertTrue(model.state.value.quota.exhausted)
        assertFalse(model.state.value.canSend)
        assertFalse(model.send("Satu lagi"))

        settle()
        assertEquals(2, model.state.value.messages.size)
    }

    @Test
    fun 线程里未回复的用户消息自动开始流式回复() = runTest {
        val service = MockAiService(online, clock)
        service.append(FREE_THREAD, AiMessage(id = "tab-1", role = AiRole.User, text = "Apa arti 茶?", atMs = NOW_MS))
        val model = AiChatModel(service, online, backgroundScope, FREE_THREAD, null, Langs.ID, "hsk1")
        runCurrent()

        settle()
        val state = model.state.value
        assertEquals(2, state.messages.size)
        assertEquals(AiRole.Assistant, state.messages.last().role)
        assertEquals(1, service.quota.value.used)
    }

    /** backgroundScope 的协程不会被 advanceUntilIdle 自动推进，这里手动走完流式回复。 */
    private fun TestScope.settle() {
        advanceTimeBy(10_000)
        runCurrent()
    }

    private companion object {
        const val NOW_MS = 1_795_600_000_000L
    }
}
