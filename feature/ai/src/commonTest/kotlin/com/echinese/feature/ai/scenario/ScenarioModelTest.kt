package com.echinese.feature.ai.scenario

import com.echinese.core.data.ai.MockAiService
import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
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

/** 情景对话状态机：开场白、目标推进、纠正入库、完成判定、再来一次、离线。 */
class ScenarioModelTest {
    private val online = MutableStateFlow(true)

    @Test
    fun 进入情景写入开场白_目标逐个完成_最后显示完成卡() = runTest {
        val service = MockAiService(online, FakeClock())
        val scenario = service.scenarios("hsk1").first { it.id == "u2" }
        val model = ScenarioModel(scenario, service, online, backgroundScope, Langs.ID, "hsk1")
        settle()

        val opening = model.state.value.messages.single()
        assertEquals(AiRole.Assistant, opening.role)
        assertEquals(scenario.opening, opening.text)

        assertTrue(model.send("我要茶"))
        settle()
        assertEquals(setOf(1), model.state.value.completedGoals)
        assertEquals(1, model.state.value.correctionCount)
        assertFalse(model.state.value.complete)

        assertTrue(model.send("我要一杯茶"))
        settle()
        assertEquals(setOf(1, 2), model.state.value.completedGoals)
        assertFalse(model.state.value.complete)

        assertTrue(model.send("多少钱"))
        settle()
        val done = model.state.value
        assertTrue(done.complete)
        assertEquals(setOf(1, 2, 3), done.completedGoals)
        assertEquals(3, done.userTurns)
        assertEquals(1, done.correctionCount)
        assertFalse(done.canSend)
        assertTrue(done.streamingText.isEmpty())
        assertEquals(visibleScenarioText(done.messages.last().text), done.lastTeacherText)
        // 标记原样留在线程里（AI-01 的脚本进度），只是界面显示时去掉
        assertTrue(done.messages.last().text.contains(SCENARIO_GOAL_MARKER_START))
    }

    @Test
    fun 再来一次_清空线程并重新写入开场白() = runTest {
        val service = MockAiService(online, FakeClock())
        val scenario = service.scenarios("hsk1").first { it.id == "u2" }
        val model = ScenarioModel(scenario, service, online, backgroundScope, Langs.ID, "hsk1")
        settle()
        assertTrue(model.send("我要茶"))
        settle()
        assertTrue(model.state.value.completedGoals.isNotEmpty())

        model.restart()
        settle()

        val state = model.state.value
        assertEquals(1, state.messages.size)
        assertEquals(AiRole.Assistant, state.messages.single().role)
        assertEquals(scenario.opening, state.messages.single().text)
        assertTrue(state.completedGoals.isEmpty())
        assertFalse(state.complete)
        assertEquals(1, service.thread(model.threadId).first().size)
    }

    @Test
    fun 离线时开场白仍能显示_不能发送() = runTest {
        val offline = MutableStateFlow(false)
        val service = MockAiService(offline, FakeClock())
        val scenario = service.scenarios("hsk1").first { it.id == "u2" }
        val model = ScenarioModel(scenario, service, offline, backgroundScope, Langs.ID, "hsk1")
        settle()

        assertFalse(model.state.value.online)
        assertTrue(model.state.value.blocked)
        assertFalse(model.state.value.canSend)
        assertEquals(scenario.opening, model.state.value.messages.single().text)
        assertFalse(model.send("我要茶"))
        settle()
        assertEquals(1, model.state.value.messages.size)
    }

    @Test
    fun 线程里未回复的用户消息自动继续() = runTest {
        val service = MockAiService(online, FakeClock())
        val scenario = service.scenarios("hsk1").first { it.id == "u2" }
        service.append(
            scenarioThreadId("u2"),
            AiMessage(id = "restored-1", role = AiRole.User, text = "我要茶", atMs = 1_000),
        )
        val model = ScenarioModel(scenario, service, online, backgroundScope, Langs.ID, "hsk1")
        settle()

        val state = model.state.value
        assertEquals(2, state.messages.size)
        assertEquals(AiRole.Assistant, state.messages.last().role)
        assertEquals(setOf(1), state.completedGoals)
    }

    /** backgroundScope 的协程不会被 advanceUntilIdle 自动推进，这里手动走完流式回复。 */
    private fun TestScope.settle() {
        advanceTimeBy(10_000)
        runCurrent()
    }
}
