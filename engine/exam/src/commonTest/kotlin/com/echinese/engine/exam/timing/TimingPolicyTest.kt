package com.echinese.engine.exam.timing

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.Section
import com.echinese.core.model.ext.TimerOutcome
import com.echinese.core.model.ext.TimerState
import com.echinese.engine.exam.navigation.builtInNavigation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class TimingPolicyTest {
    private val listening = Section("listening", LocalizedText.Empty, durationSec = 60)
    private val reading = Section("reading", LocalizedText.Empty, durationSec = 90)
    private val paper = Paper(
        id = "p-timing",
        subjectId = "hsk",
        title = LocalizedText.Empty,
        durationSec = 120,
        sections = listOf(listening, reading),
    )

    @Test fun 整卷计时一个键且时间到返回整卷超时() {
        val initial = PaperTotalTiming.initial(paper)
        assertEquals("paper", initial.activeKey)
        assertEquals(120, initial.remainingSec["paper"])

        val running = assertIs<TimerOutcome.Running>(PaperTotalTiming.tick(initial, 20))
        assertEquals(100, running.state.remaining)
        assertEquals("paper", running.state.activeKey)

        val expired = assertIs<TimerOutcome.PaperExpired>(PaperTotalTiming.tick(running.state, 100))
        assertEquals(0, expired.state.remaining)
    }

    @Test fun 整卷计时进入分部不切换且暂停不减() {
        val initial = PaperTotalTiming.initial(paper)
        val entered = PaperTotalTiming.onSectionEnter(initial, reading)
        assertEquals(initial, entered)

        val paused = initial.copy(paused = true)
        assertEquals(TimerOutcome.Running(paused), PaperTotalTiming.tick(paused, 30))
    }

    @Test fun 分部计时每个分部一个键并随进入切换() {
        val initial = PerSectionTiming.initial(paper)
        assertEquals("listening", initial.activeKey)
        assertEquals(60, initial.remainingSec["listening"])
        assertEquals(90, initial.remainingSec["reading"])

        val entered = PerSectionTiming.onSectionEnter(initial, reading)
        assertEquals("reading", entered.activeKey)
        assertEquals(60, entered.remainingSec["listening"], "切到阅读不应重置听力剩余时间")

        val running = assertIs<TimerOutcome.Running>(PerSectionTiming.tick(entered, 10))
        assertEquals(80, running.state.remaining)
        assertEquals(60, running.state.remainingSec["listening"])
    }

    @Test fun 分部计时时间到返回当前分部超时() {
        val state = PerSectionTiming.onSectionEnter(PerSectionTiming.initial(paper), reading)
        val expired = assertIs<TimerOutcome.SectionExpired>(PerSectionTiming.tick(state, 90))
        assertEquals("reading", expired.sectionId)
        assertEquals(0, expired.state.remaining)
    }

    @Test fun 分部计时暂停不减() {
        val paused = PerSectionTiming.initial(paper).copy(paused = true)
        assertEquals(TimerOutcome.Running(paused), PerSectionTiming.tick(paused, 10))
    }

    @Test fun 不计时永远不超时() {
        val initial = UntimedTiming.initial(paper)
        assertEquals(TimerOutcome.Running(initial), UntimedTiming.tick(initial, 10_000))
        assertEquals(initial, UntimedTiming.onSectionEnter(initial, reading))
        assertEquals(0, initial.remaining)
    }

    @Test fun 内置计时与翻页策略清单() {
        assertEquals(setOf("paper_total", "per_section", "untimed"), builtInTiming().map { it.type }.toSet())
        assertEquals(listOf("free", "forward_only", "section_locked"), builtInNavigation().map { it.type })
    }

    @Test fun 空剩余时间的分部计时也返回超时而不是崩溃() {
        val empty = TimerState(remainingSec = emptyMap(), activeKey = "missing")
        val expired = assertIs<TimerOutcome.SectionExpired>(PerSectionTiming.tick(empty, 1))
        assertEquals("missing", expired.sectionId)
    }
}
