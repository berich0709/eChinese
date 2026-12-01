package com.echinese.feature.practice.discover

import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AiChatModelTest {
    @Test
    fun 情景对话打开时补开场白并显示角色与目标() = runTest {
        val scenario = discoverScenario()
        val ai = FakeAiService(scenarioList = listOf(scenario))
        val model = model(ai, chatRoute(thread = "scenario/u2", scenarioId = "u2"))

        model.load()

        val state = model.state.value
        assertTrue(state.loaded)
        assertEquals("u2", state.scenario?.id)
        assertEquals(scenario.goals.size, state.scenario?.goals?.size)
        assertEquals(1, state.messages.size)
        assertEquals(AiRole.Assistant, state.messages[0].message.role)
        assertEquals(scenario.opening, state.messages[0].message.text)
        assertEquals(listOf("scenario/u2"), ai.appendedThreads)
    }

    @Test
    fun 用户句子的纠正显示在气泡下方_目标标记不打进回复() = runTest {
        val correction = AiCorrection(
            original = "我要一个炒饭。",
            corrected = "我要一份炒饭。",
            note = "名词前要加量词。",
        )
        val ai = FakeAiService(
            scenarioList = listOf(discoverScenario()),
            chunks = listOf(
                AiChunk.Correction(correction),
                AiChunk.Delta("[goal:1] 好的，一份炒饭。"),
                AiChunk.Done,
            ),
        )
        val model = model(ai, chatRoute(thread = "scenario/u2", scenarioId = "u2"))
        model.load()
        model.onDraftChange("我要一个炒饭。")

        model.send()

        val state = model.state.value
        val user = state.messages.first { it.fromUser }
        assertEquals("我要一份炒饭。", user.correction?.corrected)
        assertFalse(user.checked)
        val assistant = state.messages.last()
        assertEquals(AiRole.Assistant, assistant.message.role)
        assertEquals("好的，一份炒饭。", assistant.message.text)
        assertEquals(setOf(1), state.completedGoals)
        assertFalse(state.sending)
        assertNull(state.failure)
    }

    @Test
    fun 说对了显示绿色标记() = runTest {
        val ai = FakeAiService(chunks = listOf(AiChunk.Delta("好的，一份炒饭。"), AiChunk.Done))
        val model = model(ai, chatRoute())
        model.load()
        model.onDraftChange("我要一份炒饭。")

        model.send()

        val user = model.state.value.messages.first { it.fromUser }
        assertNull(user.correction)
        assertTrue(user.checked)
    }

    @Test
    fun 离线失败给出原因且不追加老师回复() = runTest {
        val ai = FakeAiService(chunks = listOf(AiChunk.Failed(AiFailure.Offline)))
        val model = model(ai, chatRoute())
        model.load()
        model.onDraftChange("你好")

        model.send()

        val state = model.state.value
        assertEquals(AiFailure.Offline, state.failure)
        assertFalse(state.sending)
        assertNull(state.streamingText)
        assertEquals(0, state.messages.count { it.message.role == AiRole.Assistant })
        val user = state.messages.first { it.fromUser }
        assertFalse(user.checked)
    }

    @Test
    fun 问一个问题用ask线程并带上目标级别与课程() = runTest {
        val ai = FakeAiService(chunks = listOf(AiChunk.Delta("你好！"), AiChunk.Done))
        val model = model(ai, chatRoute(thread = "ask"))
        model.load()
        assertTrue(model.state.value.ask)
        model.onDraftChange("你好")

        model.send()

        assertTrue(ai.appendedThreads.isNotEmpty())
        assertTrue(ai.appendedThreads.all { it == "ask" })
        assertEquals("HSK 3", ai.lastContext?.hskLevel)
        assertEquals("hsk3", ai.lastContext?.courseId)
        assertEquals("id", ai.lastContext?.lang)
    }

    @Test
    fun 目标标记在流式分块被切断时先不显示() {
        val (complete, goals) = stripGoalMarkers("[goal:1] 好的。")
        assertEquals("好的。", complete)
        assertEquals(setOf(1), goals)

        val (partial, partialGoals) = stripGoalMarkers("[goal:1")
        assertEquals("", partial)
        assertTrue(partialGoals.isEmpty())
    }

    private fun model(
        ai: FakeAiService,
        route: Route.AiChatRoute,
        goal: Goal? = Goal(level = 3, purposes = listOf(Purpose.EXAM)),
        settings: UserSettings = UserSettings(currentCourseId = "hsk3", explainLang = "id"),
    ): AiChatModel = AiChatModel(
        ai = ai,
        goal = MutableStateFlow(goal),
        settings = MutableStateFlow(settings),
        clock = DiscoverClock,
        route = route,
    )
}
