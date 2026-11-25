package com.echinese.feature.practice.today

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * V-13 练习首页：到期数 / 错题数、题 id 选择、知识库掌握数、收藏数、今天卡汇总，
 * 以及仓库数据汇总成 UiState。仓库用 [practiceHomeRepositories] 的假数据，不联网。
 */
class PracticeHomeModelTest {
    @Test
    fun 文案三语一致() {
        assertTrue(PracticeHomeStrings.problems().isEmpty(), PracticeHomeStrings.problems().toString())
    }

    @Test
    fun 到期数只数到期时间不晚于现在() {
        val states = mapOf(
            "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.2, due = TEST_NOW - 1_000),
            // 正好到期算到期。
            "W-2" to KnowledgeState(pointId = "W-2", mastery = 0.2, due = TEST_NOW),
            "W-3" to KnowledgeState(pointId = "W-3", mastery = 0.2, due = TEST_NOW + 1_000),
            "W-4" to KnowledgeState(pointId = "W-4", mastery = 0.2, due = null),
        )

        assertEquals(listOf("W-1", "W-2"), dueStates(states, TEST_NOW).map { it.pointId })
    }

    @Test
    fun 到期考点按到期时间从早到晚() {
        val states = mapOf(
            "G-2" to KnowledgeState(pointId = "G-2", due = 300),
            "W-1" to KnowledgeState(pointId = "W-1", due = 100),
            "W-2" to KnowledgeState(pointId = "W-2", due = 200),
        )

        assertEquals(listOf("W-1", "W-2", "G-2"), dueStates(states, TEST_NOW).map { it.pointId })
    }

    @Test
    fun 错题数只数有最近错题且掌握度低于八成() {
        val states = mapOf(
            "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.5, lastWrongItemId = "Q-1"),
            "W-2" to KnowledgeState(pointId = "W-2", mastery = 0.79, lastWrongItemId = "Q-2"),
            // 已经达到掌握线（0.8）不算错题。
            "W-3" to KnowledgeState(pointId = "W-3", mastery = 0.8, lastWrongItemId = "Q-3"),
            // 没有最近错题不算。
            "W-4" to KnowledgeState(pointId = "W-4", mastery = 0.2),
        )

        assertEquals(listOf("W-1", "W-2"), wrongStates(states).map { it.pointId })
    }

    @Test
    fun 到期题优先取最近答错的题再按课程内容找题() {
        val states = listOf(
            KnowledgeState(pointId = "W-1", due = 100, lastWrongItemId = "Q-last"),
            KnowledgeState(pointId = "G-1", due = 200),
            KnowledgeState(pointId = "W-2", due = 300),
        )

        assertEquals(
            listOf("Q-last", "Q-grammar", "Q-word"),
            dueItems(states, mapOf("G-1" to "Q-grammar", "W-2" to "Q-word")),
        )
    }

    @Test
    fun 到期题找不到题时跳过() {
        val states = listOf(KnowledgeState(pointId = "W-9", due = 100))

        assertTrue(dueItems(states, emptyMap()).isEmpty())
    }

    @Test
    fun 到期题最多十题且不重复() {
        val states = List(12) { index -> KnowledgeState(pointId = "W-$index", due = index.toLong(), lastWrongItemId = "Q-$index") } +
            // 同一道题出现两次只保留一次。
            listOf(KnowledgeState(pointId = "W-x", due = 50, lastWrongItemId = "Q-0"))

        val items = dueItems(states)

        assertEquals(MAX_REVIEW_ITEMS, items.size)
        assertEquals(items.distinct(), items)
        assertEquals("Q-0", items.first())
    }

    @Test
    fun 错题取每个考点的最近错题最多十题() {
        val states = List(12) { index -> KnowledgeState(pointId = "W-$index", lastWrongItemId = "Q-$index") } +
            KnowledgeState(pointId = "W-x", lastWrongItemId = "Q-3")

        val items = wrongItems(states)

        assertEquals(MAX_REVIEW_ITEMS, items.size)
        assertEquals(items.distinct(), items)
    }

    @Test
    fun 分类明细按词字语法顺序() {
        val states = listOf(
            KnowledgeState(pointId = "G-1"),
            KnowledgeState(pointId = "C-1"),
            KnowledgeState(pointId = "W-1"),
            KnowledgeState(pointId = "W-2"),
        )

        assertEquals(
            listOf(KindCountUi("word", 2), KindCountUi("char", 1), KindCountUi("grammar", 1)),
            kindBreakdown(states),
        )
        assertEquals(emptyList(), kindBreakdown(emptyList()))
    }

    @Test
    fun 知识库掌握数只数已掌握的考点() {
        val points = wordPoints(3)
        val states = mapOf(
            "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.9),
            "W-2" to KnowledgeState(pointId = "W-2", mastery = 0.5),
            // 标记「已熟悉」也算掌握。
            "W-3" to KnowledgeState(pointId = "W-3", mastery = 0.2, familiar = true),
        )

        val row = knowledgeRow("word", points, states)

        assertEquals(2, row.mastered)
        assertEquals(3, row.total)
        assertEquals(0.6666f, row.fraction, 0.001f)
        assertEquals(67, row.percent)
    }

    @Test
    fun 知识库没有考点时进度为零() {
        val row = knowledgeRow("word", emptyList(), emptyMap())

        assertEquals(0, row.mastered)
        assertEquals(0, row.total)
        assertEquals(0f, row.fraction)
        assertEquals(0, row.percent)
    }

    @Test
    fun 今天卡汇总各段题数() {
        val today = todaySummary(testPlan())

        assertEquals(12, today.minutes)
        assertEquals(6, today.reviewCount)
        assertEquals(1, today.lessonSections)
        assertEquals(3, today.drillCount)
        assertFalse(today.done)
        assertTrue(todaySummary(emptyPlan).done)
    }

    @Test
    fun 整页状态汇总仓库数据() {
        val repos = practiceHomeRepositories(
            plan = testPlan(),
            states = mapOf(
                "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.2, due = TEST_NOW - 1_000),
                "W-2" to KnowledgeState(pointId = "W-2", mastery = 0.4, lastWrongItemId = "Q-wrong"),
                "W-3" to KnowledgeState(pointId = "W-3", mastery = 0.9),
            ),
            favorites = setOf("W-1", "W-2", "C-1"),
            words = wordPoints(10),
            chars = charPoints(4),
            grammar = grammarPoints(2),
            lessons = mapOf("L-3-01" to testLesson("L-3-01", listOf(testItem("Q-due", "W-1")))),
        )

        runTest {
            val state = PracticeHomeModel(repos, FakeClock(TEST_NOW), JAKARTA).state.first()

            assertTrue(state.loaded)
            assertFalse(state.goalMissing)
            assertEquals(3, state.level)
            assertEquals("hsk3", state.courseId)
            assertEquals(1, state.due.count)
            assertEquals(listOf("Q-due"), state.due.itemIds)
            assertEquals(1, state.wrong.count)
            assertEquals(listOf("Q-wrong"), state.wrong.itemIds)
            assertEquals(listOf(1, 0, 0), state.knowledge.map { it.mastered })
            assertEquals(listOf(10, 4, 2), state.knowledge.map { it.total })
            assertEquals(3, state.favorites)
            assertEquals(12, state.today.minutes)
        }
    }

    @Test
    fun 没有目标时显示引导卡() = runTest {
        val state = PracticeHomeModel(practiceHomeRepositories(goal = null), FakeClock(TEST_NOW), JAKARTA)
            .state
            .first()

        assertTrue(state.loaded)
        assertTrue(state.goalMissing)
        assertEquals("", state.courseId)
    }

    @Test
    fun 没有课程时不播放() = runTest {
        val state = PracticeHomeModel(
            practiceHomeRepositories(course = null),
            FakeClock(TEST_NOW),
            JAKARTA,
        ).state.first()

        assertEquals("", state.courseId)
        assertFalse(state.due.enabled)
    }

    @Test
    fun 分类明细文案带类别与数量() {
        val strings = Strings(Langs.ZH, listOf(PracticeHomeStrings))

        assertEquals("暂无", breakdownText(PracticeEntryUi(count = 0), strings))
        assertEquals(
            "词 2 · 语法 1",
            breakdownText(
                PracticeEntryUi(
                    count = 3,
                    breakdown = listOf(KindCountUi("word", 2), KindCountUi("grammar", 1)),
                ),
                strings,
            ),
        )
    }

    @Test
    fun 今天卡文案只列有内容的段() {
        val strings = Strings(Langs.ZH, listOf(PracticeHomeStrings))

        assertEquals(
            "复习 6 · 新内容 1 段 · 提分练习 3",
            todaySummaryText(todaySummary(testPlan()), strings),
        )
        assertEquals(
            "复习 2",
            todaySummaryText(TodaySummaryUi(minutes = 1, reviewCount = 2), strings),
        )
    }
}
