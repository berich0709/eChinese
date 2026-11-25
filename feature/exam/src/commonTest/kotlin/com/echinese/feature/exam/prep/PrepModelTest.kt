package com.echinese.feature.exam.prep

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.study.Coverage
import com.echinese.core.model.study.CoverageCount
import com.echinese.core.model.study.QtypeRate
import com.echinese.core.model.syllabus.Skill
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-15：考纲覆盖率、分项显示数据、题型正确率、模考副标题、提分建议与近 4 周曲线，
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
    fun 考纲覆盖三行按词语法字顺序() {
        val rows = coverageRows(
            Coverage(
                words = CoverageCount(mastered = 410, total = 1000),
                grammar = CoverageCount(mastered = 58, total = 210),
                chars = CoverageCount(mastered = 380, total = 655),
            ),
        )

        assertEquals(listOf("words", "grammar", "chars"), rows.map { it.kind })
        assertEquals(listOf(410, 58, 380), rows.map { it.mastered })
        assertEquals(listOf(1000, 210, 655), rows.map { it.total })
        assertEquals(0.41f, rows[0].fraction, 0.001f)
        assertEquals(41, rows[0].percent)
        assertEquals(0.276f, rows[1].fraction, 0.002f)
        assertEquals(0, coverageRows(null).size)
    }

    @Test
    fun 考纲覆盖没有考点时进度为零() {
        val row = coverageRows(Coverage())[0]

        assertEquals(0, row.total)
        assertEquals(0f, row.fraction)
        assertEquals(0, row.percent)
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
    fun 提分建议从分项卷按题型抽题并截到建议题数() = runTest {
        val repos = fullPrepRepositories()

        val suggestion = assertNotNull(
            resolveSuggestion(
                suggestion = testEstimate.suggestion,
                questionTypes = testQuestionTypeMap(),
                source = SuggestionSource(repos.courses),
                level = 3,
            ),
        )

        assertEquals("Q-3-writing-2", suggestion.qtypeId)
        assertEquals(10, suggestion.itemCount)
        assertEquals(10, suggestion.itemIds.size)
        assertEquals("it-sec-wri-1", suggestion.itemIds.first())
        assertEquals(6.0, suggestion.expectedGain)
        assertTrue(suggestion.enabled)
        assertNull(resolveSuggestion(null, testQuestionTypeMap(), SuggestionSource(repos.courses), 3))
    }

    @Test
    fun 提分建议题数按实际可练题数显示() = runTest {
        // 建议要 10 题，但这个题型的卷里只有 4 题：界面应显示 4 题，而不是固定 10 题。
        val writing = testSectionPapers.getValue("section-Q-3-writing")
        val shortPaper = writing.copy(
            parts = writing.parts.map { part ->
                part.copy(groups = part.groups.map { group -> group.copy(items = group.items.take(4)) })
            },
        )
        val repos = fullPrepRepositories(
            sectionPapers = testSectionPapers + ("section-Q-3-writing" to shortPaper),
        )

        val suggestion = assertNotNull(
            resolveSuggestion(
                suggestion = testEstimate.suggestion,
                questionTypes = testQuestionTypeMap(),
                source = SuggestionSource(repos.courses),
                level = 3,
            ),
        )

        assertEquals(4, suggestion.itemCount)
        assertEquals(4, suggestion.itemIds.size)
        assertTrue(suggestion.enabled)
    }

    @Test
    fun 建议的播放id用分项练习来源与题id() {
        val suggestion = SuggestionUi(
            qtypeId = "Q-3-writing-2",
            itemCount = 2,
            itemIds = listOf("it-a", "it-b"),
        )

        assertEquals(
            "v2:items:drill:Q-3-writing-2|it-a,it-b",
            suggestionPlayId("hsk3", suggestion),
        )
        assertNull(suggestionPlayId("", suggestion))
        assertNull(suggestionPlayId("hsk3", suggestion.copy(itemIds = emptyList())))
        assertNull(suggestionPlayId("hsk3", null))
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
    fun 首页汇总分数分项覆盖模考与建议() = runTest {
        val state = PrepModel(fullPrepRepositories(), FakeClock(TEST_NOW), JAKARTA).state.first()

        assertTrue(state.loaded)
        assertFalse(state.goalMissing)
        assertEquals(3, state.level)
        assertEquals(111, state.examDaysLeft)
        assertEquals(142.0, state.score?.total)
        assertEquals(listOf(52, 61, 29), state.parts.map { it.percent })
        assertEquals(listOf("words", "grammar", "chars"), state.coverage.map { it.kind })
        assertEquals(410, state.coverage.first().mastered)
        assertEquals(listOf("mock-hsk3-1", "mock-hsk3-2", "mock-hsk3-3"), state.mocks.map { it.id })
        assertEquals("hsk3", state.courseId)
        assertEquals(10, state.suggestion?.itemIds?.size)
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
    fun 详情汇总分项题型覆盖建议与近四周曲线() = runTest {
        val state = ScoreDetailModel(fullPrepRepositories(), FakeClock(TEST_NOW), JAKARTA).state.first()

        assertTrue(state.loaded)
        assertEquals(3, state.level)
        assertEquals(142.0, state.score?.total)
        assertEquals(180.0, state.score?.passLine)
        assertEquals(3, state.parts.size)
        assertEquals(6, state.parts.sumOf { it.qtypes.size })
        assertEquals(listOf("words", "grammar", "chars"), state.coverage.map { it.kind })
        assertEquals(10, state.suggestion?.itemIds?.size)
        assertTrue(state.suggestion?.enabled == true)
        assertEquals(5, state.history.size)
        assertEquals(21, state.historyDelta)
        assertEquals("hsk3", state.courseId)
    }
}
