package com.echinese.core.data.study

import com.echinese.core.data.api.StudyRepository
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.TodayKind
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 重构 W-05：唯一容器的播放实现直接展开内容，不经过旧课程 / 试卷仓库。 */
class ContentPlayRepositoryTest {

    private val level = 3
    private val courseId = "course-hsk3"
    private val lessonId = "L-3-04"
    private val now = 1_000_000_000_000L

    private fun repo(
        lesson: CourseLesson = playLesson(),
        plan: TodayPlan = TodayPlan(date = PLAY_DATE, minutes = 0),
        papers: List<PaperContent> = listOf(quickPaper()),
        study: StudyRepository = todayStudy(plan),
    ): ContentPlayRepository {
        val courses = playCourses(
            lesson = lesson,
            outlines = mapOf(courseId to outline(lessonId)),
            summaries = listOf(CourseSummary(id = courseId, level = level)),
            papers = papers,
        )
        return ContentPlayRepository(courses, testSyllabus(points = playPoints), study, FakeClock(now))
    }

    private fun outline(lessonId: String): CourseOutline = testOutline(courseId, listOf(lessonId), unitSize = 1)

    @Test
    fun 整课按环节展开() = runTest {
        val playId = PlayIds.lesson(lessonId)
        val lesson = repo().lesson(playId)!!

        assertEquals(playId, lesson.id)
        assertEquals(
            listOf(
                "dialogue",
                "true_false",
                "word_card",
                "single_choice",
                "explain_card",
                "fill_blank",
                "multi_choice",
                "single_choice",
            ),
            lesson.steps.map { it.type },
        )
    }

    @Test
    fun 单环节只展开该环节() = runTest {
        val playId = PlayIds.lesson(lessonId, SectionKind.GRAMMAR)
        val lesson = repo().lesson(playId)!!

        assertEquals(playId, lesson.id)
        assertEquals(listOf("explain_card", "fill_blank"), lesson.steps.map { it.type })
        assertTrue(lesson.steps.all { it.section == SectionKind.GRAMMAR })
    }

    @Test
    fun 今天的计划展开三段_复习带来源标签() = runTest {
        val plan = threePartPlan(lessonId)
        val playId = PlayIds.today(PLAY_DATE)
        val lesson = repo(plan = plan).lesson(playId)!!

        assertEquals(playId, lesson.id)
        val review = lesson.steps.filter { it.tag == "review" }
        assertEquals(reviewItemIds, review.mapNotNull { it.itemId })
        assertEquals(
            listOf(TodayKind.REVIEW, TodayKind.LESSON_SECTION, TodayKind.DRILL),
            plan.parts.map { it.kind },
        )
        assertTrue(lesson.steps.any { it.itemId == drillItemIds.single() })
        assertTrue(lesson.steps.any { it.section == SectionKind.GRAMMAR })
    }

    @Test
    fun `题组按 id 顺序展开_复习来源带标签`() = runTest {
        val ids = listOf("it-review-2", "it-review-1")
        val drill = repo().lesson(PlayIds.items("drill:Q-3", ids))!!
        assertEquals(ids, drill.steps.mapNotNull { it.itemId })
        assertTrue(drill.steps.all { it.tag == null })

        val review = repo().lesson(PlayIds.items("review:due", ids))!!
        assertEquals(ids, review.steps.mapNotNull { it.itemId })
        assertTrue(review.steps.all { it.tag == "review" })
    }

    @Test
    fun 复习取题_due用到期考点_优先最近错题否则用主考点对应的题() = runTest {
        val clock = FakeClock(now)
        val courses = playCourses(
            outlines = mapOf(courseId to outline(lessonId)),
            summaries = listOf(CourseSummary(id = courseId, level = level)),
        )
        val study = LocalStudyRepository(MemoryStudyStore(), courses, testSyllabus(points = playPoints), clock, TimeZone.UTC)
        study.setGoal(Goal(level = level, dailyMinutes = 10))
        // 两天前答对 W-3：due = 一天后，已经到期；没有最近错题 → 用内容里主考点 W-3 的题。
        study.record(
            listOf(
                attempt(
                    id = "due-1",
                    pointIds = listOf("W-3"),
                    atMs = now - 2 * DAY_MS,
                    correct = true,
                    itemId = "old-item",
                ),
            ),
        )

        val play = ContentPlayRepository(courses, testSyllabus(points = playPoints), study, clock)

        assertEquals(listOf("it-3-04-06"), play.itemIds("due"))
        assertEquals(emptyList(), play.itemIds("words"))
    }

    @Test
    fun 复习取题_wrong取最近答错且未掌握的题() = runTest {
        val clock = FakeClock(now)
        val courses = playCourses(
            outlines = mapOf(courseId to outline(lessonId)),
            summaries = listOf(CourseSummary(id = courseId, level = level)),
        )
        val study = LocalStudyRepository(MemoryStudyStore(), courses, testSyllabus(points = playPoints), clock, TimeZone.UTC)
        study.setGoal(Goal(level = level, dailyMinutes = 10))
        study.record(
            listOf(
                attempt(id = "wrong-1", pointIds = listOf("W-1"), atMs = now - 2_000, correct = false, itemId = "it-3-04-01"),
                attempt(id = "wrong-2", pointIds = listOf("W-2"), atMs = now - 1_000, correct = false, itemId = "it-3-04-03"),
            ),
        )

        val play = ContentPlayRepository(courses, testSyllabus(points = playPoints), study, clock)

        // 最近答错的排前面。
        assertEquals(listOf("it-3-04-03", "it-3-04-01"), play.itemIds("wrong"))
    }

    @Test
    fun 试卷转成播放协议() = runTest {
        val paper = repo().paper("quick-hsk3")!!

        assertEquals("quick-hsk3", paper.id)
        assertEquals("HSK 3", paper.level)
        assertEquals(3, paper.sections.size)
        assertEquals("听力", paper.sections.first().title["zh"])
    }

    @Test
    fun 不认识的播放id返回null() = runTest {
        assertNull(repo().lesson("ls-u3l3"))
        assertNull(repo().lesson("v2:lesson:"))
        assertNull(repo().lesson("v2:today:"))
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
