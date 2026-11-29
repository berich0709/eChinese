package com.echinese.feature.practice.explore

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.syllabus.pointKindOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/*
 * RV-02 测试数据：探索页只用考纲（词 / 字 / 主题）与掌握状态，不联网、不读文件。
 * 数据照 HSK 3 演示内容：4 个主题、9 个词（5 个已掌握）、8 个汉字（4 个已掌握）；
 * 另有 HSK 2 的 1 个词 / 1 个字，用于级别切换；levels() 声明到 4 级但没有 4 级考点，
 * 用来验证「只显示有数据的级别」。
 */

internal val exploreGoal = Goal(level = 3, purposes = listOf("exam"))

private fun text(id: String, en: String, zh: String): LocalizedText =
    LocalizedText.of("id" to id, "en" to en, "zh" to zh)

internal fun exploreTopic(
    id: String,
    idTitle: String,
    enTitle: String,
    zhTitle: String,
    level: Int = 3,
): KnowledgePoint.Topic = KnowledgePoint.Topic(
    id = id,
    level = level,
    title = text(idTitle, enTitle, zhTitle),
)

internal fun exploreWord(
    id: String,
    hanzi: String,
    pinyin: String,
    meaning: String,
    enMeaning: String,
    zhMeaning: String,
    level: Int = 3,
    topicIds: List<String> = emptyList(),
): KnowledgePoint.Word = KnowledgePoint.Word(
    id = id,
    level = level,
    hanzi = hanzi,
    pinyin = pinyin,
    meaning = text(meaning, enMeaning, zhMeaning),
    topicIds = topicIds,
)

internal fun exploreChar(
    id: String,
    char: String,
    pinyin: String,
    level: Int = 3,
): KnowledgePoint.Char = KnowledgePoint.Char(
    id = id,
    level = level,
    char = char,
    pinyin = listOf(pinyin),
)

internal fun exploreTopics(): List<KnowledgePoint> = listOf(
    exploreTopic("T-3-自我介绍", "Perkenalan diri", "Self-introduction", "自我介绍"),
    exploreTopic("T-3-饮食", "Makan", "Eating out", "吃饭"),
    exploreTopic("T-3-出行", "Bepergian", "Getting around", "出行"),
    exploreTopic("T-3-购物", "Belanja", "Shopping", "购物"),
)

internal fun exploreWords(): List<KnowledgePoint> = listOf(
    exploreWord("W-名字", "名字", "míngzi", "nama", "name", "名字", topicIds = listOf("T-3-自我介绍")),
    exploreWord("W-认识", "认识", "rènshi", "mengenal", "to know", "认识", topicIds = listOf("T-3-自我介绍")),
    exploreWord("W-辣", "辣", "là", "pedas", "spicy", "辣", topicIds = listOf("T-3-饮食")),
    exploreWord("W-点菜", "点菜", "diǎncài", "memesan makanan", "to order food", "点菜", topicIds = listOf("T-3-饮食")),
    exploreWord("W-便宜", "便宜", "piányi", "murah", "cheap", "便宜", topicIds = listOf("T-3-购物")),
    exploreWord("W-贵", "贵", "guì", "mahal", "expensive", "贵", topicIds = listOf("T-3-购物")),
    exploreWord("W-出租车", "出租车", "chūzūchē", "taksi", "taxi", "出租车", topicIds = listOf("T-3-出行")),
    exploreWord("W-地铁", "地铁", "dìtiě", "kereta bawah tanah", "subway", "地铁", topicIds = listOf("T-3-出行")),
    exploreWord("W-票", "票", "piào", "tiket", "ticket", "票", topicIds = listOf("T-3-出行")),
    // HSK 2 的数据只用于级别切换（没有主题 → 进「其他」）。
    exploreWord("W-你好", "你好", "nǐhǎo", "halo", "hello", "你好", level = 2),
)

internal fun exploreChars(): List<KnowledgePoint> = listOf(
    exploreChar("C-名", "名", "míng"),
    exploreChar("C-字", "字", "zì"),
    exploreChar("C-辣", "辣", "là"),
    exploreChar("C-点", "点", "diǎn"),
    exploreChar("C-菜", "菜", "cài"),
    exploreChar("C-贵", "贵", "guì"),
    exploreChar("C-票", "票", "piào"),
    exploreChar("C-铁", "铁", "tiě"),
    exploreChar("C-你", "你", "nǐ", level = 2),
)

internal fun state(id: String, mastery: Double, familiar: Boolean = false): KnowledgeState =
    KnowledgeState(pointId = id, mastery = mastery, familiar = familiar)

internal fun exploreStates(): Map<String, KnowledgeState> = mapOf(
    "W-名字" to state("W-名字", 0.95),
    "W-认识" to state("W-认识", 0.55),
    "W-辣" to state("W-辣", 0.90),
    "W-点菜" to state("W-点菜", 0.40),
    "W-便宜" to state("W-便宜", 0.88),
    "W-贵" to state("W-贵", 0.25),
    "W-出租车" to state("W-出租车", 0.92),
    "W-地铁" to state("W-地铁", 0.65),
    "W-票" to state("W-票", 0.84),
    "C-名" to state("C-名", 0.90),
    "C-字" to state("C-字", 0.85),
    "C-辣" to state("C-辣", 0.95),
    "C-点" to state("C-点", 0.30),
    "C-菜" to state("C-菜", 0.70),
    "C-贵" to state("C-贵", 0.20),
    "C-票" to state("C-票", 0.82),
    "C-铁" to state("C-铁", 0.60),
)

/** 探索页的假仓库；[declaredLevels] 是 levels() 下发的级别（4 级没有考点，不应出现在切换列表）。 */
internal fun exploreRepositories(
    words: List<KnowledgePoint> = exploreWords(),
    chars: List<KnowledgePoint> = exploreChars(),
    topics: List<KnowledgePoint> = exploreTopics(),
    states: Map<String, KnowledgeState> = exploreStates(),
    goal: Goal? = exploreGoal,
    declaredLevels: List<Int> = listOf(1, 2, 3, 4),
): Repositories = Repositories(
    syllabus = FakeExploreSyllabus(words + chars + topics, declaredLevels),
    courses = FakeExploreCourses,
    study = FakeExploreStudy(goal, states),
    speech = FakeExploreSpeech,
)

private class FakeExploreSyllabus(
    private val all: List<KnowledgePoint>,
    private val declaredLevels: List<Int>,
) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = declaredLevels.map { level ->
        SyllabusLevel(level = level, wordCount = 0, grammarCount = 0)
    }

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(
        all.filter { point -> point.level == level && (kind == null || pointKindOf(point.id) == kind) },
    )

    override suspend fun point(pointId: String): KnowledgePoint? = all.firstOrNull { it.id == pointId }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> all.firstOrNull { it.id == id } }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private object FakeExploreCourses : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = emptyList()
    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? = null
    override suspend fun outline(courseId: String): CourseOutline = CourseOutline(id = courseId, level = 3)
    override suspend fun lesson(lessonId: String): CourseLesson = CourseLesson(id = lessonId)
    override suspend fun items(ids: List<String>): List<Item> = emptyList()
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()
    override suspend fun paper(paperId: String): PaperContent = PaperContent(id = paperId, kind = "mock", level = 3)
}

private class FakeExploreStudy(goal: Goal?, states: Map<String, KnowledgeState>) : StudyRepository {
    private val goalState = MutableStateFlow(goal)
    private val knowledgeState = MutableStateFlow(states)
    private val favoriteState = MutableStateFlow<Set<String>>(emptySet())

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

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> = flowOf(emptyList())

    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult = PaperResult(paperId = paperId, total = 0.0, atMs = finishedAt)

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> = knowledgeState

    override suspend fun setFamiliar(pointId: String, familiar: Boolean) {
        val current = knowledgeState.value[pointId] ?: KnowledgeState(pointId = pointId)
        knowledgeState.value = knowledgeState.value + (pointId to current.copy(familiar = familiar))
    }

    override fun scoreEstimate(): Flow<ScoreEstimate?> = flowOf(null)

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

private object FakeExploreSpeech : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment =
        SpeechAssessment(score = 0.0)

    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}
