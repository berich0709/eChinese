package com.echinese.feature.account.onboard

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.study.Coverage
import com.echinese.core.model.study.CoverageCount
import com.echinese.core.model.study.DrillQuota
import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.WeeklyPlan
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardLogicTest {
    private val jakarta = TimeZone.of("Asia/Jakarta")
    private val strings = Strings(Langs.ZH, listOf(OnboardStrings))

    private fun epoch(date: LocalDate, zone: TimeZone = jakarta): Long =
        date.atStartOfDayIn(zone).toEpochMilliseconds()

    private fun estimate(
        total: Double = 96.0,
        passLine: Double? = 180.0,
        isEstimate: Boolean = true,
    ): ScoreEstimate = ScoreEstimate(
        level = 3,
        total = total,
        totalMax = 300.0,
        passLine = passLine,
        isEstimate = isEstimate,
        parts = mapOf("reading" to 41.0, "listening" to 38.0, "writing" to 17.0),
        coverage = Coverage(words = CoverageCount(mastered = 310, total = 1000)),
    )

    // ── 还差分数（P04） ──

    @Test
    fun 还差分数是及格线减去预计分数() {
        assertEquals(84, pointsToPass(total = 96.0, passLine = 180.0))
        assertEquals(0, pointsToPass(total = 180.0, passLine = 180.0))
        assertEquals(0, pointsToPass(total = 210.0, passLine = 180.0))
        assertNull(pointsToPass(total = 96.0, passLine = null))
    }

    @Test
    fun 差距文案在官方分值未公布时带估算字样() {
        val state = planResultState(PlacementResult(estimate = estimate(), startLessonId = "L-3-01"))

        assertEquals(84, state.gap)
        val text = gapLine(state, strings).orEmpty()
        assertTrue(text.contains("84"), text)
        assertTrue(text.contains("估算"), text)
    }

    @Test
    fun 已过线显示已达及格线且不再说还差() {
        val state = planResultState(
            PlacementResult(estimate = estimate(total = 210.0), startLessonId = "L-3-01"),
        )

        assertEquals(0, state.gap)
        val text = gapLine(state, strings).orEmpty()
        assertTrue(text.contains("已达及格线"), text)
        assertFalse(text.contains("还差"), text)
    }

    @Test
    fun 官方分值公布后不再加估算字样() {
        val state = planResultState(
            PlacementResult(estimate = estimate(passLine = 180.0, isEstimate = false), startLessonId = "L-3-01"),
        )

        val text = gapLine(state, strings).orEmpty()
        assertTrue(text.contains("还差"), text)
        assertFalse(text.contains("估算"), text)
        assertTrue(passLineLine(state, strings)?.contains("180") == true)
    }

    @Test
    fun 及格线一行显示及格分数() {
        val state = planResultState(PlacementResult(estimate = estimate(), startLessonId = "L-3-01"))

        assertEquals("及格约 180", passLineLine(state, strings))
    }

    // ── 每周课数（P04） ──

    @Test
    fun 每周课数与分项练习从本周计划取() {
        val plan = WeeklyPlan(
            week = "2026-W47",
            lessonIds = listOf("L-3-01", "L-3-02", "L-3-03"),
            drills = listOf(DrillQuota(qtypeId = "Q-3-listening", count = 10)),
            projectedScoreAtExam = 195,
        )

        val ui = weekPlanUi(plan)

        assertEquals(3, ui.lessons)
        assertEquals(1, ui.drills)
        assertEquals(195, ui.projectedScore)
        assertNull(ui.requiredDailyMinutes)
        assertFalse(ui.behind)
    }

    @Test
    fun 达不到及格线的计划带上需要的每天分钟() {
        val ui = weekPlanUi(WeeklyPlan(projectedScoreAtExam = 137, requiredDailyMinutes = 20))

        assertEquals(137, ui.projectedScore)
        assertEquals(20, ui.requiredDailyMinutes)
    }

    @Test
    fun 没有本周计划时课数为零() {
        val ui = weekPlanUi(null)

        assertEquals(0, ui.lessons)
        assertEquals(0, ui.drills)
        assertNull(ui.projectedScore)
    }

    @Test
    fun 每周课数文案按有没有分项练习拼接() {
        assertEquals("每周 3 课", weekLine(WeekPlanUi(lessons = 3), strings))
        assertEquals(
            "每周 3 课 + 1 组提分练习",
            weekLine(WeekPlanUi(lessons = 3, drills = 1), strings),
        )
        assertEquals(
            "本周先把学过的复习一遍",
            weekLine(WeekPlanUi(lessons = 0), strings),
        )
    }

    // ── 达不到及格线的计划提示（P04） ──

    @Test
    fun 计划到不了及格线时给出当前分数与需要的每天分钟() {
        val state = planResultState(
            result = PlacementResult(
                estimate = estimate(),
                startLessonId = "L-3-01",
                plan = WeeklyPlan(projectedScoreAtExam = 137, requiredDailyMinutes = 20),
            ),
            dailyMinutes = 15,
        )

        val hint = state.minutesHint()
        assertEquals(15, hint?.dailyMinutes)
        assertEquals(137, hint?.projectedScore)
        assertEquals(20, hint?.requiredDailyMinutes)
        val line = planBehindLine(state, strings).orEmpty()
        assertTrue(line.contains("15"), line)
        assertTrue(line.contains("137"), line)
        assertTrue(line.contains("20"), line)
        assertEquals("改成每天 20 分钟", planChangeMinutesLabel(state, strings))
    }

    @Test
    fun 计划能达到及格线时不显示需要的每天分钟() {
        val state = planResultState(
            result = PlacementResult(
                estimate = estimate(),
                startLessonId = "L-3-01",
                plan = WeeklyPlan(projectedScoreAtExam = 195, requiredDailyMinutes = null),
            ),
            dailyMinutes = 15,
        )

        assertNull(state.minutesHint())
        assertNull(planBehindLine(state, strings))
        assertNull(planChangeMinutesLabel(state, strings))
    }

    @Test
    fun 缺少当前分钟或预计分数时不显示计划提示() {
        val noMinutes = planResultState(
            result = PlacementResult(
                estimate = estimate(),
                startLessonId = "L-3-01",
                plan = WeeklyPlan(projectedScoreAtExam = 137, requiredDailyMinutes = 20),
            ),
        )
        val noProjection = planResultState(
            result = PlacementResult(
                estimate = estimate(),
                startLessonId = "L-3-01",
                plan = WeeklyPlan(projectedScoreAtExam = null, requiredDailyMinutes = 20),
            ),
            dailyMinutes = 15,
        )

        assertNull(noMinutes.minutesHint())
        assertNull(noProjection.minutesHint())
    }

    @Test
    fun 需要的每天分钟最多显示六十() {
        val state = planResultState(
            result = PlacementResult(
                estimate = estimate(),
                startLessonId = "L-3-01",
                plan = WeeklyPlan(projectedScoreAtExam = 137, requiredDailyMinutes = 90),
            ),
            dailyMinutes = 15,
        )

        assertEquals(60, state.minutesHint()?.requiredDailyMinutes)
        assertEquals("改成每天 60 分钟", planChangeMinutesLabel(state, strings))
    }

    // ── 近期考试日（P02） ──

    @Test
    fun 近期两场考试从首考与季度排期取() {
        assertEquals(
            listOf(LocalDate(2026, 12, 13), LocalDate(2027, 3, 13)),
            upcomingExamDates(LocalDate(2026, 11, 21)),
        )
        assertEquals(
            listOf(LocalDate(2027, 3, 13), LocalDate(2027, 6, 12)),
            upcomingExamDates(LocalDate(2026, 12, 13)),
        )
        assertEquals(emptyList<LocalDate>(), upcomingExamDates(LocalDate(2026, 11, 21), count = 0))
    }

    @Test
    fun 考试日排在对应月份第二个周六() {
        assertEquals(LocalDate(2027, 3, 13), secondSaturday(2027, 3))
        assertEquals(LocalDate(2027, 6, 12), secondSaturday(2027, 6))
        assertEquals(LocalDate(2028, 3, 11), secondSaturday(2028, 3))
    }

    // ── 目标（P02） ──

    @Test
    fun 首次使用默认三级十分钟且不选日期() {
        val state = goalPlanUiState(levels = emptyList(), goal = null, nowMs = 100L, zone = jakarta)

        assertTrue(state.loaded)
        assertEquals(DEFAULT_LEVEL, state.level)
        assertEquals(DEFAULT_DAILY_MINUTES, state.dailyMinutes)
        assertNull(state.examDateMs)
        assertEquals(100L, state.nowMs)
    }

    @Test
    fun 已有目标回填等级日期与分钟() {
        val goal = Goal(level = 5, examDate = "2027-03-13", dailyMinutes = 15, startLessonId = "L-5-02")
        val state = goalPlanUiState(levels = emptyList(), goal = goal, nowMs = 0L, zone = jakarta)

        assertEquals(5, state.level)
        assertEquals(15, state.dailyMinutes)
        assertEquals(epoch(LocalDate(2027, 3, 13)), state.examDateMs)
    }

    @Test
    fun 每天分钟选项是五到六十的七档且包含六十() {
        assertEquals(listOf(5, 10, 15, 20, 30, 45, 60), DAILY_MINUTES_OPTIONS)
        assertTrue(60 in DAILY_MINUTES_OPTIONS)

        val state = goalPlanUiState(
            levels = emptyList(),
            goal = Goal(level = 3, dailyMinutes = 60),
            nowMs = 0L,
            zone = jakarta,
        )
        assertEquals(60, state.dailyMinutes)
        assertEquals(DAILY_MINUTES_OPTIONS, state.minuteOptions)
    }

    @Test
    fun 已保存的二十五分钟显示为选中项且保存仍是二十五() {
        val goal = Goal(level = 3, dailyMinutes = 25)
        val state = goalPlanUiState(levels = emptyList(), goal = goal, nowMs = 0L, zone = jakarta)

        // 25 不在快捷项里：仍保持选中，按大小补进选项，不回退成默认的 10。
        assertEquals(25, state.dailyMinutes)
        assertEquals(listOf(5, 10, 15, 20, 25, 30, 45, 60), state.minuteOptions)
        // 直接点「继续」保存：没有改动分钟时原样写回 25。
        assertEquals(25, state.toGoal(goal, jakarta).dailyMinutes)
    }

    @Test
    fun 保存目标保留已有的起点课() {
        val goal = Goal(level = 5, examDate = null, dailyMinutes = 10, startLessonId = "L-5-02")
        val state = goalPlanUiState(levels = emptyList(), goal = goal, nowMs = 0L, zone = jakarta)
            .withLevel(4)
            .withDailyMinutes(20)
            .withExamDate(LocalDate(2027, 3, 13), jakarta)

        val saved = state.toGoal(goal, jakarta)

        assertEquals(4, saved.level)
        assertEquals(20, saved.dailyMinutes)
        assertEquals("2027-03-13", saved.examDate)
        assertEquals("L-5-02", saved.startLessonId)
    }

    @Test
    fun 还不确定清掉考试日期() {
        val state = goalPlanUiState(levels = emptyList(), goal = null, nowMs = 0L, zone = jakarta)
            .withExamDate(LocalDate(2027, 3, 13), jakarta)

        assertEquals(epoch(LocalDate(2027, 3, 13)), state.examDateMs)
        assertNull(state.clearDate().examDateMs)
    }

    @Test
    fun 日期面板默认今天并能确定和清除() {
        val today = LocalDate(2026, 11, 21)
        val state = goalPlanUiState(levels = emptyList(), goal = null, nowMs = epoch(today), zone = jakarta)
            .openDateSheet(nowMs = epoch(today), zone = jakarta)

        assertEquals(today, state.dateDraft)

        val confirmed = state.confirmDate(jakarta)
        assertEquals(epoch(today), confirmed.examDateMs)
        assertNull(confirmed.dateDraft)

        assertNull(confirmed.clearDate().examDateMs)
    }

    // ── 结果页数据 ──

    @Test
    fun 结果页分项按听读写顺序排列() {
        val state = planResultState(PlacementResult(estimate = estimate(), startLessonId = "L-3-01"))

        assertEquals(listOf("listening", "reading", "writing"), state.parts.map { it.part })
        assertEquals(310, state.coverMastered)
        assertEquals(1000, state.coverTotal)
        assertTrue(state.hasResult)
    }

    @Test
    fun 起点课从课程大纲里按课找单元() {
        val outline = CourseOutline(
            id = "hsk3",
            level = 3,
            units = listOf(
                CourseUnit(
                    id = "U-3-1",
                    order = 1,
                    title = LocalizedText.of(Langs.ID to "Perkenalan diri"),
                    lessons = listOf(
                        LessonOutline(id = "L-3-01", order = 1, title = LocalizedText.of(Langs.ID to "Halo")),
                    ),
                ),
                CourseUnit(
                    id = "U-3-2",
                    order = 2,
                    title = LocalizedText.of(Langs.ID to "Makan"),
                    lessons = listOf(
                        LessonOutline(id = "L-3-04", order = 4, title = LocalizedText.of(Langs.ID to "Di restoran")),
                    ),
                ),
            ),
        )

        val found = findLesson(outline, "L-3-04")

        assertEquals("U-3-2", found?.first?.id)
        assertEquals("L-3-04", found?.second?.id)
        assertNull(findLesson(outline, "L-9-09"))
    }

    @Test
    fun 起点一行显示单元与课名() {
        val state = planResultState(
            result = PlacementResult(estimate = estimate(), startLessonId = "L-3-01"),
            courseId = "hsk3",
            unitTitle = LocalizedText.of(Langs.ID to "Perkenalan diri", Langs.ZH to "自我介绍"),
            lessonTitle = LocalizedText.of(Langs.ID to "Halo", Langs.ZH to "你好"),
        )

        assertEquals("从 自我介绍 · 你好 开始", planStartLine(state, strings))
        assertTrue(state.hasStartLesson)
    }

    @Test
    fun 没有起点课时主按钮退回开始学习() {
        val state = planResultState(
            result = PlacementResult(estimate = estimate(), startLessonId = ""),
            courseId = "hsk3",
        )

        assertFalse(state.hasStartLesson)
        assertNull(planStartLine(state, strings))
    }
}
