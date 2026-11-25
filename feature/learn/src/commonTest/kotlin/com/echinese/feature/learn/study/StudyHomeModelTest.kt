package com.echinese.feature.learn.study

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayReason
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-10 首页状态计算：还差分数、本周增量、当前课选择、5 段环节，以及仓库数据汇总成 UiState。
 * 仓库用 [studyRepositories] 的假数据，不联网。
 */
class StudyHomeModelTest {
    @Test
    fun 文案三语一致() {
        assertTrue(StudyStrings.problems().isEmpty(), StudyStrings.problems().toString())
    }

    @Test
    fun 还差分数按及格线减总分向上取整() {
        assertEquals(38, scoreGap(testScore(142.0, "2026-11-25")))
        // 179.4 还差 1 分，不能显示成 0 分。
        assertEquals(1, scoreGap(testScore(179.4, "2026-11-25")))
    }

    @Test
    fun 已过线时还差零分() {
        assertEquals(0, scoreGap(testScore(200.0, "2026-11-25")))
    }

    @Test
    fun 没有及格线时没有还差分数() {
        assertNull(scoreGap(testScore(142.0, "2026-11-25", passLine = null)))
        assertNull(scoreGap(null))
    }

    @Test
    fun 本周增量是当前分数减周初快照() {
        assertEquals(11, weeklyGain(testScore(142.0, "2026-11-25"), testScore(131.0, "2026-11-23")))
        assertEquals(-4, weeklyGain(testScore(140.0, "2026-11-25"), testScore(144.0, "2026-11-23")))
    }

    @Test
    fun 本周没有周初快照时不显示增量() {
        assertNull(weeklyGain(testScore(142.0, "2026-11-25"), null))
        assertNull(weeklyGain(null, testScore(131.0, "2026-11-23")))
    }

    @Test
    fun 本周基线优先用周一前一天的快照() {
        val history = listOf(
            testScore(120.0, "2026-11-22"),
            testScore(131.0, "2026-11-23"),
            testScore(142.0, "2026-11-25"),
        )
        assertEquals(testScore(120.0, "2026-11-22"), weekBaseline(history, LocalDate(2026, 11, 23)))
    }

    @Test
    fun 没有前一天快照时本周基线退回周一() {
        val history = listOf(
            testScore(131.0, "2026-11-23"),
            testScore(142.0, "2026-11-25"),
        )
        assertEquals(testScore(131.0, "2026-11-23"), weekBaseline(history, LocalDate(2026, 11, 23)))
        // 本周之前也没有快照时不显示增量。
        assertNull(weekBaseline(history, LocalDate(2026, 11, 30)))
    }

    @Test
    fun 分数进度条收敛在零到一之间() {
        assertEquals(0.4733f, scoreFraction(testScore(142.0, "2026-11-25")), 0.0001f)
        assertEquals(1f, scoreFraction(testScore(400.0, "2026-11-25")))
        assertEquals(0f, scoreFraction(testScore(10.0, "2026-11-25", totalMax = 0.0)))
        assertEquals(0.6f, passFraction(testScore(142.0, "2026-11-25")))
        assertNull(passFraction(testScore(142.0, "2026-11-25", passLine = null)))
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
    fun 首页状态汇总目标分数今天与当前课() = runTest {
        val model = StudyHomeModel(studyRepositories(), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertEquals(3, state.goal?.level)
        assertEquals(15, state.goal?.dailyMinutes)
        assertEquals(111, state.examDaysLeft)
        assertEquals(6, state.streakDays)
        assertEquals(11, state.weekGain)
        assertEquals(142.0, state.score?.total)
        assertEquals("L-3-04", state.currentLesson?.lessonId)
        assertEquals("Makan", state.currentLesson?.unitTitle?.get(Langs.ID))
        assertEquals("U-3-2", state.unit?.unitId)
        assertEquals(3, state.today.parts.size)
        assertEquals(4, state.today.parts[1].lessonOrder)
        assertEquals("Mendengarkan", state.today.parts[2].qtypeName?.get(Langs.ID))
        assertEquals(listOf(4, 5, 6), state.unit?.lessons?.map { it.order })
        assertEquals(
            listOf(LessonStatus.IN_PROGRESS, LessonStatus.AVAILABLE, LessonStatus.AVAILABLE),
            state.unit?.lessons?.map { it.state },
        )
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
    fun 没有周初快照时首页不显示本周增量() = runTest {
        val model = StudyHomeModel(studyRepositories(history = emptyList()), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertNull(state.weekGain)
        assertEquals(142.0, state.score?.total)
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
