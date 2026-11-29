package com.echinese.feature.practice.today

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.ScoringSpec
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
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.syllabus.PointKind
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.course.LessonSection
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayPart
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone

/*
 * V-13 测试数据：只构造练习首页需要的 repos 数据结构（不联网、不读文件）。
 * practice_home 用原型 P15 的数量（到期 18、错题 7、掌握 410/1000 等），practice_home_empty 全部为空。
 */

internal val JAKARTA: TimeZone = TimeZone.of("Asia/Jakarta")

/** 与 FakeClock 的默认时间一致（1_795_600_000_000）。 */
internal const val TEST_NOW = 1_795_600_000_000L

internal val testGoal = Goal(level = 3, examDate = "2027-03-16", dailyMinutes = 15)

internal val testCourse = CourseSummary(
    id = "hsk3",
    level = 3,
    title = LocalizedText.Empty,
    unitCount = 1,
    lessonCount = 2,
)

internal val testOutline = CourseOutline(
    id = "hsk3",
    level = 3,
    units = listOf(
        CourseUnit(
            id = "U-3-1",
            order = 1,
            lessons = listOf(
                LessonOutline(
                    id = "L-3-01",
                    order = 1,
                    estMinutes = 20,
                    sections = listOf(SectionOutline(kind = "words", itemCount = 2, estMinutes = 4)),
                ),
                LessonOutline(
                    id = "L-3-02",
                    order = 2,
                    estMinutes = 20,
                    sections = listOf(SectionOutline(kind = "words", itemCount = 2, estMinutes = 4)),
                ),
            ),
        ),
    ),
)

/** 可判分的题：主考点 [pointId]，题 id [itemId]。 */
internal fun testItem(itemId: String, pointId: String): Item = Item(
    id = itemId,
    type = "single_choice",
    primaryPointId = pointId,
    scoring = ScoringSpec(rule = "single"),
)

internal fun testLesson(lessonId: String, items: List<Item>): CourseLesson = CourseLesson(
    id = lessonId,
    sections = listOf(LessonSection(kind = "words", items = items)),
)

/** 今天：复习 6 题、新内容 1 段、提分练习 3 题，与原型 P15 一致。 */
internal fun testPlan(date: String = ""): TodayPlan = TodayPlan(
    date = date,
    minutes = 12,
    expectedGain = 3.0,
    parts = listOf(
        TodayPart(
            kind = TodayKind.REVIEW,
            itemIds = List(6) { index -> "Q-review-$index" },
            reason = "due",
        ),
        TodayPart(
            kind = TodayKind.LESSON_SECTION,
            lessonId = "L-3-01",
            sectionKind = "words",
            reason = "next_lesson",
        ),
        TodayPart(
            kind = TodayKind.DRILL,
            itemIds = List(3) { index -> "Q-drill-$index" },
            reason = "weak_qtype",
        ),
    ),
)

/** 空计划：今天已经做完，两段都没有。 */
internal val emptyPlan = TodayPlan(date = "", minutes = 0)

internal fun wordPoints(count: Int): List<KnowledgePoint> =
    List(count) { index -> KnowledgePoint.Word(id = "W-${index + 1}", level = 3, hanzi = "字", pinyin = "zì") }

internal fun charPoints(count: Int): List<KnowledgePoint> =
    List(count) { index -> KnowledgePoint.Char(id = "C-${index + 1}", level = 3, char = "字") }

internal fun grammarPoints(count: Int): List<KnowledgePoint> =
    List(count) { index -> KnowledgePoint.Grammar(id = "G-${index + 1}", level = 3, pattern = "……") }

/** 已掌握的考点（mastery ≥ 0.8），[ids] 是考点 id 列表。 */
internal fun masteredTestStates(ids: List<String>): Map<String, KnowledgeState> =
    ids.associateWith { id -> KnowledgeState(pointId = id, mastery = 0.9, due = null) }

/** 到期但还没掌握的考点。 */
internal fun dueTestStates(ids: List<String>, dueAt: Long): Map<String, KnowledgeState> =
    ids.associateWith { id -> KnowledgeState(pointId = id, mastery = 0.3, due = dueAt) }

/** 有最近错题、还没掌握的考点。 */
internal fun wrongTestStates(ids: List<String>, itemIds: List<String>): Map<String, KnowledgeState> =
    ids.mapIndexed { index, id ->
        KnowledgeState(
            pointId = id,
            mastery = 0.4,
            due = null,
            state = "review",
            lastReview = TEST_NOW - index * 60_000L,
            lastWrongItemId = itemIds[index],
        )
    }.associateBy { it.pointId }

/** 原型 P15 的数量：掌握 410 / 1000、380 / 900、58 / 210；到期 18；错题 7；收藏 5。 */
internal fun practiceHomeRepositories(
    goal: Goal? = testGoal,
    plan: TodayPlan = testPlan(),
    states: Map<String, KnowledgeState> = emptyMap(),
    favorites: Set<String> = emptySet(),
    words: List<KnowledgePoint> = emptyList(),
    chars: List<KnowledgePoint> = emptyList(),
    grammar: List<KnowledgePoint> = emptyList(),
    lessons: Map<String, CourseLesson> = emptyMap(),
    course: CourseSummary? = testCourse,
    outline: CourseOutline = testOutline,
): Repositories = Repositories(
    syllabus = FakeSyllabusRepository(words, chars, grammar),
    courses = FakeCourses(course, outline, lessons),
    study = FakeStudyRepository(goal, plan, states, favorites),
    speech = FakeSpeechRepository,
)

/** P15 截图用的完整数据。 */
internal fun fullPracticeHomeRepositories(): Repositories {
    val words = wordPoints(1000)
    val chars = charPoints(900)
    val grammar = grammarPoints(210)
    val dueWordIds = List(12) { index -> "W-${500 + index}" }
    val dueGrammarIds = List(6) { index -> "G-${100 + index}" }
    val wrongWordIds = List(3) { index -> "W-${600 + index}" }
    val wrongCharIds = List(4) { index -> "C-${600 + index}" }
    val mastered = masteredTestStates(
        words.take(410).map { it.id } + chars.take(380).map { it.id } + grammar.take(58).map { it.id },
    )
    val states = mastered +
        dueTestStates(dueWordIds, TEST_NOW - 3_600_000L) +
        dueTestStates(dueGrammarIds, TEST_NOW - 7_200_000L) +
        wrongTestStates(wrongWordIds, List(3) { index -> "Q-wrong-w-$index" }) +
        wrongTestStates(wrongCharIds, List(4) { index -> "Q-wrong-c-$index" })
    return practiceHomeRepositories(
        plan = testPlan(),
        states = states,
        favorites = setOf("W-1", "W-2", "C-3", "G-4", "W-5"),
        words = words,
        chars = chars,
        grammar = grammar,
        lessons = mapOf(
            "L-3-01" to testLesson("L-3-01", listOf(testItem("Q-due-1", "W-500"))),
            "L-3-02" to testLesson("L-3-02", listOf(testItem("Q-due-2", "W-501"))),
        ),
    )
}

/** practice_home_empty：今天已做完、没有到期 / 错题、知识库全 0、没有收藏。 */
internal fun emptyPracticeHomeRepositories(): Repositories = practiceHomeRepositories(
    plan = emptyPlan,
    states = emptyMap(),
    favorites = emptySet(),
    words = emptyList(),
    chars = emptyList(),
    grammar = emptyList(),
    lessons = emptyMap(),
)

private class FakeStudyRepository(
    private val goal: Goal?,
    private val plan: TodayPlan,
    states: Map<String, KnowledgeState>,
    favorites: Set<String>,
) : StudyRepository {
    private val goalState = MutableStateFlow(goal)
    private val knowledgeState = MutableStateFlow(states)
    private val favoriteState = MutableStateFlow(favorites)
    private val scoreState = MutableStateFlow<ScoreEstimate?>(null)
    private val progressState = MutableStateFlow<List<LessonProgress>>(emptyList())

    override fun goal(): MutableStateFlow<Goal?> = goalState

    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        PlacementResult(estimate = ScoreEstimate(level = 3, total = 0.0, totalMax = 300.0), startLessonId = "")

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

    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = emptyList()

    override suspend fun today(date: String): TodayPlan = plan.copy(date = date)

    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()

    override suspend fun dailySummaries(from: String, to: String): DailySummaries = DailySummaries()

    override suspend fun weeklyReport(week: String): WeeklyReport = WeeklyReport(week = week)

    override fun favorites(): Flow<Set<String>> = favoriteState

    override suspend fun setFavorite(pointId: String, on: Boolean) = Unit
}

private class FakeCourses(
    private val course: CourseSummary?,
    private val outline: CourseOutline,
    private val lessons: Map<String, CourseLesson>,
) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = listOfNotNull(course)

    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? = course

    override suspend fun outline(courseId: String): CourseOutline = outline

    override suspend fun lesson(lessonId: String): CourseLesson = lessons[lessonId] ?: CourseLesson(id = lessonId)

    override suspend fun items(ids: List<String>): List<Item> {
        val all = lessons.values.flatMap { lesson -> lesson.sections.flatMap { it.items } }
        return ids.mapNotNull { id -> all.firstOrNull { it.id == id } }
    }

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()

    override suspend fun paper(paperId: String): PaperContent = PaperContent(id = paperId, kind = "mock", level = 3)
}

private class FakeSyllabusRepository(
    private val words: List<KnowledgePoint>,
    private val chars: List<KnowledgePoint>,
    private val grammar: List<KnowledgePoint>,
) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(
        when (kind) {
            PointKind.WORD -> words
            PointKind.CHAR -> chars
            PointKind.GRAMMAR -> grammar
            else -> words + chars + grammar
        },
    )

    override suspend fun point(pointId: String): KnowledgePoint? =
        (words + chars + grammar).firstOrNull { it.id == pointId }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> (words + chars + grammar).firstOrNull { it.id == id } }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private object FakeSpeechRepository : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment =
        SpeechAssessment(score = 0.0)

    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}
