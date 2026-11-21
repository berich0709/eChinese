package com.echinese.feature.exam.prep

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.v2.KnowledgePoint
import com.echinese.core.model.v2.Skill
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-16：模考报告（P23）的逻辑。
 *
 * 覆盖：和上次比（↑ / ↓ / =）、分项得分条的顺序与满分、薄弱考点对应的题、
 * 考点显示名、报告标题与「上次」文案、整页状态（有成绩 / 没有成绩）与模型从假仓库汇总。
 */
class PaperReportModelTest {
    private val strings = Strings(Langs.ID, listOf(PrepStrings, DesignStrings))

    @Test
    fun 文案三语一致() {
        assertTrue(PrepStrings.problems().isEmpty(), PrepStrings.problems().toString())
    }

    @Test
    fun 和上次比_提高_下降_持平_没有上次() {
        val current = v16CurrentResult
        val previous = v16PreviousResult

        val up = assertNotNull(compareWithLast(current, previous))
        assertEquals(121.0, up.previous)
        assertEquals(17, up.delta)
        assertEquals(ScoreTrend.Up, up.trend)

        val down = assertNotNull(compareWithLast(previous, current))
        assertEquals(-17, down.delta)
        assertEquals(ScoreTrend.Down, down.trend)

        val same = assertNotNull(compareWithLast(current, current.copy(total = current.total)))
        assertEquals(0, same.delta)
        assertEquals(ScoreTrend.Same, same.trend)

        assertNull(compareWithLast(current, null))
        assertNull(compareWithLast(null, previous))
    }

    @Test
    fun 分项得分条按读写写顺序且满分取总分均分() {
        val rows = reportPartRows(v16CurrentResult)

        assertEquals(listOf(Skill.LISTENING, Skill.READING, Skill.WRITING), rows.map { it.part })
        assertEquals(listOf(49.0, 60.0, 29.0), rows.map { it.score })
        assertEquals(listOf(100.0, 100.0, 100.0), rows.map { it.max })
        assertEquals(0.49f, rows[0].fraction, 0.001f)
        assertEquals(0, reportPartRows(null).size)
    }

    @Test
    fun 分项结果里不常见的部分排在后面() {
        val result = v16CurrentResult.copy(parts = mapOf(Skill.SPEAKING to 10.0, Skill.LISTENING to 20.0))

        assertEquals(listOf(Skill.LISTENING, Skill.SPEAKING), reportPartRows(result).map { it.part })
    }

    @Test
    fun 薄弱考点对应的题按卷内顺序去重且受上限限制() {
        val items = weakItemIds(v16Paper, v16WeakPointIds, limit = 10)

        assertEquals(listOf("it-mock-01", "it-mock-03", "it-mock-04"), items)
        assertEquals(2, weakItemIds(v16Paper, v16WeakPointIds, limit = 2).size)
        assertEquals(0, weakItemIds(v16Paper, emptyList(), limit = 10).size)
        assertEquals(0, weakItemIds(null, v16WeakPointIds, limit = 10).size)
    }

    @Test
    fun 考点显示名跟随界面语言() {
        val grammar = v16Points[0]
        val word = KnowledgePoint.Word(id = "W-杯", level = 3, hanzi = "杯", pinyin = "bēi")

        assertEquals("量词", pointLabel(grammar, grammar.id, Langs.ZH))
        assertEquals("Measure words", pointLabel(grammar, grammar.id, Langs.EN))
        assertEquals("杯", pointLabel(word, word.id, Langs.ID))
        assertEquals("W-未知", pointLabel(null, "W-未知", Langs.ID))
    }

    @Test
    fun 报告标题与上次文案() {
        val state = v16ReportState()

        assertEquals("Simulasi 1 · Laporan", reportTitle(state, strings))
        assertEquals("Sebelumnya 121 · ↑+17", comparisonText(state.comparison, strings))
        assertEquals(
            "Sebelumnya 138 · ↓-17",
            comparisonText(compareWithLast(v16PreviousResult, v16CurrentResult), strings),
        )
        assertNull(comparisonText(null, strings))
        assertFalse(comparisonText(state.comparison, strings).orEmpty().isEmpty())
    }

    @Test
    fun 没有试卷标题时只显示报告() {
        val state = v16ReportState(paper = null)

        assertEquals("Laporan", reportTitle(state, strings))
    }

    @Test
    fun 交卷日期在没有上次成绩时显示() {
        val text = assertNotNull(takenAtText(v16CurrentResult, strings))

        assertTrue(text.startsWith("Selesai "), text)
        assertNull(takenAtText(v16CurrentResult.copy(atMs = 0L), strings))
    }

    @Test
    fun 有成绩时整页状态包含分项_比较_薄弱考点与练习播放id() {
        val state = v16ReportState()

        assertTrue(state.loaded)
        assertTrue(state.found)
        assertEquals(3, state.parts.size)
        assertEquals(17, assertNotNull(state.comparison).delta)
        assertEquals(v16WeakPointIds, state.weakPoints.map { it.pointId })
        assertEquals("量词", pointLabel(state.weakPoints[0].point, state.weakPoints[0].pointId, Langs.ZH))
        assertEquals(
            "v2:items:weak|it-mock-01,it-mock-03,it-mock-04",
            assertNotNull(state.weakPlayId),
        )
        assertEquals(testCourse.id, state.courseId)
    }

    @Test
    fun 没有成绩时显示空态() {
        val state = v16ReportState(current = null, previous = null)

        assertTrue(state.loaded)
        assertFalse(state.found)
        assertEquals(0, state.parts.size)
        assertNull(state.weakPlayId)
    }

    @Test
    fun 模型从成绩历史与仓库汇总报告() = runTest {
        val history = FakePaperHistory(listOf(v16CurrentResult, v16PreviousResult))
        val state = PaperReportModel(v16ReportRepositories(), history).load(v16CurrentResult.paperId)

        assertTrue(state.found)
        assertEquals(138.0, assertNotNull(state.result).total)
        assertEquals(17, assertNotNull(state.comparison).delta)
        assertEquals(3, state.weakPoints.size)
        assertNotNull(state.weakPlayId)
    }

    @Test
    fun 模型在没有成绩时为空态() = runTest {
        val state = PaperReportModel(v16ReportRepositories(), FakePaperHistory(emptyList())).load("mock-hsk3-1")

        assertTrue(state.loaded)
        assertFalse(state.found)
    }

    @Test
    fun 只有最近两次成绩参与比较() = runTest {
        val older = v16PreviousResult.copy(total = 90.0, atMs = v16PreviousResult.atMs - 1_000)
        val history = FakePaperHistory(listOf(v16CurrentResult, v16PreviousResult, older))
        val state = PaperReportModel(v16ReportRepositories(), history).load(v16CurrentResult.paperId)

        assertEquals(17, assertNotNull(state.comparison).delta)
    }

    @Test
    fun 上次成绩相同时方向持平() {
        val same = v16PreviousResult.copy(total = v16CurrentResult.total)

        assertEquals(ScoreTrend.Same, assertNotNull(compareWithLast(v16CurrentResult, same)).trend)
    }
}
