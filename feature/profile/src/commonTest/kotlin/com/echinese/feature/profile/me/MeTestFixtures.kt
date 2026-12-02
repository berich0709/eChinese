package com.echinese.feature.profile.me

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.DemoDataTools
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockSettingsRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.Session
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.DaySummary
import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import com.echinese.core.platform.api.Clock
import kotlinx.datetime.TimeZone

/*
 * V-17 测试数据：只构造界面需要的 repos 数据结构（不联网、不读文件）。
 * 当前日期固定在 2026-11-22（周日，2026-W47，雅加达时区），与原型我的页 / 周报一致。
 */

/** 2026-11-22 10:00（Asia/Jakarta）。 */
internal const val TEST_NOW_MS: Long = 1_795_316_400_000L

internal val TEST_ZONE: TimeZone = TimeZone.of("Asia/Jakarta")

internal const val TEST_WEEK = "2026-W47"

internal val testGoal = Goal(
    level = 3,
    purposes = listOf(Purpose.EXAM, Purpose.WORK),
    examDate = "2027-03-12",
    dailyMinutes = 15,
)

/** 演示课程：HSK 3 考试课（与学习首页、我的学习「当前课程」一致）。 */
internal val testCourse = CourseSummary(
    id = "hsk3",
    level = 3,
    track = Purpose.EXAM,
    title = LocalizedText.of(Langs.ID to "Kursus ujian HSK 3", "en" to "HSK 3 exam course", "zh" to "HSK 3 考试课"),
    unitCount = 4,
    lessonCount = 12,
)

/** 近 8 周的预计分数快照：96 → 142（+46），及格约 180。 */
internal fun testScoreHistory(): List<ScoreEstimate> {
    val scores = listOf(96.0, 104.0, 112.0, 118.0, 126.0, 132.0, 138.0, 142.0)
    val dates = listOf(
        "2026-10-04", "2026-10-11", "2026-10-18", "2026-10-25",
        "2026-11-01", "2026-11-08", "2026-11-15", "2026-11-22",
    )
    return scores.zip(dates) { total, at -> testScore(total, at) }
}

internal fun testScore(total: Double, at: String): ScoreEstimate = ScoreEstimate(
    level = 3,
    total = total,
    totalMax = 300.0,
    passLine = 180.0,
    isEstimate = true,
    at = at,
)

/**
 * 最近 14 天（2026-11-09 … 11-22）的每日分钟：本周 7 天合计 80 分钟（与原型「本周分钟 96」同结构；
 * 这里用已有用例的 80），达到每日目标 15 分钟的格子是实心。
 */
internal fun testDaySummaries(): List<DaySummary> {
    val minutes = listOf(10, 18, 0, 20, 15, 8, 0, 10, 18, 0, 12, 20, 8, 12)
    val dates = listOf(
        "2026-11-09", "2026-11-10", "2026-11-11", "2026-11-12", "2026-11-13",
        "2026-11-14", "2026-11-15", "2026-11-16", "2026-11-17", "2026-11-18",
        "2026-11-19", "2026-11-20", "2026-11-21", "2026-11-22",
    )
    return minutes.zip(dates) { value, date -> DaySummary(date = date, minutes = value, attempts = value) }
}

/** 掌握度：214 个已掌握的词 + 1 个未掌握的语法点（学会的词只数 W- 开头且 mastered 的）。 */
internal fun testKnowledgeStates(): Map<String, KnowledgeState> = buildMap {
    (1..214).forEach { index ->
        put("W-$index", KnowledgeState(pointId = "W-$index", mastery = 0.9))
    }
    put("G-1", KnowledgeState(pointId = "G-1", mastery = 0.2))
}

internal fun testWeeklyReport(
    displayName: String = "Rina",
    week: String = TEST_WEEK,
    scoreFrom: Double = 140.0,
    scoreTo: Double = 149.0,
    shareUrl: String? = "https://echinese.app/share/weekly/$TEST_WEEK",
): WeeklyReport = WeeklyReport(
    week = week,
    displayName = displayName,
    level = 3,
    studyDays = 5,
    minutes = 68,
    newWords = 32,
    scoreFrom = scoreFrom,
    scoreTo = scoreTo,
    passLine = 180.0,
    dailyMinutes = listOf(10, 18, 0, 12, 20, 8, 0),
    shareUrl = shareUrl,
)

/** 组合出一套假仓库；参数覆盖「有 / 没有目标」等状态。 */
internal fun meRepositories(
    goal: Goal? = testGoal,
    history: List<ScoreEstimate> = testScoreHistory(),
    summaries: DailySummaries = DailySummaries(streakDays = 6, days = testDaySummaries()),
    report: WeeklyReport = testWeeklyReport(),
    favorites: Set<String> = (1..15).map { "W-$it" }.toSet(),
    week: String = TEST_WEEK,
    demo: DemoDataTools? = null,
    courses: CourseRepository = TestCourses,
    states: Map<String, KnowledgeState> = testKnowledgeStates(),
    syllabus: SyllabusRepository = EmptySyllabusRepository,
): Repositories = Repositories(
    syllabus = syllabus,
    courses = courses,
    study = FakeStudyRepository(goal, history, summaries, report, favorites, week, states),
    speech = EmptySpeechRepository,
    demo = demo,
)

/** 演示数据工具的假实现：只记录调用次数，不写任何数据。 */
internal class FakeDemoTools : DemoDataTools {
    var loadCalls = 0
    var clearCalls = 0

    override suspend fun loadDemoHistory() {
        loadCalls += 1
    }

    override suspend fun clearAll() {
        clearCalls += 1
    }
}

/** 只有一门 HSK 3 考试课的假课程仓库；当前课程 / 我的学习行用。 */
internal object TestCourses : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = listOf(testCourse)
    override suspend fun outline(courseId: String): CourseOutline = CourseOutline(id = courseId, level = 3, version = 1)
    override suspend fun lesson(lessonId: String): CourseLesson = error("lesson() is not used by 我的 / 设置")
    override suspend fun items(ids: List<String>): List<Item> = emptyList()
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()
    override suspend fun paper(paperId: String): PaperContent = error("paper() is not used by 我的 / 设置")
}

private class FakeStudyRepository(
    goal: Goal?,
    private val history: List<ScoreEstimate>,
    private val summaries: DailySummaries,
    private val report: WeeklyReport,
    favorites: Set<String>,
    private val week: String,
    private val states: Map<String, KnowledgeState>,
) : StudyRepository {
    private val goalState = MutableStateFlow(goal)
    private val favoriteState = MutableStateFlow(favorites)

    override fun goal(): MutableStateFlow<Goal?> = goalState
    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        PlacementResult(estimate = testScore(120.0, "2026-11-22"), startLessonId = "L-3-01")

    override suspend fun lastPlacement(): PlacementResult? = null
    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = emptyList()

    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?): LessonProgress =
        LessonProgress(lessonId = lessonId)

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> = flowOf(emptyList())

    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult = PaperResult(paperId = paperId, total = 0.0, atMs = finishedAt)

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> = flowOf(states)
    override suspend fun setFamiliar(pointId: String, familiar: Boolean) = Unit
    override fun scoreEstimate(): Flow<ScoreEstimate?> = flowOf(history.lastOrNull())
    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = history
    override suspend fun today(date: String): TodayPlan = TodayPlan(date = date, minutes = 0)
    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan(week = week, projectedScoreAtExam = 190)
    override suspend fun dailySummaries(from: String, to: String): DailySummaries = summaries
    override suspend fun weeklyReport(week: String): WeeklyReport = report.copy(week = week)
    override fun favorites(): Flow<Set<String>> = favoriteState
    override suspend fun setFavorite(pointId: String, on: Boolean) {
        favoriteState.value = if (on) favoriteState.value + pointId else favoriteState.value - pointId
    }
}

/** 当前级别的考纲考点：8 个词 + 1 个汉字 + 1 个语法点（与 [testKnowledgeStates] 组合出 8/10 = 80%）。 */
internal fun testLevelPoints(level: Int = 3): List<KnowledgePoint> = buildList {
    (1..8).forEach { index ->
        add(KnowledgePoint.Word(id = "W-$index", level = level, hanzi = "词$index", pinyin = "cí"))
    }
    add(KnowledgePoint.Char(id = "C-1", level = level, char = "茶", pinyin = listOf("chá")))
    add(KnowledgePoint.Grammar(id = "G-1", level = level, pattern = "因为…所以…"))
}

/** 只按级别返回考纲考点的假仓库；kind 过滤留给真实仓库，我的页只查全部类别。 */
internal class TestSyllabusRepository(private val points: List<KnowledgePoint>) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> =
        flowOf(points.filter { it.level == level })

    override suspend fun point(pointId: String): KnowledgePoint? = points.firstOrNull { it.id == pointId }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> points.firstOrNull { it.id == id } }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private object EmptySyllabusRepository : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()
    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(emptyList())
    override suspend fun point(pointId: String): KnowledgePoint? = null
    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> = emptyList()
    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private object EmptySpeechRepository : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment =
        SpeechAssessment(score = 0.0)

    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}

/** 账号 / 设置直接构造 Mock，不经过任何容器。 */
internal fun mockAccount(clock: Clock): MockAccountRepository =
    MockAccountRepository(clock, Session("u-demo", displayName = "Rina", orgIds = listOf("org-jaya")))

internal fun mockSettings(): MockSettingsRepository = MockSettingsRepository()
