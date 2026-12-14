package com.echinese.engine.exam.session

import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** P1-15：计时基于注入的 Clock 的截止时刻，不依赖 tick 传入的秒数。 */
class DefaultExamSessionClockTest {
    @Test fun `P1-15 时钟前进十分钟不 tick 后剩余时间按截止时刻计算`() = runTest {
        val harness = harness(examplePaper().copy(navigation = "free"))
        val session = harness.session

        harness.clock.now += 10 * 60 * 1000L
        session.tick()

        assertEquals(1200, session.state.value.timer.remaining)
        assertEquals("listening", session.state.value.timer.activeKey)
    }

    @Test fun `P1-15 tick 不再按传入的秒数扣时`() = runTest {
        val session = harness(examplePaper()).session

        session.tick(600)

        assertEquals(1800, session.state.value.timer.remaining)
    }

    @Test fun `P1-15 卡顿超过整卷截止时间时一次 tick 自动交卷`() = runTest {
        val paper = examplePaper().copy(timing = "paper_total", durationSec = 60, navigation = "free")
        val harness = harness(paper)
        harness.clock.now += 120_000

        harness.session.tick()

        assertTrue(harness.session.state.value.finished)
        assertEquals(0, harness.session.state.value.timer.remaining)
        assertEquals(120, harness.session.result.value?.durationSec)
    }

    @Test fun `P0-4 restore 恢复原开考时刻、作答与位置_计时按恢复后的剩余时间继续`() = runTest {
        val harness = harness(examplePaper().copy(navigation = "free"))
        val now = harness.clock.now
        val startedAt = now - 5 * 60 * 1000L

        harness.session.restore(
            startedAtMs = startedAt,
            position = Position(0, 0, 0),
            responses = mapOf("pq1" to answer("B")),
            timer = TimerState(remainingSec = mapOf("listening" to 600), activeKey = "listening"),
        )
        harness.session.tick()

        val state = harness.session.state.value
        assertEquals(startedAt, state.startedAtMs)
        assertEquals(answer("B"), state.responses["pq1"])
        assertEquals(600, state.timer.remaining)
        harness.session.submit()
        assertEquals(300, harness.session.result.value?.durationSec)
    }
}
