package com.echinese.feature.exam.prep

import com.echinese.core.data.api.PaperRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.data.content.v2.CachedCourseRepositoryV2
import com.echinese.core.data.content.v2.CachedSyllabusRepository
import com.echinese.core.data.content.v2.MockContentApiV2
import com.echinese.core.data.mock.v2.MockSpeechRepository
import com.echinese.core.data.study.LocalStudyRepository
import com.echinese.core.data.study.MemoryStudyStore
import com.echinese.core.data.study.PaperHistory
import com.echinese.core.data.study.V2PaperBridge
import com.echinese.core.model.Langs
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.v2.Skill
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.ExamState
import com.echinese.engine.step.api.StepCatalog
import com.echinese.feature.exam.run.submitPaperToV2
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-16：拿演示内容（core:data 的 MockContentApiV2，HSK 3）跑一遍分项练习与 v2 试卷桥接。
 *
 * 单元测试里的假数据覆盖边界；这里验证真实演示 JSON 的卷 id、题型 id 与题能对上，
 * 避免「界面写好了但演示内容点不动」。
 */
class V16DemoContentTest {

    private fun demoRepositories(): RepositoriesV2 {
        val api = MockContentApiV2()
        val syllabus = CachedSyllabusRepository(api)
        val courses = CachedCourseRepositoryV2(api)
        val study = LocalStudyRepository(MemoryStudyStore(), courses, syllabus)
        return RepositoriesV2(syllabus = syllabus, courses = courses, study = study, speech = MockSpeechRepository())
    }

    @Test
    fun 演示内容的分项练习每个部分都有可练的卷与题() = runTest {
        val state = DrillsModel(demoRepositories()).load(3)

        assertTrue(state.loaded)
        assertEquals(listOf(Skill.LISTENING, Skill.READING, Skill.WRITING), state.parts.map { it.part })
        state.parts.forEach { part ->
            assertNotNull(part.paperId, "部分 ${part.part} 没有分项卷")
            assertTrue(part.wholeSetEnabled)
            assertTrue(part.qtypes.any { it.enabled }, "部分 ${part.part} 的题型都没有可练的题")
        }
        // 演示内容每个部分一套卷：听力 5 题、阅读 5 题、书写 5 题（部分题没有题型标记，只练有标记的）。
        assertEquals(listOf(2, 5, 5), state.parts.map { part -> part.qtypes.sumOf { it.itemCount } })
    }

    @Test
    fun 演示内容的分项卷能转换成考试引擎的v1试卷() = runTest {
        val bridge = V2PaperBridge(UnusedPaperDelegate, demoRepositories())

        val paper = bridge.paper("section-Q-3-reading")

        assertTrue(bridge.isV2Paper("section-Q-3-reading"))
        assertEquals("HSK 3", paper.level)
        assertEquals("section", paper.kind)
        assertEquals(1, paper.sections.size)
        assertEquals("阅读", paper.sections[0].title[Langs.ZH])
        val items = paper.sections[0].groups.flatMap { it.items }
        assertEquals(5, items.size)
        assertTrue(items.all { it.itemId == it.id && it.knowledge.isNotEmpty() })
        assertEquals(300, paper.scoring.totalMax)
    }

    @Test
    fun 演示的模考卷三个部分都在且按试卷列表时长整卷计时() = runTest {
        val bridge = V2PaperBridge(UnusedPaperDelegate, demoRepositories())

        val paper = bridge.paper("mock-hsk3-1")

        assertEquals(listOf(Skill.LISTENING, Skill.READING, Skill.WRITING), paper.sections.map { it.title[Langs.EN].lowercase() })
        assertEquals(20, paper.sections.sumOf { section -> section.groups.sumOf { it.items.size } })
        // 演示 JSON 的分部没有时长：用试卷列表的整卷时长（30 分钟）计时。
        assertEquals("paper_total", paper.timing)
        assertEquals(1800, paper.durationSec)
        assertEquals("section_locked", paper.navigation)
    }

    @Test
    fun 交卷写v2成绩后报告能读到这次与上次() = runTest {
        val repos = demoRepositories()
        val bridge = V2PaperBridge(UnusedPaperDelegate, repos)
        val paper = bridge.paper("section-Q-3-reading")
        val catalog = StepCatalog(listOf(FakeChoicePlugin), emptyList(), emptyList())
        val choiceIds = paper.sections[0].groups.flatMap { it.items }
            .filter { it.type == FakeChoicePlugin.type }
            .map { it.id }
        assertEquals(3, choiceIds.size)

        fun state(atMs: Long): ExamState = ExamState(
            paperId = paper.id,
            practice = true,
            position = Position(0, 0, 0),
            responses = choiceIds.associateWith { "a" },
            timer = TimerState(remainingSec = emptyMap(), activeKey = "untimed"),
            finished = true,
            startedAtMs = atMs - 1_000,
            finishedAtMs = atMs,
        )

        fun result(correctCount: Int): ExamResult = ExamResult(
            paperId = paper.id,
            total = correctCount,
            totalMax = paper.scoring.totalMax,
            passed = null,
            sections = emptyList(),
            items = choiceIds.mapIndexed { index, id ->
                id to ScoreResult.Graded(score = if (index < correctCount) 1.0 else 0.0, max = 1.0)
            }.toMap(),
            pendingItemIds = emptyList(),
            durationSec = 1,
        )

        // 第一次 3 题全对（分项卷只有阅读一个部分，满分 300）；第二次 2 对 1 错。
        assertTrue(submitPaperToV2(repos, paper, result(3), state(10_000), catalog))
        assertTrue(submitPaperToV2(repos, paper, result(2), state(20_000), catalog))

        val report = PaperReportModel(repos, repos.study as PaperHistory).load(paper.id)

        assertTrue(report.found)
        assertEquals(200.0, assertNotNull(report.result).total, 0.001)
        assertEquals(300.0, assertNotNull(report.comparison).previous, 0.001)
        assertEquals(-100, report.comparison.delta)
        assertNotNull(report.weakPlayId)
        assertTrue(report.weakPoints.isNotEmpty())
    }

    @Test
    fun v1卷不会被标记成v2() = runTest {
        val bridge = V2PaperBridge(UnusedPaperDelegate, demoRepositories())

        bridge.paper("pp-hsk4-m1")

        assertFalse(bridge.isV2Paper("pp-hsk4-m1"))
    }
}

/** v1 试卷的兜底仓库：演示内容都走 v2，只有 v1 卷 id 会落到这里。 */
private object UnusedPaperDelegate : PaperRepository {
    override fun papers(subjectId: String, level: String?): Flow<List<PaperSummary>> = flowOf(emptyList())

    override suspend fun paper(paperId: String): Paper = Paper(
        id = paperId,
        subjectId = "hsk",
        level = "HSK 4",
        kind = "mock",
        title = testTitle("模考 1", "Mock test 1", "Simulasi 1"),
    )

    override suspend fun recordResult(paperId: String, score: Int, passed: Boolean) = Unit

    override fun predictedScore(level: String): Flow<Int?> = flowOf(null)

    override suspend fun placementPaper(): Paper = error("not used")

    override suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome =
        PlacementOutcome(level = "HSK 3", courseId = "hsk3")
}
