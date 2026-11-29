package com.echinese.feature.exam.prep

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.study.QtypeRate
import com.echinese.core.model.syllabus.Skill
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-15 / RV-05：分项显示数据、题型正确率、模考副标题、近 4 周曲线，
 * 以及两个模型从假仓库汇总出的整页状态。仓库用 [fullPrepRepositories] 的假数据，不联网。
 */
class PrepModelTest {
    private val strings = Strings(Langs.ID, listOf(PrepStrings, DesignStrings))

    @Test
    fun 文案三语一致() {
        assertTrue(PrepStrings.problems().isEmpty(), PrepStrings.problems().toString())
    }

    @Test
    fun 备考Tab用新文案键且三语齐全() {
        assertEquals("exam.prep.tab", PrepTab(fullPrepRepositories(), FakeClock(TEST_NOW)).labelKey)
        assertEquals("Persiapan", PrepStrings.forLang(Langs.ID)["exam.prep.tab"])
        assertEquals("Prep", PrepStrings.forLang(Langs.EN)["exam.prep.tab"])
        assertEquals("备考", PrepStrings.forLang(Langs.ZH)["exam.prep.tab"])
    }

    @Test
    fun 分项按听读写顺序并带题型正确率() {
        val parts = partRows(testEstimate, testQuestionTypeMap())

        assertEquals(listOf(Skill.LISTENING, Skill.READING, Skill.WRITING), parts.map { it.part })
        assertEquals(listOf(52.0, 61.0, 29.0), parts.map { it.score })
        assertEquals(listOf(52, 61, 29), parts.map { it.percent })
        assertEquals(2, parts[0].qtypes.size)
        assertEquals("Q-3-listening-1", parts[0].qtypes[0].qtypeId)
        assertEquals(68, parts[0].qtypes[0].ratePercent)
        assertEquals(21, parts[0].qtypes[0].weightPercent)
        assertEquals(18, parts[2].qtypes[1].ratePercent)
        assertTrue(partRows(null, emptyMap()).isEmpty())
    }

    @Test
    fun 考纲里没有的题型不显示() {
        val estimate = testEstimate.copy(
            qtypes = listOf(QtypeRate("Q-unknown", 0.5)) + testEstimate.qtypes,
        )

        val parts = partRows(estimate, testQuestionTypeMap())

        assertFalse(parts.any { part -> part.qtypes.any { it.qtypeId == "Q-unknown" } })
        assertEquals(6, parts.sumOf { it.qtypes.size })
    }

    @Test
    fun 最弱分项是分数最低的一项() {
        val parts = partRows(testEstimate, testQuestionTypeMap())

        assertEquals(Skill.WRITING, weakestPart(parts)?.part)
        assertNull(weakestPart(emptyList()))
    }

    @Test
    fun 分数卡底部是及格线与最弱分项() {
        val parts = partRows(testEstimate, testQuestionTypeMap())

        assertEquals(
            "Lulus sekitar 180 · Paling lemah: Menulis",
            scoreFooter(parts, testEstimate.passLine, strings),
        )
    }

    @Test
    fun 模考提示只在考前四周内() {
        assertFalse(showMockTip(null))
        assertFalse(showMockTip(29))
        assertTrue(showMockTip(28))
        assertTrue(showMockTip(0))
        assertFalse(showMockTip(-1))
    }

    @Test
    fun 模考副标题优先显示上次成绩否则显示题数与时长() {
        val mocks = mockRows(testMockPapers)
        val done = mocks.first { it.id == "mock-hsk3-1" }
        val notDone = mocks.first { it.id == "mock-hsk3-2" }

        assertEquals("Terakhir 138 poin · Sel, 10 Nov", mockSubtitle(done, strings, JAKARTA))
        assertEquals("70 soal · sekitar 85 menit", mockSubtitle(notDone, strings, JAKARTA))
        assertEquals(
            "70 soal",
            mockSubtitle(notDone.copy(durationSec = null), strings, JAKARTA),
        )
    }

    @Test
    fun 近四周曲线按日期和满分归一化() {
        val points = scoreHistoryPoints(
            history = testScoreHistory,
            from = LocalDate.parse("2026-10-29"),
            to = LocalDate.parse("2026-11-25"),
            totalMax = 300.0,
        )

        assertEquals(5, points.size)
        assertEquals(0f, points.first().x, 0.001f)
        assertEquals(1f, points.last().x, 0.001f)
        assertEquals(121f / 300f, points.first().y, 0.001f)
        assertEquals(142f / 300f, points.last().y, 0.001f)
        assertEquals(21, historyDelta(points))
    }

    @Test
    fun 曲线跳过窗口外与日期为空的快照() {
        val history = listOf(
            scoreAt("2026-10-01", 100.0),
            scoreAt("", 111.0),
            scoreAt("2026-11-25", 142.0),
        )

        val points = scoreHistoryPoints(
            history = history,
            from = LocalDate.parse("2026-10-29"),
            to = LocalDate.parse("2026-11-25"),
            totalMax = 0.0,
        )

        assertEquals(1, points.size)
        assertEquals(1f, points.single().x, 0.001f)
        assertNull(historyDelta(points))
    }

    @Test
    fun 首页汇总分数分项与模考() = runTest {
        val state = PrepModel(fullPrepRepositories(), FakeClock(TEST_NOW), JAKARTA).state.first()

        assertTrue(state.loaded)
        assertFalse(state.goalMissing)
        assertEquals(3, state.level)
        assertEquals(111, state.examDaysLeft)
        assertEquals(142.0, state.score?.total)
        assertEquals(listOf(52, 61, 29), state.parts.map { it.percent })
        assertEquals(listOf("mock-hsk3-1", "mock-hsk3-2", "mock-hsk3-3"), state.mocks.map { it.id })
        assertFalse(state.showMockTip)
    }

    @Test
    fun 没有目标时两个页面都给引导状态() = runTest {
        val clock = FakeClock(TEST_NOW)

        val home = PrepModel(noGoalRepositories(), clock, JAKARTA).state.first()
        val detail = ScoreDetailModel(noGoalRepositories(), clock, JAKARTA).state.first()

        assertTrue(home.loaded)
        assertTrue(home.goalMissing)
        assertTrue(detail.loaded)
        assertTrue(detail.goalMissing)
    }

    @Test
    fun 详情汇总分项与近四周曲线() = runTest {
        val state = ScoreDetailModel(fullPrepRepositories(), FakeClock(TEST_NOW), JAKARTA).state.first()

        assertTrue(state.loaded)
        assertEquals(3, state.level)
        assertEquals(142.0, state.score?.total)
        assertEquals(180.0, state.score?.passLine)
        assertEquals(3, state.parts.size)
        assertEquals(6, state.parts.sumOf { it.qtypes.size })
        assertEquals(5, state.history.size)
        assertEquals(21, state.historyDelta)
    }
}
