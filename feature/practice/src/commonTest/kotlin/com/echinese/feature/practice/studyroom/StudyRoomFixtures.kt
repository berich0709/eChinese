package com.echinese.feature.practice.studyroom

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.MemorySettings
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.StudyRoomRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.study.ReviewItemSource
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.LessonSection
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import com.echinese.core.model.studyroom.StudyRoomConfig
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/*
 * B-1 书房测试数据：只构造书房需要的 repos 结构（不联网、不读文件）。
 *
 * 故事：HSK 3 的考级学员。生词本跨三个级别（HSK 3 五个词、HSK 2 两个词、HSK 1 一个词），
 * 掌握度分布在没学 / 薄弱 / 已掌握三档；错题本有三个最近答错、还没掌握的考点；
 * 收藏三个（词、字、语法）。大纲里每课都有 newPointIds，「第 n 课学过 / 会学」和课顺序都从同一份数据来。
 */

/** 测试时钟的当前时间（与 FakeClock 的默认值一致）。 */
internal const val STUDYROOM_NOW = 1_795_600_000_000L

/** 一天的毫秒数（造到期时间用）。 */
internal const val STUDYROOM_DAY = 86_400_000L

internal fun studyRoomText(id: String, zh: String = id): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to id, Langs.ZH to zh)

internal fun studyRoomWord(
    id: String,
    hanzi: String,
    pinyin: String,
    meaning: String,
    level: Int = 3,
    topics: List<String> = emptyList(),
): KnowledgePoint.Word = KnowledgePoint.Word(
    id = id,
    level = level,
    hanzi = hanzi,
    pinyin = pinyin,
    meaning = studyRoomText(meaning),
    topicIds = topics,
)

internal fun studyRoomChar(id: String, char: String, pinyin: List<String>, level: Int = 3): KnowledgePoint.Char =
    KnowledgePoint.Char(id = id, level = level, char = char, pinyin = pinyin)

internal fun studyRoomTopic(id: String, idTitle: String, zhTitle: String): KnowledgePoint.Topic =
    KnowledgePoint.Topic(id = id, level = 3, title = studyRoomText(idTitle, zh = zhTitle))

internal fun studyRoomQtype(id: String, part: String, name: String, count: Int = 5): KnowledgePoint.QuestionType =
    KnowledgePoint.QuestionType(
        id = id,
        level = 3,
        part = part,
        name = studyRoomText(name),
        questionCount = count,
    )

/** 错题本「按题型」分组用的题型（听力 / 阅读 / 书写）。 */
internal fun studyRoomQtypes(): List<KnowledgePoint.QuestionType> = listOf(
    studyRoomQtype("Q-3-L1", "listening", "Mendengarkan"),
    studyRoomQtype("Q-3-R1", "reading", "Membaca"),
    studyRoomQtype("Q-3-W1", "writing", "Menulis"),
)

internal fun studyRoomGrammar(id: String, pattern: String, title: String): KnowledgePoint.Grammar =
    KnowledgePoint.Grammar(
        id = id,
        level = 3,
        pattern = pattern,
        title = studyRoomText(title),
        explain = studyRoomText("$title (penjelasan)"),
    )

/**
 * 考点：HSK 3 的五个词（与原型第 4–6 课同一组）、HSK 2 的两个词、HSK 1 的一个词，另有字和语法。
 * W-9「你好」没有任何作答，用来验证生词本只收 reps > 0 的考点。
 */
internal fun studyRoomPoints(): List<KnowledgePoint> = listOf(
    studyRoomWord("W-1", "菜", "cài", "sayur"),
    studyRoomWord("W-2", "点菜", "diǎncài", "memesan"),
    studyRoomWord("W-3", "辣", "là", "pedas", topics = listOf("T-3-饮食")),
    studyRoomWord("W-4", "便宜", "piányi", "murah", topics = listOf("T-3-购物")),
    studyRoomWord("W-5", "结账", "jiézhàng", "membayar", topics = listOf("T-3-购物")),
    studyRoomWord("W-6", "菜单", "càidān", "menu", level = 2),
    studyRoomWord("W-7", "服务员", "fúwùyuán", "pelayan", level = 2),
    studyRoomWord("W-8", "多少钱", "duōshao qián", "berapa harganya", level = 1),
    studyRoomWord("W-9", "你好", "nǐ hǎo", "halo", level = 1),
    studyRoomChar("C-1", "菜", listOf("cài")),
    studyRoomGrammar("G-1", "因为……所以……", "Sebab dan akibat"),
    studyRoomTopic("T-3-饮食", "Makan", "吃饭"),
    studyRoomTopic("T-3-购物", "Belanja", "购物"),
)

/** 掌握状态：reps > 0 的八个词（W-9 没有作答）+ 字 + 语法；错题三个（W-2 / W-3 / G-1）。 */
internal fun studyRoomStates(): Map<String, KnowledgeState> = mapOf(
    "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.85, reps = 5, due = STUDYROOM_NOW + 3 * STUDYROOM_DAY, updatedAt = STUDYROOM_NOW - 5_000),
    "W-2" to KnowledgeState(
        pointId = "W-2",
        mastery = 0.6,
        reps = 2,
        due = STUDYROOM_NOW + 2 * STUDYROOM_DAY,
        lastWrongItemId = "Q-2",
        lastReview = STUDYROOM_NOW - 2 * STUDYROOM_DAY,
        updatedAt = STUDYROOM_NOW - 300,
    ),
    "W-3" to KnowledgeState(
        pointId = "W-3",
        mastery = 0.3,
        reps = 4,
        due = STUDYROOM_NOW - STUDYROOM_DAY,
        lastWrongItemId = "Q-3",
        lastReview = STUDYROOM_NOW - 3 * STUDYROOM_DAY,
        updatedAt = STUDYROOM_NOW - 100,
    ),
    "W-4" to KnowledgeState(pointId = "W-4", mastery = 0.5, reps = 1, due = STUDYROOM_NOW + 5 * STUDYROOM_DAY, updatedAt = STUDYROOM_NOW - 9_000),
    "W-5" to KnowledgeState(pointId = "W-5", mastery = 0.2, reps = 1, due = STUDYROOM_NOW - 2 * STUDYROOM_DAY, lastReview = STUDYROOM_NOW - STUDYROOM_DAY, updatedAt = STUDYROOM_NOW - 7_000),
    "W-6" to KnowledgeState(pointId = "W-6", mastery = 0.9, reps = 3, updatedAt = STUDYROOM_NOW - 6_000),
    "W-7" to KnowledgeState(pointId = "W-7", mastery = 0.7, reps = 2, updatedAt = STUDYROOM_NOW - 8_000),
    "W-8" to KnowledgeState(pointId = "W-8", mastery = 0.95, reps = 6, updatedAt = STUDYROOM_NOW - 4_000),
    "C-1" to KnowledgeState(pointId = "C-1", mastery = 0.7, reps = 2, updatedAt = STUDYROOM_NOW - 6_500),
    "G-1" to KnowledgeState(
        pointId = "G-1",
        mastery = 0.5,
        reps = 2,
        lastWrongItemId = "Q-G1",
        lastReview = STUDYROOM_NOW - STUDYROOM_DAY,
        updatedAt = STUDYROOM_NOW - 200,
    ),
)

/**
 * 错题本「已复习」状态：在 [studyRoomStates] 上把「菜」补成最近答错、已经掌握（mastery 0.85）。
 * 用于 B-7 的两种状态与分组截图，不影响 B-1 的错题本基线数据。
 */
internal fun studyRoomReviewedStates(): Map<String, KnowledgeState> {
    val base = studyRoomStates()
    val reviewed = base.getValue("W-1").copy(
        lastWrongItemId = "Q-1",
        updatedAt = STUDYROOM_NOW - 10_000,
    )
    return base + ("W-1" to reviewed)
}

/** 大纲：HSK 3 两个单元五课；每课的 newPointIds 决定「第 n 课学过 / 会学」。 */
internal fun studyRoomOutline(): CourseOutline = CourseOutline(
    id = "hsk3",
    level = 3,
    units = listOf(
        CourseUnit(
            id = "U-3-1",
            order = 1,
            lessons = listOf(
                LessonOutline(id = "L-3-01", order = 1, newPointIds = listOf("W-1")),
                LessonOutline(id = "L-3-02", order = 2, newPointIds = listOf("W-2")),
                LessonOutline(id = "L-3-03", order = 3, newPointIds = listOf("W-3")),
                LessonOutline(id = "L-3-04", order = 4, newPointIds = listOf("W-4")),
            ),
        ),
        CourseUnit(
            id = "U-3-2",
            order = 2,
            lessons = listOf(LessonOutline(id = "L-3-05", order = 5, newPointIds = listOf("W-5", "G-1", "C-1"))),
        ),
    ),
)

/** 课进度：前四课已学完，第五课还没学（所以「结账」「语法」「字」显示「第 5 课会学」）。 */
internal fun studyRoomProgress(): List<LessonProgress> = listOf(
    LessonProgress(lessonId = "L-3-01", state = LessonStatus.DONE),
    LessonProgress(lessonId = "L-3-02", state = LessonStatus.DONE),
    LessonProgress(lessonId = "L-3-03", state = LessonStatus.DONE),
    LessonProgress(lessonId = "L-3-04", state = LessonStatus.DONE),
    LessonProgress(lessonId = "L-3-05", state = LessonStatus.AVAILABLE),
)

/** 可判分的题：主考点 [pointId]、题 [itemId]。 */
internal fun studyRoomItem(itemId: String, pointId: String, qtypeId: String? = null): Item = Item(
    id = itemId,
    type = "single_choice",
    primaryPointId = pointId,
    qtypeId = qtypeId,
    scoring = ScoringSpec(rule = "single"),
)

/** 展示类步骤（不可判分）：收藏「练这些」不应选它。 */
internal fun studyRoomShowItem(itemId: String, pointId: String): Item = Item(
    id = itemId,
    type = "sentence",
    primaryPointId = pointId,
)

/** 每课一道可判分的题（收藏「练这些」用），另有一道展示步骤证明会被跳过。 */
internal fun studyRoomLessons(): Map<String, CourseLesson> = mapOf(
    "L-3-01" to CourseLesson(
        id = "L-3-01",
        sections = listOf(
            LessonSection(
                kind = "words",
                items = listOf(
                    studyRoomShowItem("Q-show", "W-1"),
                    studyRoomItem("Q-1", "W-1", qtypeId = "Q-3-L1"),
                ),
            ),
        ),
    ),
    "L-3-02" to CourseLesson(
        id = "L-3-02",
        sections = listOf(LessonSection(kind = "words", items = listOf(studyRoomItem("Q-2", "W-2", qtypeId = "Q-3-L1")))),
    ),
    "L-3-03" to CourseLesson(
        id = "L-3-03",
        sections = listOf(LessonSection(kind = "words", items = listOf(studyRoomItem("Q-3", "W-3", qtypeId = "Q-3-R1")))),
    ),
    "L-3-04" to CourseLesson(
        id = "L-3-04",
        sections = listOf(LessonSection(kind = "words", items = listOf(studyRoomItem("Q-4", "W-4", qtypeId = "Q-3-R1")))),
    ),
    "L-3-05" to CourseLesson(
        id = "L-3-05",
        sections = listOf(
            LessonSection(
                kind = "grammar",
                items = listOf(
                    studyRoomItem("Q-G1", "G-1", qtypeId = "Q-3-W1"),
                    studyRoomItem("Q-C1", "C-1", qtypeId = "Q-3-W1"),
                ),
            ),
        ),
    ),
)

/** 复习题源：到期 1 题、错题 3 题（与学习页同一口径：n = 去重后的题数 = 3）。 */
internal class FakeReviewItems(
    private val due: List<String> = listOf("Q-3"),
    private val wrong: List<String> = listOf("Q-2", "Q-3", "Q-G1"),
) : ReviewItemSource {
    override suspend fun itemIds(source: String): List<String> = when (source) {
        "due" -> due
        "wrong" -> wrong
        else -> emptyList()
    }
}

/** 书房三本书（顺序与 shell 的注册顺序一致）。 */
internal fun studyRoomBooks(repos: Repositories, clock: Clock = Clock { STUDYROOM_NOW }): List<BookType> = listOf(
    MistakesBook(repos),
    WordsBook(repos, clock),
    FavoritesBook(repos),
)

/** 测试用的 repos：可自定义目标、考点、掌握状态、收藏、大纲、课内容与书架配置。 */
internal fun studyRoomRepositories(
    goal: Goal? = Goal(level = 3, purposes = listOf(Purpose.EXAM)),
    points: List<KnowledgePoint> = studyRoomPoints(),
    states: Map<String, KnowledgeState> = studyRoomStates(),
    qtypes: List<KnowledgePoint.QuestionType> = emptyList(),
    favorites: Set<String> = setOf("W-1", "C-1", "G-1"),
    outline: CourseOutline? = studyRoomOutline(),
    lessons: Map<String, CourseLesson> = studyRoomLessons(),
    progress: List<LessonProgress> = studyRoomProgress(),
    course: CourseSummary? = CourseSummary(id = "hsk3", level = 3, track = Purpose.EXAM),
    config: StudyRoomConfig = StudyRoomConfig.DEFAULT,
    /** 非空时 studyRoom.config() 抛这个异常（验证降级到内置默认书架）。 */
    configError: Throwable? = null,
    /** 非空时 study.knowledgeStates() 抛这个异常（验证书页 / 封面降级为空数据）。 */
    statesError: Throwable? = null,
    score: ScoreEstimate? = null,
): Repositories = Repositories(
    syllabus = FakeStudyRoomSyllabus(points, qtypes),
    courses = FakeStudyRoomCourses(course, outline, lessons),
    study = FakeStudyRoomStudy(MutableStateFlow(goal), states, favorites, progress, score, statesError),
    speech = FakeStudyRoomSpeech,
    settings = MemorySettings(UserSettings(currentCourseId = "hsk3")),
    studyRoom = object : StudyRoomRepository {
        override suspend fun config(): StudyRoomConfig {
            configError?.let { throw it }
            return config
        }
    },
)

private class FakeStudyRoomSyllabus(
    private val all: List<KnowledgePoint>,
    private val qtypes: List<KnowledgePoint.QuestionType> = emptyList(),
) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> =
        flowOf(all.filter { it.level == level })

    override suspend fun point(pointId: String): KnowledgePoint? = all.firstOrNull { it.id == pointId }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> all.firstOrNull { it.id == id } }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> =
        qtypes.filter { it.level == level }
}

private class FakeStudyRoomCourses(
    private val course: CourseSummary?,
    private val outline: CourseOutline?,
    private val lessons: Map<String, CourseLesson>,
) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = listOfNotNull(course)

    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? = course

    override suspend fun outline(courseId: String): CourseOutline = outline ?: CourseOutline(id = courseId, level = course?.level ?: 0)

    override suspend fun lesson(lessonId: String): CourseLesson = lessons[lessonId] ?: CourseLesson(id = lessonId)

    override suspend fun items(ids: List<String>): List<Item> =
        ids.mapNotNull { id -> lessons.values.flatMap { it.sections }.flatMap { it.items }.firstOrNull { it.id == id } }

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()

    override suspend fun paper(paperId: String): PaperContent = PaperContent(id = paperId, kind = "mock", level = 3)
}

private class FakeStudyRoomStudy(
    private val goalState: MutableStateFlow<Goal?>,
    states: Map<String, KnowledgeState>,
    favorites: Set<String>,
    progress: List<LessonProgress>,
    private val score: ScoreEstimate?,
    private val statesError: Throwable? = null,
) : StudyRepository {
    private val knowledgeState = MutableStateFlow(states)
    private val favoriteState = MutableStateFlow(favorites)
    private val progressState = MutableStateFlow(progress)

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

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> {
        statesError?.let { throw it }
        return knowledgeState
    }

    override suspend fun setFamiliar(pointId: String, familiar: Boolean) {
        val current = knowledgeState.value[pointId] ?: KnowledgeState(pointId = pointId)
        knowledgeState.value = knowledgeState.value + (pointId to current.copy(familiar = familiar))
    }

    override fun scoreEstimate(): Flow<ScoreEstimate?> = flowOf(score)

    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = emptyList()

    override suspend fun today(date: String): TodayPlan = TodayPlan(date = date, minutes = 0)

    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()

    override suspend fun dailySummaries(from: String, to: String): DailySummaries = DailySummaries()

    override suspend fun weeklyReport(week: String): WeeklyReport = WeeklyReport(week = week)

    override fun favorites(): Flow<Set<String>> = favoriteState

    override suspend fun setFavorite(pointId: String, on: Boolean) {
        favoriteState.value = if (on) favoriteState.value + pointId else favoriteState.value - pointId
    }
}

private object FakeStudyRoomSpeech : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment =
        SpeechAssessment(score = 0.0)

    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}
