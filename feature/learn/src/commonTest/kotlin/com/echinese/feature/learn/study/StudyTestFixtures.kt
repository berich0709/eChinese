package com.echinese.feature.learn.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.syllabus.Skill
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayPart
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.TodayReason
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone

/*
 * V-10 测试数据：只构造界面需要的 repos 数据结构（不联网、不读文件）。
 * 首页的三种截图状态（有目标、无目标、今天已完成）都由这里的工厂组合出来。
 */

internal val JAKARTA: TimeZone = TimeZone.of("Asia/Jakarta")

internal fun localized(id: String, en: String, zh: String): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

internal val testGoal = Goal(level = 3, examDate = "2027-03-16", dailyMinutes = 15)

/** 考级目的、考期在 8 周内（2026-11-25 + 25 天）：今天有三段（复习 / 新课 / 题型练习）。 */
internal val testExamGoal = testGoal.copy(purposes = listOf(Purpose.EXAM), examDate = "2026-12-20")

/** 职场目的：今天只有复习与新课，没有题型练习段（RV-04 的 study_home_work 截图）。 */
internal val testWorkGoal = testGoal.copy(purposes = listOf(Purpose.WORK), examDate = "2026-12-20")

internal val testCourse = CourseSummary(
    id = "hsk3",
    level = 3,
    title = localized("Kursus HSK 3", "HSK 3 Course", "HSK 3 课程"),
    unitCount = 3,
    lessonCount = 9,
)

internal val testOutline: CourseOutline = CourseOutline(
    id = "hsk3",
    level = 3,
    version = 1,
    units = listOf(
        CourseUnit(
            id = "U-3-1",
            order = 1,
            title = localized("Bisa memperkenalkan diri", "Can introduce yourself", "能用中文介绍自己"),
            lessons = listOf(
                testLesson(1, localized("Halo", "Hello", "你好")),
                testLesson(2, localized("Nama saya Ani", "My name is Ani", "我叫安妮")),
                testLesson(3, localized("Apakah kamu bisa bahasa Mandarin?", "Can you speak Chinese?", "你会说汉语吗")),
            ),
        ),
        CourseUnit(
            id = "U-3-2",
            order = 2,
            title = localized("Bisa memesan makanan", "Can order food", "能在饭馆点菜"),
            lessons = listOf(
                testLesson(4, localized("Di restoran", "At the restaurant", "在饭馆")),
                testLesson(5, localized("Memesan makanan", "Ordering food", "点菜")),
                testLesson(6, localized("Membayar", "Paying the bill", "结账")),
            ),
        ),
        CourseUnit(
            id = "U-3-3",
            order = 3,
            title = localized("Bisa tanya arah dan naik MRT", "Can ask the way and take the subway", "能问路并乘坐地铁"),
            lessons = listOf(
                testLesson(7, localized("Pergi ke bandara", "Going to the airport", "去机场")),
                testLesson(8, localized("Naik kereta bawah tanah", "Taking the subway", "坐地铁")),
                testLesson(9, localized("Di bank", "At the bank", "在银行")),
            ),
        ),
    ),
)

private fun testLesson(order: Int, title: LocalizedText): LessonOutline = LessonOutline(
    id = "L-3-0$order",
    order = order,
    title = title,
    scene = when (order) {
        5 -> localized(
            "Melihat menu dan memesan makanan serta minuman.",
            "Read the menu and order food and drinks.",
            "看菜单，点菜和饮料。",
        )
        else -> localized(
            "Percakapan singkat di pelajaran $order.",
            "A short conversation in lesson $order.",
            "第 $order 课的情景对话。",
        )
    },
    estMinutes = 21,
    sections = SectionKind.ALL.map { kind -> SectionOutline(kind = kind, itemCount = 2, estMinutes = 4) },
)

/** 第 1–4 课已完成，第 5 课学到「生词」环节（第 2 单元进行中），后一课没开始。 */
internal val testProgress: List<LessonProgress> = listOf(
    doneLesson("L-3-01"),
    doneLesson("L-3-02"),
    doneLesson("L-3-03"),
    doneLesson("L-3-04"),
    LessonProgress(
        lessonId = "L-3-05",
        sectionsDone = listOf(SectionKind.DIALOGUE, SectionKind.WORDS),
        stars = 0,
        state = LessonStatus.IN_PROGRESS,
    ),
)

internal fun doneLesson(id: String): LessonProgress = LessonProgress(
    lessonId = id,
    sectionsDone = SectionKind.ALL,
    stars = 3,
    state = LessonStatus.DONE,
    completedAt = 1_795_000_000_000,
)

internal fun testScore(
    total: Double,
    at: String,
    passLine: Double? = 180.0,
    totalMax: Double = 300.0,
    isEstimate: Boolean = true,
): ScoreEstimate = ScoreEstimate(
    level = 3,
    total = total,
    totalMax = totalMax,
    passLine = passLine,
    isEstimate = isEstimate,
    at = at,
)

internal val testScoreHistory: List<ScoreEstimate> = listOf(
    testScore(131.0, "2026-11-23"),
    testScore(142.0, "2026-11-25"),
)

internal fun testTodayPlan(parts: Boolean = true, date: String = "2026-11-25"): TodayPlan = TodayPlan(
    date = date,
    minutes = if (parts) 12 else 0,
    expectedGain = if (parts) 3.0 else 0.0,
    parts = if (!parts) {
        emptyList()
    } else {
        listOf(
            TodayPart(
                kind = TodayKind.REVIEW,
                itemIds = List(6) { index -> "R-$index" },
                reason = TodayReason.DUE,
            ),
            TodayPart(
                kind = TodayKind.LESSON_SECTION,
                lessonId = "L-3-04",
                sectionKind = SectionKind.GRAMMAR,
                reason = TodayReason.NEXT_LESSON,
            ),
            TodayPart(
                kind = TodayKind.DRILL,
                itemIds = List(3) { index -> "D-$index" },
                reason = TodayReason.WEAK_QTYPE,
            ),
        )
    },
)

internal val testItems: List<Item> = List(3) { index ->
    Item(id = "D-$index", type = "single_choice", primaryPointId = "W-菜单", qtypeId = "Q-3-listening")
}

internal val testPoints: List<KnowledgePoint> = listOf(
    KnowledgePoint.QuestionType(
        id = "Q-3-listening",
        level = 3,
        part = Skill.LISTENING,
        name = localized("Mendengarkan", "Listening", "听力"),
    ),
)

/** 组合出一套假仓库；参数覆盖课程表的今天这一课 / 全部学完 / 无课程三种验收状态。 */
internal fun studyRepositories(
    goal: Goal? = testGoal,
    estimate: ScoreEstimate? = testScore(142.0, "2026-11-25"),
    plan: TodayPlan = testTodayPlan(),
    history: List<ScoreEstimate> = testScoreHistory,
    progress: List<LessonProgress> = testProgress,
    summaries: DailySummaries = DailySummaries(streakDays = 6),
    course: CourseSummary? = testCourse,
    outline: CourseOutline = testOutline,
    outlineFailure: (() -> Exception?)? = null,
    items: List<Item> = testItems,
    points: List<KnowledgePoint> = testPoints,
): Repositories = Repositories(
    syllabus = FakeSyllabusRepository(points),
    courses = FakeCourseRepository(course, outline, items, outlineFailure),
    study = FakeStudyRepository(goal, estimate, progress, plan, history, summaries),
    speech = FakeSpeechRepository,
)

private class FakeStudyRepository(
    goal: Goal?,
    private val estimate: ScoreEstimate?,
    progress: List<LessonProgress>,
    private val plan: TodayPlan,
    private val history: List<ScoreEstimate>,
    private val summaries: DailySummaries,
) : StudyRepository {
    private val goalState = MutableStateFlow(goal)
    private val scoreState = MutableStateFlow(estimate)
    private val progressState = MutableStateFlow(progress)
    private val knowledgeState = MutableStateFlow<Map<String, KnowledgeState>>(emptyMap())
    private val favoriteState = MutableStateFlow<Set<String>>(emptySet())

    override fun goal(): MutableStateFlow<Goal?> = goalState
    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        PlacementResult(
            estimate = estimate ?: testScore(0.0, "2026-11-25"),
            startLessonId = "L-3-04",
        )

    override suspend fun lastPlacement(): PlacementResult? = null
    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = emptyList()

    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?): LessonProgress =
        LessonProgress(lessonId = lessonId)

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> = progressState

    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult = PaperResult(paperId = paperId, total = 0.0, atMs = finishedAt)

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> = knowledgeState
    override suspend fun setFamiliar(pointId: String, familiar: Boolean) = Unit
    override fun scoreEstimate(): Flow<ScoreEstimate?> = scoreState
    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = history
    override suspend fun today(date: String): TodayPlan = plan.copy(date = date)
    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()
    override suspend fun dailySummaries(from: String, to: String): DailySummaries = summaries
    override suspend fun weeklyReport(week: String): WeeklyReport = WeeklyReport(week = week)
    override fun favorites(): Flow<Set<String>> = favoriteState
    override suspend fun setFavorite(pointId: String, on: Boolean) = Unit
}

private class FakeCourseRepository(
    private val course: CourseSummary?,
    private val outline: CourseOutline,
    private val items: List<Item>,
    private val outlineFailure: (() -> Exception?)? = null,
) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = listOfNotNull(course)
    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? = course
    override suspend fun outline(courseId: String): CourseOutline {
        outlineFailure?.invoke()?.let { throw it }
        return outline
    }
    override suspend fun lesson(lessonId: String): CourseLesson = error("lesson() is not used by the study home")
    override suspend fun items(ids: List<String>): List<Item> =
        ids.mapNotNull { id -> items.firstOrNull { it.id == id } }
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()
    override suspend fun paper(paperId: String): PaperContent = error("paper() is not used by the study home")
}

private class FakeSyllabusRepository(private val points: List<KnowledgePoint>) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()
    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(points)
    override suspend fun point(pointId: String): KnowledgePoint? = points.firstOrNull { it.id == pointId }
    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> points.firstOrNull { it.id == id } }
    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private object FakeSpeechRepository : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment =
        SpeechAssessment(score = 0.0)
    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}
