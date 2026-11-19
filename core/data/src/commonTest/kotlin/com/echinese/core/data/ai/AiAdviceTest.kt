package com.echinese.core.data.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiAction
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 今日建议：按进度和到期复习给 1–2 个动作，离线仍可用。 */
class AiAdviceTest {

    @Test
    fun 有到期复习时先复习再继续学习() = runTest {
        val advice = newService().advice("hsk1", snapshot(minutesToday = 2, reviewDue = 4), ctx(Langs.ID))

        assertEquals(2, advice.actions.size)
        assertTrue(advice.actions.any { it.route == Route.ReviewRoute("due") })
        assertTrue(advice.actions.any { it.route == Route.TabRoute("learn") })
        assertTrue(advice.text.contains("4"))
        assertTrue(advice.actions.all { it.label.values.size == 3 })
    }

    @Test
    fun 今日目标完成后推荐情景对话() = runTest {
        val advice = newService().advice("hsk1", snapshot(minutesToday = 12, reviewDue = 0), ctx(Langs.ID))

        assertEquals(2, advice.actions.size)
        val chat = advice.actions.filterIsInstance<AiAction>().first { it.route is Route.AiChatRoute }
        val route = chat.route as Route.AiChatRoute
        assertEquals("scenario/u1", route.thread)
        assertEquals("u1", route.scenarioId)
        assertTrue(advice.actions.any { it.route == Route.TabRoute("learn") })
    }

    @Test
    fun 完成度较高时情景对话换成u2() = runTest {
        val advice = newService().advice(
            "hsk1",
            snapshot(minutesToday = 12, reviewDue = 0, completion = 0.8f),
            ctx(Langs.ID),
        )
        val route = advice.actions.map { it.route }.filterIsInstance<Route.AiChatRoute>().single()
        assertEquals("scenario/u2", route.thread)
        assertEquals("u2", route.scenarioId)
    }

    @Test
    fun 今天还没开始时先学一课() = runTest {
        val advice = newService().advice("hsk1", snapshot(minutesToday = 0, reviewDue = 0), ctx(Langs.ID))

        assertTrue(advice.text.isNotBlank())
        assertTrue(advice.actions.any { it.route == Route.TabRoute("learn") })
        assertTrue(advice.actions.size in 1..2)
    }

    @Test
    fun 学到一半时给出还差多少分钟() = runTest {
        val advice = newService().advice(
            "hsk1",
            snapshot(minutesToday = 3, reviewDue = 0, dailyGoalMinutes = 10),
            ctx(Langs.ZH),
        )
        assertTrue(advice.text.contains("3"))
        assertTrue(advice.text.contains("7"))
        assertTrue(advice.text.contains("分钟"))
        assertTrue(advice.actions.size in 1..2)
    }

    @Test
    fun 离线时仍返回本地建议且不消耗次数() = runTest {
        val service = MockAiService(MutableStateFlow(false), FakeClock())
        val advice = service.advice("hsk1", snapshot(minutesToday = 3, reviewDue = 0), ctx(Langs.EN))

        assertTrue(advice.text.isNotBlank())
        assertTrue(advice.actions.isNotEmpty())
        assertEquals(0, service.quota.value.used)
    }

    @Test
    fun 三种讲解语言各有一套建议() = runTest {
        val service = newService()
        val id = service.advice("hsk1", snapshot(minutesToday = 3, reviewDue = 0), ctx(Langs.ID)).text
        val en = service.advice("hsk1", snapshot(minutesToday = 3, reviewDue = 0), ctx(Langs.EN)).text
        val zh = service.advice("hsk1", snapshot(minutesToday = 3, reviewDue = 0), ctx(Langs.ZH)).text

        assertTrue(id.contains("menit"))
        assertTrue(en.contains("minutes"))
        assertTrue(zh.contains("分钟"))
    }

    @Test
    fun 各分支建议都不超过120字且动作不超过两个() = runTest {
        val service = newService()
        val snapshots = listOf(
            snapshot(minutesToday = 2, reviewDue = 4),
            snapshot(minutesToday = 12, reviewDue = 0),
            snapshot(minutesToday = 0, reviewDue = 0),
            snapshot(minutesToday = 3, reviewDue = 0),
        )
        for (lang in listOf(Langs.ID, Langs.EN, Langs.ZH)) {
            for (snap in snapshots) {
                val advice = service.advice("hsk1", snap, ctx(lang))
                assertTrue(advice.text.length <= MAX_REPLY_CHARS, "$lang: ${advice.text}")
                assertTrue(advice.actions.size in 1..2)
            }
        }
    }

    private fun newService(): MockAiService = MockAiService(MutableStateFlow(true), FakeClock())

    private fun ctx(lang: LangCode): AiContext = AiContext(lang = lang)

    private fun snapshot(
        minutesToday: Int,
        reviewDue: Int,
        dailyGoalMinutes: Int = 10,
        completion: Float = 0.2f,
    ): ProgressSnapshot = ProgressSnapshot(
        courseId = "hsk1",
        dailyGoalMinutes = dailyGoalMinutes,
        minutesToday = minutesToday,
        reviewDue = reviewDue,
        completion = completion,
    )
}
