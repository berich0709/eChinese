package com.echinese.feature.exam.quick

import com.echinese.core.data.mock.MockCourseRepository
import com.echinese.core.data.mock.MockLocalProgress
import com.echinese.core.data.mock.MockPaperRepository
import com.echinese.core.data.mock.demoRepositories
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.content.NodeState
import com.echinese.core.platform.fake.FakeClock
import com.echinese.engine.exam.api.SectionResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A-06：快速测试取题数量与分部、得分率 → 起始节点、起点写回本机进度。 */
class QuickCheckLogicTest {
    private val placement = MockPaperRepository(demo = true)

    private suspend fun allItemIds(): List<String> =
        placement.placementPaper().sections.flatMap { section -> section.groups.flatMap { group -> group.items.map { it.id } } }

    @Test
    fun 取五道题且保留分部与题组材料() = runTest {
        val source = placement.placementPaper()
        val paper = quickCheckPaper(source, 5, Random(7))

        assertEquals(5, paper.sections.sumOf { section -> section.groups.sumOf { it.items.size } })
        assertEquals("untimed", paper.timing)
        assertEquals("free", paper.navigation)
        assertNull(paper.durationSec)
        assertEquals(source.sections.map { it.id }.toSet(), paper.sections.map { it.id }.toSet())

        val sourceIds = source.sections.flatMap { section -> section.groups.flatMap { group -> group.items.map { it.id } } }.toSet()
        val pickedIds = paper.sections.flatMap { section -> section.groups.flatMap { group -> group.items.map { it.id } } }
        assertEquals(pickedIds.size, pickedIds.toSet().size)
        assertTrue(pickedIds.all { it in sourceIds })
        assertTrue(paper.sections.none { it.groups.isEmpty() })
        assertTrue(paper.sections.flatMap { it.groups }.all { it.items.isNotEmpty() })
    }

    @Test
    fun 取题按分部轮询每一部分都有() = runTest {
        val paper = quickCheckPaper(placement.placementPaper(), 3, Random(1))

        assertEquals(3, paper.sections.size)
        assertTrue(paper.sections.all { section -> section.groups.sumOf { it.items.size } == 1 })
    }

    @Test
    fun 题目不够时返回全部且零题为空卷() = runTest {
        val source = placement.placementPaper()
        val all = quickCheckPaper(source, 99, Random(2))
        assertEquals(allItemIds().size, all.sections.sumOf { section -> section.groups.sumOf { it.items.size } })

        val empty = quickCheckPaper(source, 0, Random(2))
        assertTrue(empty.sections.isEmpty())
    }

    @Test
    fun 得分率达到八成从第二单元开始否则第一课() = runTest {
        val high = placement.placementOutcome(
            "pp-placement",
            mapOf("listening" to 0.9f, "reading" to 0.8f, "writing" to 0.8f),
        )
        assertEquals("hsk1", high.courseId)
        assertEquals("u2l1", high.startNodeId)
        assertEquals(2, high.unitNo)

        val low = placement.placementOutcome(
            "pp-placement",
            mapOf("listening" to 0.2f, "reading" to 0.3f, "writing" to 0.1f),
        )
        assertEquals("hsk1", low.courseId)
        assertEquals("u1l1", low.startNodeId)
        assertEquals(1, low.unitNo)
    }

    @Test
    fun 结果写回本机进度和当前课程() = runTest {
        val repos = demoRepositories(FakeClock())
        val courses = MockCourseRepository(demo = true)
        val progress = MockLocalProgress(courses)
        val outcome = repos.papers.placementOutcome(
            "pp-placement",
            mapOf("listening" to 0.9f, "reading" to 0.9f, "writing" to 0.9f),
        )

        assertTrue(applyQuickCheckOutcome(repos.courses, repos.settings, progress, outcome))

        assertTrue(progress.hasProgress.value)
        assertEquals("hsk1", repos.settings.settings.value.currentCourseId)
        val tree = courses.tree("hsk1").first()
        assertEquals(NodeState.Done(3), tree.stateOf("u1l1"))
        assertEquals(NodeState.Available, tree.stateOf("u2l1"))
    }

    @Test
    fun 跳过时从当前课程第一课开始() = runTest {
        val repos = demoRepositories(FakeClock())
        val courses = MockCourseRepository(demo = true)
        val progress = MockLocalProgress(courses)
        val plan = assertNotNull(loadQuickCheckPlan(repos.papers, repos.courses, repos.settings, 5))

        assertEquals("hsk1", plan.courseId)
        assertEquals("u1l1", plan.firstLessonNodeId)
        assertEquals(5, plan.paper.sections.sumOf { section -> section.groups.sumOf { it.items.size } })
        assertTrue(startQuickCheckFromFirstLesson(repos.settings, progress, plan))

        assertTrue(progress.hasProgress.value)
        assertEquals("hsk1", repos.settings.settings.value.currentCourseId)
        assertEquals(NodeState.Available, courses.tree("hsk1").first().stateOf("u1l1"))
    }

    @Test
    fun 快速测试文案三语一致() {
        assertTrue(QuickCheckStrings.problems().isEmpty(), QuickCheckStrings.problems().toString())
    }

    @Test
    fun 没有课程时跳过不会写入空起点() = runTest {
        val repos = demoRepositories(FakeClock())
        val progress = MockLocalProgress(MockCourseRepository(demo = true))
        val plan = QuickCheckPlan(paper = placement.placementPaper(), courseId = "", firstLessonNodeId = null)

        assertFalse(startQuickCheckFromFirstLesson(repos.settings, progress, plan))
    }

    private fun section(id: String, score: Int, max: Int) =
        SectionResult(sectionId = id, score = score, max = max, correct = 0, count = 0)

    @Test
    fun 分部得分率按得分除以满分计算() {
        val rates = sectionScoreRates(
            listOf(
                section("listening", 42, 100),
                section("reading", 0, 100),
                section("writing", 100, 100),
            ),
        )
        assertEquals(0.42f, rates["listening"])
        assertEquals(0f, rates["reading"])
        assertEquals(1f, rates["writing"])
    }

    @Test
    fun 满分为零时得分率为零() {
        val rates = sectionScoreRates(
            listOf(
                section("zero", 30, 0),
                section("negative", 30, -10),
            ),
        )
        assertEquals(0f, rates["zero"])
        assertEquals(0f, rates["negative"])
    }

    @Test
    fun 得分率收敛在零到一之间() {
        val rates = sectionScoreRates(
            listOf(
                section("over", 120, 100),
                section("under", -5, 100),
            ),
        )
        assertEquals(1f, rates["over"])
        assertEquals(0f, rates["under"])
    }
}
