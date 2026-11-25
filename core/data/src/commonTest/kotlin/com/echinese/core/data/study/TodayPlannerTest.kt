package com.echinese.core.data.study

import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.Item
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V-04：今日计划三段（复习 / 下一课环节 / 提分练习）的有无、题数与分钟数。 */
class TodayPlannerTest {

    private val now = 1_000_000_000_000L
    private val date = "2026-11-21"
    private val goal = Goal(level = 3, dailyMinutes = 10)
    private val outline = testOutline(TEST_COURSE_ID, listOf("L-3-01", "L-3-02"))
    private val lessons = mapOf(
        "L-3-01" to testLesson(
            "L-3-01",
            listOf(testItem("it-w1", "W-1", "Q-3-reading"), testItem("it-g1", "G-1", "Q-3-writing")),
        ),
    )
    private val sectionItems: List<Item> = listOf(
        sectionPaper("listening", "Q-3-listening"),
        sectionPaper("reading", "Q-3-reading"),
        sectionPaper("writing", "Q-3-writing"),
    ).flatMap { it.items() }

    private val estimate = computeScoreEstimate(
        level = testLevel(),
        points = testPoints(),
        states = emptyMap(),
        attempts = emptyList(),
        qtypeOfItem = emptyMap(),
        at = date,
    )

    private fun input(
        states: Map<String, KnowledgeState> = emptyMap(),
        progress: Map<String, LessonProgress> = emptyMap(),
        currentGoal: Goal? = goal,
        items: List<Item> = sectionItems,
        withEstimate: Boolean = true,
    ): TodayPlanInput = TodayPlanInput(
        date = date,
        goal = currentGoal,
        outline = outline,
        lessons = lessons,
        progress = progress,
        states = states,
        estimate = if (withEstimate) estimate else null,
        sectionItems = items,
        nowMs = now,
    )

    @Test
    fun 三段齐全_题数与分钟数按规则() {
        val due = KnowledgeState(
            pointId = "W-1",
            mastery = 0.5,
            due = now - 1_000,
            lastReview = now - 8 * 24 * 60 * 60 * 1_000L,
            state = "review",
        )
        val wrong = KnowledgeState(
            pointId = "G-1",
            mastery = 0.1,
            due = now + 100_000,
            lastWrongItemId = "it-g1",
            lastReview = now - 500,
            state = "learning",
        )

        val plan = buildTodayPlan(input(states = mapOf("W-1" to due, "G-1" to wrong)))

        assertEquals(date, plan.date)
        assertEquals(listOf(TodayKind.REVIEW, TodayKind.LESSON_SECTION, TodayKind.DRILL), plan.parts.map { it.kind })
        val review = plan.parts[0]
        assertEquals(listOf("it-w1", "it-g1"), review.itemIds)
        assertEquals(TodayReason.DUE, review.reason)
        val lesson = plan.parts[1]
        assertEquals("L-3-01", lesson.lessonId)
        assertEquals(SectionKind.DIALOGUE, lesson.sectionKind)
        assertEquals(TodayReason.NEXT_LESSON, lesson.reason)
        val drill = plan.parts[2]
        assertEquals(3, drill.itemIds.size)
        assertEquals(TodayReason.WEAK_QTYPE, drill.reason)
        // 2 道复习 + 3 道练习 = 2.5 分钟，加对话环节 4 分钟 → 6.5 → 7。
        assertEquals(7, plan.minutes)
        assertEquals(estimate.suggestion?.expectedGain, plan.expectedGain)
        // 标题三语都不为空。
        listOf(review, lesson, drill).forEach { part ->
            listOf("id", "en", "zh").forEach { lang -> assertTrue(part.title[lang].isNotBlank()) }
        }
    }

    @Test
    fun 没有到期和错题时不出复习段_没有建议时不出练习段() {
        val plan = buildTodayPlan(input(withEstimate = false))

        assertEquals(listOf(TodayKind.LESSON_SECTION), plan.parts.map { it.kind })
        // 只有对话环节的 4 分钟。
        assertEquals(4, plan.minutes)
        assertEquals(0.0, plan.expectedGain)
    }

    @Test
    fun 复习最多dailyMinutes除以2题_只有错题时原因为wrong() {
        val wrongStates = (1..4).associate { index ->
            "G-$index" to KnowledgeState(
                pointId = "G-$index",
                mastery = 0.1,
                due = now + 100_000,
                lastWrongItemId = "wrong-$index",
                lastReview = now - index,
                state = "learning",
            )
        }
        val plan = buildTodayPlan(input(states = wrongStates, currentGoal = goal.copy(dailyMinutes = 5)))

        val review = assertNotNull(plan.parts.firstOrNull { it.kind == TodayKind.REVIEW })
        assertEquals(2, review.itemIds.size)
        assertEquals(TodayReason.WRONG, review.reason)
    }

    @Test
    fun 到期的课和环节跳过_从startLessonId开始() {
        val progress = mapOf(
            "L-3-01" to LessonProgress(lessonId = "L-3-01", state = LessonStatus.DONE),
            "L-3-02" to LessonProgress(
                lessonId = "L-3-02",
                sectionsDone = listOf(SectionKind.DIALOGUE, SectionKind.WORDS),
                state = LessonStatus.IN_PROGRESS,
            ),
        )
        val plan = buildTodayPlan(
            input(
                progress = progress,
                currentGoal = goal.copy(startLessonId = "L-3-02"),
                withEstimate = false,
            ),
        )

        val lesson = assertNotNull(plan.parts.firstOrNull { it.kind == TodayKind.LESSON_SECTION })
        assertEquals("L-3-02", lesson.lessonId)
        assertEquals(SectionKind.GRAMMAR, lesson.sectionKind)
        assertEquals(4, plan.minutes)
    }

    @Test
    fun 全部课完成后没有环节段() {
        val progress = mapOf(
            "L-3-01" to LessonProgress(lessonId = "L-3-01", state = LessonStatus.DONE),
            "L-3-02" to LessonProgress(lessonId = "L-3-02", state = LessonStatus.DONE),
        )
        val plan = buildTodayPlan(input(progress = progress, withEstimate = false))

        assertTrue(plan.parts.isEmpty())
        assertEquals(0, plan.minutes)
        assertNull(plan.parts.firstOrNull { it.kind == TodayKind.LESSON_SECTION })
    }

    @Test
    fun 分项卷里不足3题时练习段用实际题数() {
        val onlyTwo = sectionPaper("listening", "Q-3-listening", itemCount = 2).items()
        val plan = buildTodayPlan(input(items = onlyTwo))

        val drill = assertNotNull(plan.parts.firstOrNull { it.kind == TodayKind.DRILL })
        assertEquals(2, drill.itemIds.size)
    }

    private fun PaperContent.items(): List<Item> = parts.flatMap { part -> part.groups.flatMap { it.items } }
}
