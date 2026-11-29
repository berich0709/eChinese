package com.echinese.feature.exam.prep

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
import com.echinese.core.model.study.Coverage
import com.echinese.core.model.study.CoverageCount
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.course.PaperGroup
import com.echinese.core.model.course.PaperPart
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.QtypeRate
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.ScoreSuggestion
import com.echinese.core.model.syllabus.Skill
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone

/*
 * V-15 测试数据：只构造备考首页与预计分数详情需要的 repos 数据结构（不联网、不读文件）。
 * 数量贴近原型 P20 / P21：142 / 300、听 52 / 读 61 / 写 29、词 410 / 1000、
 * 语法 58 / 210、字 380 / 655、建议练「看图写汉字」10 题 +6 分、近 4 周 121 → 142。
 */

internal val JAKARTA: TimeZone = TimeZone.of("Asia/Jakarta")

/** 与 FakeClock 的默认时间一致（1_795_600_000_000，雅加达时间 2026-11-25）。 */
internal const val TEST_NOW = 1_795_600_000_000L

/** 2026-11-10 09:00 雅加达（模考 1 的成绩时间）。 */
internal const val MOCK_AT_MS = 1_794_276_000_000L

internal val testGoal = Goal(level = 3, examDate = "2027-03-16", dailyMinutes = 15)

internal val testCourse = CourseSummary(id = "hsk3", level = 3, unitCount = 1, lessonCount = 9)

private fun qtype(
    id: String,
    part: String,
    zh: String,
    en: String,
    idText: String,
    weight: Double,
): KnowledgePoint.QuestionType = KnowledgePoint.QuestionType(
    id = id,
    level = 3,
    part = part,
    name = LocalizedText.of(Langs.ID to idText, Langs.EN to en, Langs.ZH to zh),
    questionCount = 10,
    minutes = 8.0,
    examWeight = weight,
)

/** 考纲里的题型：听力两个、阅读两个、书写两个，名称与原型 P21 的细分一致。 */
internal val testQuestionTypes: List<KnowledgePoint.QuestionType> = listOf(
    qtype("Q-3-listening-1", Skill.LISTENING, "听句子判断对错", "Sentence true-false", "Nilai benar-salah kalimat", 0.2143),
    qtype("Q-3-listening-2", Skill.LISTENING, "听对话选答案", "Dialogue answer", "Pilih jawaban dialog", 0.2143),
    qtype("Q-3-reading-1", Skill.READING, "选词填空", "Fill in the word", "Isi kata yang tepat", 0.2143),
    qtype("Q-3-reading-2", Skill.READING, "阅读理解", "Reading comprehension", "Pemahaman bacaan", 0.2143),
    qtype("Q-3-writing-1", Skill.WRITING, "排列句子", "Order sentences", "Susun kalimat", 0.0714),
    qtype("Q-3-writing-2", Skill.WRITING, "看图写汉字", "Write hanzi from picture", "Lihat gambar, tulis hanzi", 0.0714),
)

internal fun testQuestionTypeMap(): Map<String, KnowledgePoint.QuestionType> =
    testQuestionTypes.associateBy { it.id }

/** 原型 P20 / P21 的预计分数：142 / 300，及格约 180，建议补「看图写汉字」。 */
internal val testEstimate = ScoreEstimate(
    level = 3,
    total = 142.0,
    totalMax = 300.0,
    passLine = 180.0,
    isEstimate = true,
    parts = mapOf(
        Skill.LISTENING to 52.0,
        Skill.READING to 61.0,
        Skill.WRITING to 29.0,
    ),
    qtypes = listOf(
        QtypeRate("Q-3-listening-1", 0.68),
        QtypeRate("Q-3-listening-2", 0.41),
        QtypeRate("Q-3-reading-1", 0.72),
        QtypeRate("Q-3-reading-2", 0.50),
        QtypeRate("Q-3-writing-1", 0.40),
        QtypeRate("Q-3-writing-2", 0.18),
    ),
    coverage = Coverage(
        words = CoverageCount(mastered = 410, total = 1000),
        grammar = CoverageCount(mastered = 58, total = 210),
        chars = CoverageCount(mastered = 380, total = 655),
    ),
    suggestion = ScoreSuggestion(qtypeId = "Q-3-writing-2", itemCount = 10, expectedGain = 6.0),
    at = "2026-11-25",
)

internal fun scoreAt(date: String, total: Double): ScoreEstimate =
    testEstimate.copy(at = date, total = total)

/** 近 4 周：121 → 126 → 134 → 139 → 142（共 +21）。 */
internal val testScoreHistory: List<ScoreEstimate> = listOf(
    scoreAt("2026-10-29", 121.0),
    scoreAt("2026-11-05", 126.0),
    scoreAt("2026-11-12", 134.0),
    scoreAt("2026-11-19", 139.0),
    scoreAt("2026-11-25", 142.0),
)

internal fun testTitle(zh: String, en: String, id: String): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

/** 三张模考：第一张做过（138 分 · 11 月 10 日），后两张没做过。 */
internal val testMockPapers: List<PaperSummary> = listOf(
    PaperSummary(
        id = "mock-hsk3-1",
        kind = PAPER_KIND_MOCK,
        level = 3,
        title = testTitle("模考 1", "Mock test 1", "Simulasi 1"),
        questionCount = 70,
        durationSec = 5100,
        lastResult = PaperResult(
            paperId = "mock-hsk3-1",
            total = 138.0,
            totalMax = 300.0,
            atMs = MOCK_AT_MS,
            isEstimate = true,
        ),
    ),
    PaperSummary(
        id = "mock-hsk3-2",
        kind = PAPER_KIND_MOCK,
        level = 3,
        title = testTitle("模考 2", "Mock test 2", "Simulasi 2"),
        questionCount = 70,
        durationSec = 5100,
    ),
    PaperSummary(
        id = "mock-hsk3-3",
        kind = PAPER_KIND_MOCK,
        level = 3,
        title = testTitle("模考 3", "Mock test 3", "Simulasi 3"),
        questionCount = 70,
        durationSec = 5100,
    ),
)

private fun sectionItem(id: String, qtypeId: String, skill: String): Item = Item(
    id = id,
    type = "single_choice",
    primaryPointId = "W-1",
    qtypeId = qtypeId,
    skill = skill,
)

private fun sectionPaper(id: String, part: String, items: List<Item>): PaperContent = PaperContent(
    id = id,
    kind = PAPER_KIND_SECTION,
    level = 3,
    title = testTitle("分项练习", "Section practice", "Latihan bagian"),
    timing = "untimed",
    parts = listOf(
        PaperPart(
            id = "p-$part",
            part = part,
            groups = listOf(PaperGroup(id = "g-$part", items = items)),
        ),
    ),
)

/** 分项卷：书写卷里有 10 道「看图写汉字」，正好对应建议的 10 题。 */
internal val testSectionPapers: Map<String, PaperContent> = listOf(
    sectionPaper(
        "section-Q-3-listening",
        Skill.LISTENING,
        listOf(
            sectionItem("it-sec-lis-1", "Q-3-listening-1", Skill.LISTENING),
            sectionItem("it-sec-lis-2", "Q-3-listening-1", Skill.LISTENING),
            sectionItem("it-sec-lis-3", "Q-3-listening-2", Skill.LISTENING),
        ),
    ),
    sectionPaper(
        "section-Q-3-reading",
        Skill.READING,
        listOf(
            sectionItem("it-sec-read-1", "Q-3-reading-1", Skill.READING),
            sectionItem("it-sec-read-2", "Q-3-reading-2", Skill.READING),
        ),
    ),
    sectionPaper(
        "section-Q-3-writing",
        Skill.WRITING,
        List(10) { index ->
            sectionItem("it-sec-wri-${index + 1}", "Q-3-writing-2", Skill.WRITING)
        },
    ),
).associateBy { it.id }

private fun testSectionSummaries(sectionPapers: Map<String, PaperContent>): List<PaperSummary> =
    sectionPapers.values.map { paper ->
        PaperSummary(
            id = paper.id,
            kind = PAPER_KIND_SECTION,
            level = 3,
            title = paper.title,
            questionCount = paper.parts.sumOf { part -> part.groups.sumOf { it.items.size } },
        )
    }

/** 带目标的完整仓库：P20 / P21 两张截图与模型单测共用。 */
internal fun fullPrepRepositories(
    goal: Goal? = testGoal,
    estimate: ScoreEstimate? = testEstimate,
    history: List<ScoreEstimate> = testScoreHistory,
    sectionPapers: Map<String, PaperContent> = testSectionPapers,
): Repositories = Repositories(
    syllabus = FakeSyllabusRepository(testQuestionTypes),
    courses = FakeCourses(
        course = testCourse,
        mocks = testMockPapers,
        sections = testSectionSummaries(sectionPapers),
        sectionPapers = sectionPapers,
    ),
    study = FakeStudyRepository(goal, estimate, history),
    speech = FakeSpeechRepository,
)

/** 还没有设定目标：两个页面都显示引导卡。 */
internal fun noGoalRepositories(): Repositories = fullPrepRepositories(goal = null, estimate = null, history = emptyList())

private class FakeStudyRepository(
    goal: Goal?,
    estimate: ScoreEstimate?,
    private val history: List<ScoreEstimate>,
) : StudyRepository {
    private val goalState = MutableStateFlow(goal)
    private val scoreState = MutableStateFlow(estimate)
    private val knowledgeState = MutableStateFlow<Map<String, KnowledgeState>>(emptyMap())
    private val favoritesState = MutableStateFlow<Set<String>>(emptySet())
    private val progressState = MutableStateFlow<List<LessonProgress>>(emptyList())

    override fun goal(): MutableStateFlow<Goal?> = goalState

    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        PlacementResult(
            estimate = ScoreEstimate(level = 3, total = 0.0, totalMax = 300.0),
            startLessonId = "",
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

    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> =
        history.filter { it.at >= from && it.at <= to }

    override suspend fun today(date: String): TodayPlan = TodayPlan(date = date, minutes = 0)

    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()

    override suspend fun dailySummaries(from: String, to: String): DailySummaries = DailySummaries()

    override suspend fun weeklyReport(week: String): WeeklyReport = WeeklyReport(week = week)

    override fun favorites(): Flow<Set<String>> = favoritesState

    override suspend fun setFavorite(pointId: String, on: Boolean) = Unit
}

private class FakeCourses(
    private val course: CourseSummary?,
    private val mocks: List<PaperSummary>,
    private val sections: List<PaperSummary>,
    private val sectionPapers: Map<String, PaperContent>,
) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = listOfNotNull(course)

    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? = course?.takeIf { it.level == level }

    override suspend fun outline(courseId: String): CourseOutline = CourseOutline(id = courseId, level = 3)

    override suspend fun lesson(lessonId: String): CourseLesson = CourseLesson(id = lessonId)

    override suspend fun items(ids: List<String>): List<Item> {
        val all = sectionPapers.values.flatMap { it.parts }.flatMap { it.groups }.flatMap { it.items }
        return ids.mapNotNull { id -> all.firstOrNull { it.id == id } }
    }

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = when (kind) {
        PAPER_KIND_MOCK -> mocks
        PAPER_KIND_SECTION -> sections
        else -> emptyList()
    }.filter { level == null || it.level == level }

    override suspend fun paper(paperId: String): PaperContent =
        sectionPapers[paperId] ?: PaperContent(id = paperId, kind = PAPER_KIND_SECTION, level = 3)
}

private class FakeSyllabusRepository(private val qtypes: List<KnowledgePoint.QuestionType>) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(emptyList())

    override suspend fun point(pointId: String): KnowledgePoint? = qtypes.firstOrNull { it.id == pointId }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> = emptyList()

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = qtypes
}

private object FakeSpeechRepository : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment =
        SpeechAssessment(score = 0.0)

    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}
