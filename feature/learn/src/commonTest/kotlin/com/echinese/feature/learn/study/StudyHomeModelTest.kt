package com.echinese.feature.learn.study

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayReason
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-10 / RV-04 首页状态计算：当前课、5 段环节、课行环节图标、今日第三段过滤，以及仓库数据汇总成 UiState。
 * 仓库用 [studyRepositories] 的假数据，不联网。
 */
class StudyHomeModelTest {
    @Test
    fun 文案三语一致() {
        assertTrue(StudyStrings.problems().isEmpty(), StudyStrings.problems().toString())
    }

    @Test
    fun 当前课是第一个没完成的课() {
        val progress = testProgress.associateBy { it.lessonId }
        val lesson = firstUnfinishedLesson(testOutline, progress)
        assertEquals("L-3-04", lesson?.id)
        assertEquals("U-3-2", currentUnit(testOutline, lesson)?.id)
    }

    @Test
    fun 当前课从定级起点开始找() {
        assertEquals("L-3-07", firstUnfinishedLesson(testOutline, emptyMap(), startLessonId = "L-3-07")?.id)
        // 起点找不到时从第一课开始。
        assertEquals("L-3-01", firstUnfinishedLesson(testOutline, emptyMap(), startLessonId = "L-x")?.id)
    }

    @Test
    fun 全部完成时当前单元是最后一个单元() {
        val allDone = testOutline.units
            .flatMap { it.lessons }
            .map { doneLesson(it.id) }
            .associateBy { it.lessonId }
        assertNull(firstUnfinishedLesson(testOutline, allDone))
        assertEquals("U-3-3", currentUnit(testOutline, null)?.id)
    }

    @Test
    fun 五段环节按完成进行中未做区分() {
        val segments = sectionSegments(testProgress.last())
        assertEquals(
            listOf(
                SectionSegmentState.Done,
                SectionSegmentState.Done,
                SectionSegmentState.Current,
                SectionSegmentState.Todo,
                SectionSegmentState.Todo,
            ),
            segments.map { it.state },
        )
        assertEquals(SectionKind.ALL, segments.map { it.kind })
    }

    @Test
    fun 没开始过的课第一段是进行中() {
        val segments = sectionSegments(null)
        assertEquals(SectionSegmentState.Current, segments.first().state)
        assertTrue(segments.drop(1).all { it.state == SectionSegmentState.Todo })
    }

    @Test
    fun 考试倒计时按设备时区算日历日() {
        val now = 1_795_600_000_000
        assertEquals(111, examDaysLeft("2027-03-16", now, JAKARTA))
        assertEquals(0, examDaysLeft("2026-11-25", now, JAKARTA))
        assertNull(examDaysLeft(null, now, JAKARTA))
        assertNull(examDaysLeft("not-a-date", now, JAKARTA))
    }

    @Test
    fun 课行环节图标按大纲顺序并标出已完成() {
        val lesson = testOutline.units[1].lessons.first()
        val sections = lessonSections(lesson, testProgress.last())
        assertEquals(SectionKind.ALL, sections.map { it.kind })
        assertEquals(listOf(true, true, false, false, false), sections.map { it.done })
        // 整课完成时 5 段全部实心。
        assertTrue(lessonSections(lesson, doneLesson(lesson.id)).all { it.done })
        // 没开始过的课全部是线稿。
        assertTrue(lessonSections(lesson, null).none { it.done })
        // 大纲没写环节（旧内容）时退回 5 个固定环节。
        assertEquals(5, lessonSections(lesson.copy(sections = emptyList()), null).size)
    }

    @Test
    fun 今日第三段只在考级目的且考期八周内出现() {
        assertTrue(showExamDrill(emptyList(), 0))
        assertTrue(showExamDrill(listOf(Purpose.EXAM), 56))
        assertFalse(showExamDrill(listOf(Purpose.EXAM), 57))
        assertFalse(showExamDrill(listOf(Purpose.EXAM), null))
        assertFalse(showExamDrill(listOf(Purpose.WORK), 10))
        assertFalse(showExamDrill(listOf(Purpose.HERITAGE), 10))
        // 多选时以第一个为准：第一个不是考级就不显示。
        assertFalse(showExamDrill(listOf(Purpose.WORK, Purpose.EXAM), 10))
        // 考试已过也不显示。
        assertFalse(showExamDrill(listOf(Purpose.EXAM), -1))
    }

    @Test
    fun 首页状态汇总目标分数今天与当前课() = runTest {
        val model = StudyHomeModel(studyRepositories(), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertEquals(3, state.goal?.level)
        assertEquals(15, state.goal?.dailyMinutes)
        assertEquals(111, state.examDaysLeft)
        assertEquals(6, state.streakDays)
        assertEquals(142.0, state.score?.total)
        assertEquals("L-3-04", state.currentLesson?.lessonId)
        assertEquals("Makan", state.currentLesson?.unitTitle?.get(Langs.ID))
        assertEquals("U-3-2", state.unit?.unitId)
        // 考期 111 天（> 8 周），今天的第三段被过滤掉，只剩复习与新课。
        assertEquals(listOf(TodayKind.REVIEW, TodayKind.LESSON_SECTION), state.today.parts.map { it.kind })
        assertEquals(4, state.today.parts[1].lessonOrder)
        assertEquals(0.0, state.today.expectedGain)
        assertEquals(listOf(4, 5, 6), state.unit?.lessons?.map { it.order })
        assertEquals(
            listOf(LessonStatus.IN_PROGRESS, LessonStatus.AVAILABLE, LessonStatus.AVAILABLE),
            state.unit?.lessons?.map { it.state },
        )
        assertEquals(
            listOf(true, true, false, false, false),
            state.unit?.lessons?.first()?.sections?.map { it.done },
        )
    }

    @Test
    fun 考级目的且考期八周内时今天三段齐全() = runTest {
        val goal = testGoal.copy(purposes = listOf(Purpose.EXAM), examDate = "2026-12-20")
        val model = StudyHomeModel(studyRepositories(goal = goal), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertEquals(25, state.examDaysLeft)
        assertEquals(
            listOf(TodayKind.REVIEW, TodayKind.LESSON_SECTION, TodayKind.DRILL),
            state.today.parts.map { it.kind },
        )
        assertEquals("Mendengarkan", state.today.parts[2].qtypeName?.get(Langs.ID))
        assertEquals(3.0, state.today.expectedGain)
    }

    @Test
    fun 职场目的时今天没有题型练习段() = runTest {
        val goal = testGoal.copy(purposes = listOf(Purpose.WORK), examDate = "2026-12-20")
        val model = StudyHomeModel(studyRepositories(goal = goal), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertEquals(listOf(TodayKind.REVIEW, TodayKind.LESSON_SECTION), state.today.parts.map { it.kind })
        assertEquals(0.0, state.today.expectedGain)
    }

    @Test
    fun 没有到期与错题时单元末尾不显示复习节点() = runTest {
        val model = StudyHomeModel(
            studyRepositories(),
            FakeClock(),
            JAKARTA,
            reviewItems = FakeReviewItemSource(),
        )
        val state = model.state.first { it.loaded }
        assertEquals(0, state.unit?.reviewCount)
        assertFalse(showReviewNode(state.unit?.reviewCount ?: 0))
    }

    @Test
    fun 有到期题时单元末尾显示复习节点() = runTest {
        val reviewItems = FakeReviewItemSource(
            mapOf("due" to listOf("R-1", "R-2", "R-3")),
        )
        val model = StudyHomeModel(studyRepositories(), FakeClock(), JAKARTA, reviewItems = reviewItems)
        val state = model.state.first { it.loaded }
        assertEquals(3, state.unit?.reviewCount)
        assertTrue(showReviewNode(state.unit?.reviewCount ?: 0))
        // 只有错题（没有到期题）时也显示。
        val wrongOnly = StudyHomeModel(
            studyRepositories(),
            FakeClock(),
            JAKARTA,
            reviewItems = FakeReviewItemSource(mapOf("wrong" to listOf("W-1"))),
        )
        assertEquals(1, wrongOnly.state.first { it.loaded }.unit?.reviewCount)
    }

    @Test
    fun 到期与错题重叠时去重计数() = runTest {
        assertEquals(3, reviewNodeCount(listOf("R-1", "R-2"), listOf("R-2", "R-3")))
        // 同一道题既是到期又是错题，节点只算一次。
        val reviewItems = FakeReviewItemSource(
            mapOf(
                "due" to listOf("R-1", "R-2"),
                "wrong" to listOf("R-2", "R-3"),
            ),
        )
        val model = StudyHomeModel(studyRepositories(), FakeClock(), JAKARTA, reviewItems = reviewItems)
        assertEquals(3, model.state.first { it.loaded }.unit?.reviewCount)
    }

    @Test
    fun 复习题源失败时按空数据降级() = runTest {
        // 到期题读取失败不影响错题：错题仍然计数。
        val partial = StudyHomeModel(
            studyRepositories(),
            FakeClock(),
            JAKARTA,
            reviewItems = FakeReviewItemSource(
                ids = mapOf("wrong" to listOf("W-1")),
                failing = setOf("due"),
            ),
        )
        assertEquals(1, partial.state.first { it.loaded }.unit?.reviewCount)
        // 两个来源都失败时按 0 处理，不阻塞首页。
        val allFail = StudyHomeModel(
            studyRepositories(),
            FakeClock(),
            JAKARTA,
            reviewItems = FakeReviewItemSource(failing = setOf("due", "wrong")),
        )
        assertEquals(0, allFail.state.first { it.loaded }.unit?.reviewCount)
    }

    @Test
    fun 没有目标时进入引导状态() = runTest {
        val model = StudyHomeModel(studyRepositories(goal = null), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertNull(state.goal)
        assertEquals("", state.courseId)
        assertEquals(0, state.today.parts.size)
    }

    @Test
    fun 今日计划为空时表示今天已完成() = runTest {
        val model = StudyHomeModel(studyRepositories(plan = testTodayPlan(parts = false)), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertTrue(state.today.done)
        assertEquals(0, state.today.parts.size)
        // 今天没有计划不影响继续学习卡。
        assertEquals("L-3-04", state.currentLesson?.lessonId)
    }

    @Test
    fun 该级没有课程时标记课程缺失() = runTest {
        val model = StudyHomeModel(studyRepositories(course = null), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertTrue(state.courseMissing)
        assertEquals(3, state.goal?.level)
    }

    @Test
    fun 今日计划文案按段拼接() {
        val strings = Strings(Langs.ZH, listOf(StudyStrings))
        val plan = testTodayPlan()
        val review = TodayPartUi(
            kind = TodayKind.REVIEW,
            itemCount = 6,
            reason = TodayReason.DUE,
        )
        assertEquals("复习 6 题（到期的考点）", todayPartText(review, Langs.ZH, strings))
        val lesson = TodayPartUi(kind = TodayKind.LESSON_SECTION, lessonOrder = 4, sectionKind = SectionKind.GRAMMAR)
        assertEquals("第 4 课 · 语法", todayPartText(lesson, Langs.ZH, strings))
        val drill = TodayPartUi(
            kind = TodayKind.DRILL,
            itemCount = plan.parts.last().itemIds.size,
            qtypeName = localized("Mendengarkan", "Listening", "听力"),
        )
        assertEquals("提分练习 3 题 · 听力", todayPartText(drill, Langs.ZH, strings))
    }
}
