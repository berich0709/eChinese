package com.echinese.feature.account.onboard

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.mock.MockSpeechRepository
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.Coverage
import com.echinese.core.model.study.CoverageCount
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.DrillQuota
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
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
        level: Int = 3,
        parts: Map<String, Double> = mapOf("reading" to 41.0, "listening" to 38.0, "writing" to 17.0),
    ): ScoreEstimate = ScoreEstimate(
        level = level,
        total = 96.0,
        totalMax = 300.0,
        passLine = 180.0,
        isEstimate = true,
        parts = parts,
        coverage = Coverage(words = CoverageCount(mastered = 310, total = 1000)),
    )

    // ── 学习目的决定目标页问什么 ──

    @Test
    fun 只有主目的是考级时才需要设HSK目标() {
        assertTrue(Purpose.needsHskGoal(listOf(Purpose.EXAM)))
        assertTrue(Purpose.needsHskGoal(listOf(Purpose.EXAM, Purpose.WORK)))
        assertFalse(Purpose.needsHskGoal(listOf(Purpose.WORK, Purpose.EXAM)))
        assertFalse(Purpose.needsHskGoal(listOf(Purpose.WORK)))
        assertFalse(Purpose.needsHskGoal(listOf(Purpose.DAILY)))
        assertTrue(Purpose.needsHskGoal(emptyList()), "没有目的时按考级处理（老用户）")
        assertFalse(PurposeUiState(selected = listOf(Purpose.DAILY)).needsHskGoal)
        assertTrue(PurposeUiState(selected = listOf(Purpose.EXAM, Purpose.DAILY)).needsHskGoal)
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
        val goal = Goal(level = 3, purposes = listOf(Purpose.EXAM), dailyMinutes = 25)
        val state = goalPlanUiState(levels = emptyList(), goal = goal, nowMs = 0L, zone = jakarta)

        // 25 不在快捷项里：仍保持选中，按大小补进选项，不回退成默认的 10。
        assertEquals(25, state.dailyMinutes)
        assertEquals(listOf(5, 10, 15, 20, 25, 30, 45, 60), state.minuteOptions)
        // 直接点「继续」保存：没有改动分钟时原样写回 25。
        assertEquals(25, state.toGoal(goal, jakarta, listOf(Purpose.EXAM)).dailyMinutes)
    }

    @Test
    fun 保存考级目标写入选中的级别与日期并保留起点课() {
        val goal = Goal(level = 5, purposes = listOf(Purpose.EXAM), examDate = null, dailyMinutes = 10, startLessonId = "L-5-02")
        val state = goalPlanUiState(levels = emptyList(), goal = goal, nowMs = 0L, zone = jakarta)
            .withLevel(4)
            .withDailyMinutes(20)
            .withExamDate(LocalDate(2027, 3, 13), jakarta)

        val saved = state.toGoal(goal, jakarta, listOf(Purpose.EXAM, Purpose.WORK))

        assertEquals(4, saved.level)
        assertEquals(listOf(Purpose.EXAM, Purpose.WORK), saved.purposes)
        assertEquals(20, saved.dailyMinutes)
        assertEquals("2027-03-13", saved.examDate)
        assertEquals("L-5-02", saved.startLessonId)
    }

    @Test
    fun 保存非考级目标不写级别与日期只问每天分钟() {
        val existing = Goal(level = 6, purposes = listOf(Purpose.DAILY), examDate = "2027-03-13", dailyMinutes = 10)
        val state = goalPlanUiState(levels = emptyList(), goal = existing, nowMs = 0L, zone = jakarta)
            .withDailyMinutes(30)
            .withLevel(2)

        val saved = state.toGoal(existing, jakarta, listOf(Purpose.DAILY))

        assertEquals(6, saved.level, "日常生活的级别是当前水平，目标页不改")
        assertNull(saved.examDate)
        assertEquals(30, saved.dailyMinutes)
        assertEquals(listOf(Purpose.DAILY), saved.purposes)
    }

    @Test
    fun 新用户选非考级目的时级别先写初学者不写日期() {
        val state = goalPlanUiState(levels = emptyList(), goal = null, nowMs = 0L, zone = jakarta)
            .withLevel(8)

        val saved = state.toGoal(null, jakarta, listOf(Purpose.WORK))

        assertEquals(SKIPPED_PLACEMENT_LEVEL, saved.level)
        assertNull(saved.examDate)
        assertEquals(listOf(Purpose.WORK), saved.purposes)
    }

    // ── 零基础分流 ──

    @Test
    fun 选完目的后新用户先进零基础页老用户直接进目标页() {
        assertEquals(OnboardStep.Zero, stepAfterPurpose(null))
        assertEquals(OnboardStep.Zero, stepAfterPurpose(Goal(level = 3)))
        assertEquals(OnboardStep.Goal, stepAfterPurpose(Goal(level = 3, purposes = listOf(Purpose.WORK))))
        assertEquals(OnboardStep.Goal, stepAfterPurpose(Goal(level = 3, purposes = listOf("server_new"))))
    }

    @Test
    fun 零基础分流跳过定级并把级别写成一() {
        val state = goalPlanUiState(levels = emptyList(), goal = null, nowMs = 0L, zone = jakarta)
            .withDailyMinutes(20)
            .withLevel(3)

        val saved = state.toGoal(null, jakarta, listOf(Purpose.EXAM), zeroBasis = true)

        assertEquals(SKIPPED_PLACEMENT_LEVEL, saved.level)
        assertNull(saved.examDate, "零基础先看拼音表，不急着写考试日期")
        assertEquals(20, saved.dailyMinutes)
        assertEquals(listOf(Purpose.EXAM), saved.purposes)
    }

    @Test
    fun 零基础结果页按HSK1推荐第一课并带上拼音表() = runBlocking {
        val courses = RouteRecordingCourses(courseId = "hsk1")
        val state = loadZeroStartState(
            Repositories(
                syllabus = LogicUnusedSyllabus(),
                courses = courses,
                study = GoalPlacementStudy(
                    goal = Goal(level = 1, purposes = listOf(Purpose.WORK), dailyMinutes = 15),
                    placement = null,
                ),
                speech = MockSpeechRepository(),
            ),
        )

        assertTrue(state.zeroBasis)
        assertEquals(1, state.level)
        assertEquals("hsk1", state.courseId)
        assertEquals("L-3-01", state.startLessonId)
        assertEquals(15, state.dailyMinutes)
        assertEquals(listOf(1 to Purpose.WORK), courses.requests)
        assertTrue(state.hasStartLesson)
    }

    @Test
    fun 无定级且级别为一时定级结果页不再推断零基础() = runBlocking {
        val state = loadPlacementResultState(
            Repositories(
                syllabus = LogicUnusedSyllabus(),
                courses = RouteRecordingCourses(courseId = "hsk1"),
                study = GoalPlacementStudy(
                    goal = Goal(level = 1, purposes = listOf(Purpose.WORK), dailyMinutes = 15),
                    placement = null,
                ),
                speech = MockSpeechRepository(),
            ),
        )

        assertTrue(state.loaded)
        assertFalse(state.zeroBasis, "零基础走独立的 ZeroStartRoute，不再按「无定级且 level = 1」推断")
        assertFalse(state.hasResult)
    }

    // ── 定级结果写回目标 ──

    @Test
    fun 跳过定级时非考级目的写初学者级别() {
        val goal = Goal(level = 6, purposes = listOf(Purpose.WORK), dailyMinutes = 10)

        assertEquals(1, goalAfterPlacement(goal, null).level)
        assertEquals(1, goalAfterPlacement(goal, null).level, "跳过就是初学者 HSK 1")
    }

    @Test
    fun 非考级目的按定级结果写当前水平() {
        val goal = Goal(level = 1, purposes = listOf(Purpose.DAILY), dailyMinutes = 10)
        val result = PlacementResult(estimate = estimate(level = 4), startLessonId = "L-4-01")

        val updated = goalAfterPlacement(goal, result)

        assertEquals(4, updated.level)
        assertEquals(goal.dailyMinutes, updated.dailyMinutes)
    }

    @Test
    fun 考级目的的级别是目标级不被定级结果覆盖() {
        val goal = Goal(level = 5, purposes = listOf(Purpose.EXAM), examDate = "2027-03-13")
        val result = PlacementResult(estimate = estimate(level = 3), startLessonId = "L-3-01")

        assertEquals(5, goalAfterPlacement(goal, result).level)
        assertEquals("2027-03-13", goalAfterPlacement(goal, result).examDate)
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

    // ── 结果页与推荐课程 ──

    @Test
    fun 结果页固定显示听读写说四条缺的按零分() {
        val state = placementResultState(
            PlacementResult(
                estimate = estimate(parts = mapOf("listening" to 60.0, "reading" to 70.0, "writing" to 35.0)),
                startLessonId = "L-3-01",
            ),
        )

        assertEquals(listOf("listening", "reading", "writing", "speaking"), state.parts.map { it.part })
        assertEquals(0.0, state.scoreOf("speaking"))
        assertEquals(0.6f, partFraction(state.scoreOf("listening")))
        assertEquals(1f, partFraction(120.0), "超过满分按 100% 填充")
        assertTrue(state.hasResult)
    }

    @Test
    fun 结果页计划与每天分钟来自目标和本周计划() {
        val plan = WeeklyPlan(
            week = "2026-W47",
            lessonIds = listOf("L-3-01", "L-3-02", "L-3-03"),
            drills = listOf(DrillQuota(qtypeId = "Q-3-listening", count = 10)),
        )
        val state = placementResultState(
            result = PlacementResult(estimate = estimate(), startLessonId = "L-3-01", plan = plan),
            dailyMinutes = 15,
        )

        assertEquals(3, state.plan.lessons)
        assertEquals(1, state.plan.drills)
        assertEquals("每周 3 课 + 1 组提分练习", weekLine(state.plan, strings))
        assertEquals("每天 15 分钟", planDailyLine(state, strings))
    }

    @Test
    fun 没有本周计划时课数为零() {
        val ui = weekPlanUi(null)

        assertEquals(0, ui.lessons)
        assertEquals(0, ui.drills)
        assertEquals("本周先把学过的复习一遍", weekLine(ui, strings))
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
        val state = placementResultState(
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
        val state = placementResultState(
            result = PlacementResult(estimate = estimate(), startLessonId = ""),
            courseId = "hsk3",
        )

        assertFalse(state.hasStartLesson)
        assertNull(planStartLine(state, strings))
    }

    /** 推荐课程按主目的挑选：职场的课走 work 路线，课程名与起点课都进结果页。 */
    @Test
    fun 推荐课程按主目的挑课程路线() = runBlocking {
        val courses = RouteRecordingCourses(courseId = "hsk3-work")
        val state = loadPlacementResultState(
            Repositories(
                syllabus = LogicUnusedSyllabus(),
                courses = courses,
                study = GoalPlacementStudy(
                    goal = Goal(level = 3, purposes = listOf(Purpose.WORK), dailyMinutes = 15),
                    placement = PlacementResult(estimate = estimate(level = 3), startLessonId = "L-3-01"),
                ),
                speech = MockSpeechRepository(),
            ),
        )

        assertEquals(listOf(3 to Purpose.WORK), courses.requests)
        assertEquals("hsk3-work", state.courseId)
        assertEquals("Kursus HSK 3 untuk Karier", state.courseTitle[Langs.ID])
        assertEquals("Perkenalan diri", state.startUnitTitle[Langs.ID])
        assertEquals("Halo", state.startLessonTitle[Langs.ID])
    }

    @Test
    fun 没有目的的老用户推荐课程按考级路线() = runBlocking {
        val courses = RouteRecordingCourses(courseId = "hsk3")
        loadPlacementResultState(
            Repositories(
                syllabus = LogicUnusedSyllabus(),
                courses = courses,
                study = GoalPlacementStudy(
                    goal = Goal(level = 3, purposes = emptyList(), dailyMinutes = 10),
                    placement = PlacementResult(estimate = estimate(level = 3), startLessonId = "L-3-01"),
                ),
                speech = MockSpeechRepository(),
            ),
        )

        assertEquals(listOf(3 to Purpose.EXAM), courses.requests)
    }
}

/** 记录 courseForLevel 的入参；只有一门 HSK 3 的课，起点课在第一个单元。 */
private class RouteRecordingCourses(private val courseId: String) : CourseRepository {
    val requests = mutableListOf<Pair<Int, String>>()

    override suspend fun courses(): List<CourseSummary> = listOf(CourseSummary(id = courseId, level = 3))

    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? {
        requests += level to purpose
        return CourseSummary(
            id = courseId,
            level = level,
            track = purpose,
            title = LocalizedText.of(
                Langs.ID to "Kursus HSK 3 untuk Karier",
                Langs.EN to "HSK 3 for work",
                Langs.ZH to "职场中文 3",
            ),
        )
    }

    override suspend fun outline(courseId: String): CourseOutline = CourseOutline(
        id = courseId,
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
        ),
    )

    override suspend fun lesson(lessonId: String): CourseLesson = error("unused")
    override suspend fun items(ids: List<String>): List<Item> = error("unused")
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = error("unused")
    override suspend fun paper(paperId: String): PaperContent = error("unused")
}

private class LogicUnusedSyllabus : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = error("unused")
    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = error("unused")
    override suspend fun point(pointId: String): KnowledgePoint? = error("unused")
    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> = error("unused")
    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = error("unused")
}

/** 只实现结果页真正读的三个方法；其余调用测到即说明用例假设错了。 */
private class GoalPlacementStudy(
    goal: Goal,
    private val placement: PlacementResult?,
) : StudyRepository {
    private val goalState = MutableStateFlow<Goal?>(goal)

    override fun goal(): StateFlow<Goal?> = goalState
    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult = error("unused")
    override suspend fun lastPlacement(): PlacementResult? = placement
    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = error("unused")
    override suspend fun completeSection(
        lessonId: String,
        sectionKind: String,
        correctRate: Double?,
    ): LessonProgress = error("unused")

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> = error("unused")
    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult = error("unused")

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> = error("unused")
    override suspend fun setFamiliar(pointId: String, familiar: Boolean) = error("unused")
    override fun scoreEstimate(): Flow<ScoreEstimate?> = error("unused")
    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = error("unused")
    override suspend fun today(date: String): TodayPlan = error("unused")
    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()
    override suspend fun dailySummaries(from: String, to: String): DailySummaries = error("unused")
    override suspend fun weeklyReport(week: String): WeeklyReport = error("unused")
    override fun favorites(): Flow<Set<String>> = error("unused")
    override suspend fun setFavorite(pointId: String, on: Boolean) = error("unused")
}
