package com.echinese.feature.practice.points

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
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
import com.echinese.core.model.syllabus.PosLevel
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.course.LessonSection
import com.echinese.core.model.syllabus.Sentence
import com.echinese.core.model.syllabus.SentenceChar
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.syllabus.StrokeShape
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import com.echinese.core.model.syllabus.pointKindOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone

/*
 * V-14 测试数据：只构造知识库与词条需要的 repos 数据结构（不联网、不读文件）。
 * 内容照原型 P18 / P19：碗 wǎn（35%）、杯 bēi（63%）、菜单 càidān（80%）、服务员 fúwùyuán（72%）、
 * 一共 yígòng（20%）；语法「因为……所以……」；字「碗」的部件「石 / 宛」。
 * 大纲里每课都有 newPointIds，所属课与「练这些」的题都从同一份数据里找。
 */

/** 设备时区（印尼 WIB）：下次复习的日历日按它算。 */
internal val POINTS_JAKARTA: TimeZone = TimeZone.of("Asia/Jakarta")

/** 与 FakeClock 的默认时间一致（1_795_600_000_000）。 */
internal const val POINTS_NOW = 1_795_600_000_000L

/** 一天的毫秒数（测试里造到期时间用）。 */
internal const val DAY_MS = 86_400_000L

internal fun idText(id: String, zh: String = id): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to id, Langs.ZH to zh)

internal fun testWord(
    id: String,
    hanzi: String,
    pinyin: String,
    meaning: String,
    pos: List<String> = emptyList(),
    charIds: List<String> = emptyList(),
    examples: List<Sentence> = emptyList(),
    collocations: List<String> = emptyList(),
    audio: MediaRef? = null,
    level: Int = 3,
): KnowledgePoint.Word = KnowledgePoint.Word(
    id = id,
    level = level,
    hanzi = hanzi,
    pinyin = pinyin,
    meaning = idText(meaning),
    pos = pos.map { PosLevel(pos = it) },
    audio = audio,
    examples = examples,
    collocations = collocations,
    charIds = charIds,
)

internal fun testChar(
    id: String,
    char: String,
    pinyin: List<String>,
    readLevel: Int? = null,
    writeLevel: Int? = null,
    components: List<String> = emptyList(),
    strokes: List<StrokeShape> = emptyList(),
): KnowledgePoint.Char = KnowledgePoint.Char(
    id = id,
    level = 3,
    char = char,
    pinyin = pinyin,
    readLevel = readLevel,
    writeLevel = writeLevel,
    strokeOrder = strokes,
    componentIds = components,
)

/** 「口」的笔顺：竖 → 横折 → 横，与 points-hsk3.json / L-3-04 的 stroke_trace 数据一致。 */
internal fun kouStrokes(): List<StrokeShape> = listOf(
    StrokeShape(
        name = "竖",
        path = "M28 22V82",
        median = listOf(listOf(28f, 22f), listOf(28f, 52f), listOf(28f, 82f)),
    ),
    StrokeShape(
        name = "横折",
        path = "M28 22H76V82",
        median = listOf(listOf(28f, 22f), listOf(52f, 22f), listOf(76f, 22f), listOf(76f, 52f), listOf(76f, 82f)),
    ),
    StrokeShape(
        name = "横",
        path = "M28 82H76",
        median = listOf(listOf(28f, 82f), listOf(52f, 82f), listOf(76f, 82f)),
    ),
)

internal fun testGrammar(
    id: String,
    pattern: String,
    title: String,
    explain: String,
    contrast: String,
    pitfalls: List<Pair<String, String>> = emptyList(),
    examples: List<Sentence> = emptyList(),
): KnowledgePoint.Grammar = KnowledgePoint.Grammar(
    id = id,
    level = 3,
    title = idText(title),
    pattern = pattern,
    explain = idText(explain),
    localContrast = idText(contrast),
    pitfalls = pitfalls.map { (wrong, right) ->
        com.echinese.core.model.syllabus.Pitfall(wrong = wrong, right = right, note = idText("perhatikan"))
    },
    examples = examples,
)

/** 一句话：按「字 + 拼音」的配对生成逐字数据；[pointChar] 那一格挂 [pointId]，并进 highlight。 */
internal fun testSentence(
    chars: List<Pair<String, String>>,
    translation: String,
    pointChar: String = "",
    pointId: String = "",
    audio: Boolean = true,
): Sentence = Sentence(
    text = chars.joinToString("") { it.first },
    chars = chars.map { (c, pinyin) ->
        SentenceChar(
            c = c,
            pinyin = pinyin,
            pointId = pointId.takeIf { pointChar.isNotEmpty() && c == pointChar },
        )
    },
    translation = idText(translation),
    audio = if (audio) MediaRef("https://cdn.example/audio/${chars.joinToString("") { it.first }}.mp3") else null,
    highlight = listOfNotNull(pointId.takeIf { pointChar.isNotEmpty() }),
)

/** 原型 P19 的例句：我要一碗米饭。 */
internal fun bowlSentence(): Sentence = testSentence(
    chars = listOf(
        "我" to "wǒ",
        "要" to "yào",
        "一" to "yī",
        "碗" to "wǎn",
        "米" to "mǐ",
        "饭" to "fàn",
        "。" to "",
    ),
    translation = "Saya mau semangkuk nasi.",
    pointChar = "碗",
    pointId = "W-1",
)

/** 语法的例句：因为下雨，所以我没去。 */
internal fun grammarSentence(): Sentence = testSentence(
    chars = listOf(
        "因" to "yīn",
        "为" to "wèi",
        "下" to "xià",
        "雨" to "yǔ",
        "，" to "",
        "所" to "suǒ",
        "以" to "yǐ",
        "我" to "wǒ",
        "没" to "méi",
        "去" to "qù",
        "。" to "",
    ),
    translation = "Karena hujan, saya tidak pergi.",
)

internal fun pointsWords(): List<KnowledgePoint> = listOf(
    testWord(
        id = "W-1",
        hanzi = "碗",
        pinyin = "wǎn",
        meaning = "mangkuk",
        pos = listOf("量词"),
        charIds = listOf("C-1"),
        examples = listOf(bowlSentence()),
        collocations = listOf("一碗米饭", "一碗面", "两碗汤"),
        audio = MediaRef("https://cdn.example/audio/wan3.mp3"),
    ),
    testWord(id = "W-2", hanzi = "杯", pinyin = "bēi", meaning = "gelas", pos = listOf("量词", "名词")),
    testWord(id = "W-3", hanzi = "菜单", pinyin = "càidān", meaning = "menu", pos = listOf("名词")),
    testWord(id = "W-4", hanzi = "服务员", pinyin = "fúwùyuán", meaning = "pelayan", pos = listOf("名词")),
    testWord(id = "W-5", hanzi = "一共", pinyin = "yígòng", meaning = "semuanya", pos = listOf("副词")),
)

/** 低级别收藏：HSK 3 学员收藏了 HSK 2 的「你好」，收藏页必须跨级别显示。 */
internal const val LOW_LEVEL_WORD_ID = "W-6"

internal fun lowLevelWord(): KnowledgePoint.Word = testWord(
    id = LOW_LEVEL_WORD_ID,
    hanzi = "你好",
    pinyin = "nǐ hǎo",
    meaning = "halo",
    level = 2,
)

internal fun pointsChars(): List<KnowledgePoint> = listOf(
    testChar("C-1", "碗", listOf("wǎn"), readLevel = 1, writeLevel = 2, components = listOf("C-2", "C-3")),
    testChar("C-2", "石", listOf("shí")),
    testChar("C-3", "宛", listOf("wǎn")),
    testChar("C-4", "杯", listOf("bēi"), readLevel = 2, writeLevel = 1),
    testChar("C-5", "菜", listOf("cài")),
    testChar("C-6", "口", listOf("kǒu"), readLevel = 1, writeLevel = 1, strokes = kouStrokes()),
)

internal fun pointsGrammar(): List<KnowledgePoint> = listOf(
    testGrammar(
        id = "G-1",
        pattern = "因为……所以……",
        title = "Sebab dan akibat",
        explain = "Pakai 因为 di depan sebab dan 所以 di depan akibat.",
        contrast = "Dalam bahasa Indonesia cukup pakai «karena», 所以 boleh dihilangkan.",
        pitfalls = listOf("因为我没去，所以下雨了。" to "因为下雨，所以我没去。"),
        examples = listOf(grammarSentence()),
    ),
    testGrammar(
        id = "G-2",
        pattern = "一边……一边……",
        title = "Dua kegiatan bersamaan",
        explain = "Dua kegiatan yang berlangsung bersamaan.",
        contrast = "Setara dengan «sambil» dalam bahasa Indonesia.",
    ),
)

/** 大纲：4 课 + 第二单元 1 课；每课的 newPointIds 决定「所属课」与课筛选。 */
internal fun pointsOutline(): CourseOutline = CourseOutline(
    id = "hsk3",
    level = 3,
    units = listOf(
        CourseUnit(
            id = "U-3-1",
            order = 1,
            lessons = listOf(
                LessonOutline(id = "L-3-01", order = 1, newPointIds = listOf("W-2", "C-4")),
                LessonOutline(id = "L-3-02", order = 2, newPointIds = listOf("W-3", "G-1")),
                LessonOutline(id = "L-3-03", order = 3, newPointIds = listOf("W-4", "W-5", "C-5")),
                LessonOutline(id = "L-3-04", order = 4, newPointIds = listOf("W-1", "C-1")),
            ),
        ),
        CourseUnit(
            id = "U-3-2",
            order = 2,
            lessons = listOf(LessonOutline(id = "L-3-05", order = 5, newPointIds = listOf("G-2"))),
        ),
    ),
)

/** 可判分的题：主考点 [pointId]、题 [itemId]。 */
internal fun testPointItem(itemId: String, pointId: String): Item = Item(
    id = itemId,
    type = "single_choice",
    primaryPointId = pointId,
    scoring = ScoringSpec(rule = "single"),
)

/** 展示类步骤（不可判分）：练这些不应该选它。 */
internal fun testShowItem(itemId: String, pointId: String): Item = Item(
    id = itemId,
    type = "sentence",
    primaryPointId = pointId,
)

internal fun testLesson(lessonId: String, items: List<Item>): CourseLesson = CourseLesson(
    id = lessonId,
    sections = listOf(LessonSection(kind = "words", items = items)),
)

/** 每课一道可判分的题，另有展示步骤证明会被跳过。 */
internal fun pointsLessons(): Map<String, CourseLesson> = mapOf(
    "L-3-01" to testLesson("L-3-01", listOf(testShowItem("Q-demo", "W-2"), testPointItem("Q-2", "W-2"))),
    "L-3-02" to testLesson("L-3-02", listOf(testPointItem("Q-3", "W-3"), testPointItem("Q-G1", "G-1"))),
    "L-3-03" to testLesson("L-3-03", listOf(testPointItem("Q-4", "W-4"), testPointItem("Q-5", "W-5"))),
    "L-3-04" to testLesson("L-3-04", listOf(testPointItem("Q-1", "W-1"))),
    "L-3-05" to testLesson("L-3-05", listOf(testPointItem("Q-G2", "G-2"))),
)

/** 与原型 P18 一致的掌握度：碗 35%、杯 63%、菜单 80%、服务员 72%、一共 20%；语法 55%、字 90%。 */
internal fun pointsStates(dueAt: Long = POINTS_NOW + 2 * DAY_MS): Map<String, KnowledgeState> = mapOf(
    "W-1" to KnowledgeState(
        pointId = "W-1",
        mastery = 0.35,
        due = dueAt,
        reps = 4,
        lastReview = POINTS_NOW - DAY_MS,
        lastWrongItemId = "Q-9",
    ),
    "W-2" to KnowledgeState(pointId = "W-2", mastery = 0.63, due = POINTS_NOW + 5 * DAY_MS),
    "W-3" to KnowledgeState(pointId = "W-3", mastery = 0.80),
    "W-4" to KnowledgeState(pointId = "W-4", mastery = 0.72, due = POINTS_NOW + DAY_MS),
    "W-5" to KnowledgeState(pointId = "W-5", mastery = 0.20, due = POINTS_NOW - DAY_MS),
    "G-1" to KnowledgeState(pointId = "G-1", mastery = 0.55, due = POINTS_NOW + 3 * DAY_MS, reps = 2),
    "C-1" to KnowledgeState(pointId = "C-1", mastery = 0.90),
)

/** 截图数据：词 / 字 / 语法三类 + 掌握度 + 收藏（碗、语法、HSK 2 的「你好」）。 */
internal fun fullPointsRepositories(): Repositories = pointsRepositories(
    words = pointsWords() + listOf(lowLevelWord()),
    chars = pointsChars(),
    grammar = pointsGrammar(),
    states = pointsStates(),
    favorites = setOf("W-1", "G-1", LOW_LEVEL_WORD_ID),
)

/** 测试数据：可自定义考点、掌握状态、收藏、大纲与课程内容。 */
internal fun pointsRepositories(
    words: List<KnowledgePoint> = emptyList(),
    chars: List<KnowledgePoint> = emptyList(),
    grammar: List<KnowledgePoint> = emptyList(),
    states: Map<String, KnowledgeState> = emptyMap(),
    favorites: Set<String> = emptySet(),
    outline: CourseOutline = pointsOutline(),
    lessons: Map<String, CourseLesson> = pointsLessons(),
    course: CourseSummary? = CourseSummary(id = "hsk3", level = 3),
): Repositories = Repositories(
    syllabus = FakePointsSyllabus(words + chars + grammar),
    courses = FakePointsCourses(course, outline, lessons),
    study = FakePointsStudy(states, favorites),
    speech = FakePointsSpeech,
)

private class FakePointsSyllabus(private val all: List<KnowledgePoint>) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(
        all.filter { point -> point.level == level && (kind == null || pointKindOf(point.id) == kind) },
    )

    override suspend fun point(pointId: String): KnowledgePoint? = all.firstOrNull { it.id == pointId }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> all.firstOrNull { it.id == id } }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private class FakePointsCourses(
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

private class FakePointsStudy(
    states: Map<String, KnowledgeState>,
    favorites: Set<String>,
) : StudyRepository {
    private val goalState = MutableStateFlow<Goal?>(null)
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

    override suspend fun setFamiliar(pointId: String, familiar: Boolean) {
        val current = knowledgeState.value[pointId] ?: KnowledgeState(pointId = pointId)
        knowledgeState.value = knowledgeState.value + (pointId to current.copy(familiar = familiar))
    }

    override fun scoreEstimate(): Flow<ScoreEstimate?> = scoreState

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

private object FakePointsSpeech : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment =
        SpeechAssessment(score = 0.0)

    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}
