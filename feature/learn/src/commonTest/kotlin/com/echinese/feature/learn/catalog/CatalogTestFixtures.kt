package com.echinese.feature.learn.catalog

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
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
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.syllabus.Sentence
import com.echinese.core.model.syllabus.SentenceChar
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.course.UnitGuide
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/*
 * V-11 测试数据：课程目录（P06）与单元指南（P07）需要的 repos 结构，全部在内存里构造，不联网、不读文件。
 * 两页的截图与状态计算共用这一份：课程 2 个单元 / 6 课，前 3 课完成、第 4 课学到生词、后两课没开始。
 */

internal fun localized(id: String, en: String, zh: String): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

internal fun word(id: String, hanzi: String, pinyin: String): KnowledgePoint.Word =
    KnowledgePoint.Word(id = id, level = 3, hanzi = hanzi, pinyin = pinyin)

internal fun grammar(id: String, pattern: String, titleId: String, titleEn: String, titleZh: String): KnowledgePoint.Grammar =
    KnowledgePoint.Grammar(
        id = id,
        level = 3,
        pattern = pattern,
        title = localized(titleId, titleEn, titleZh),
    )

internal fun topic(id: String, titleId: String, titleEn: String, titleZh: String): KnowledgePoint.Topic =
    KnowledgePoint.Topic(id = id, level = 3, title = localized(titleId, titleEn, titleZh))

/** 逐字拼音：pinyin 与 text 等长，标点位置传空串（界面会跳过）。 */
internal fun sentence(text: String, pinyin: List<String>, translation: LocalizedText): Sentence {
    val chars = text.mapIndexed { index, c ->
        SentenceChar(c = c.toString(), pinyin = pinyin.getOrElse(index) { "" })
    }
    return Sentence(text = text, chars = chars, translation = translation, audio = MediaRef("tts:$text"))
}

internal fun knowledge(pointId: String, mastery: Double, familiar: Boolean = false): KnowledgeState =
    KnowledgeState(pointId = pointId, mastery = mastery, familiar = familiar)

internal val catalogCourse = CourseSummary(
    id = "hsk3",
    level = 3,
    title = localized("Kursus HSK 3", "HSK 3 Course", "HSK 3 课程"),
    unitCount = 2,
    lessonCount = 6,
)

private fun lesson(
    id: String,
    order: Int,
    titleId: String,
    titleEn: String,
    titleZh: String,
    sceneId: String,
    sceneEn: String,
    sceneZh: String,
    newPointIds: List<String>,
): LessonOutline = LessonOutline(
    id = id,
    order = order,
    title = localized(titleId, titleEn, titleZh),
    scene = localized(sceneId, sceneEn, sceneZh),
    newPointIds = newPointIds,
    estMinutes = 20,
    sections = SectionKind.ALL.map { kind -> SectionOutline(kind = kind, itemCount = 3, estMinutes = 4) },
)

internal val catalogSentences = listOf(
    sentence(
        text = "服务员，请给我菜单。",
        pinyin = listOf("fú", "wù", "yuán", "", "qǐng", "gěi", "wǒ", "cài", "dān", ""),
        translation = localized("Pelayan, tolong beri saya menu.", "Waiter, the menu please.", "服务员，请给我菜单。"),
    ),
    sentence(
        text = "我要一杯茶。",
        pinyin = listOf("wǒ", "yào", "yì", "bēi", "chá", ""),
        translation = localized("Saya mau segelas teh.", "I want a cup of tea.", "我要一杯茶。"),
    ),
    sentence(
        text = "一共多少钱？",
        pinyin = listOf("yí", "gòng", "duō", "shao", "qián", ""),
        translation = localized("Semuanya berapa?", "How much altogether?", "一共多少钱？"),
    ),
)

internal val catalogOutline = CourseOutline(
    id = "hsk3",
    level = 3,
    units = listOf(
        CourseUnit(
            id = "U-3-1",
            order = 1,
            title = localized("Bisa memperkenalkan diri", "Can introduce yourself", "能用中文介绍自己"),
            topicIds = listOf("T-3-自我介绍"),
            lessons = listOf(
                lesson(
                    id = "L-3-01",
                    order = 1,
                    titleId = "Halo",
                    titleEn = "Hello",
                    titleZh = "你好",
                    sceneId = "Hari pertama sekolah, dua siswa baru bertemu.",
                    sceneEn = "On the first day of school, two new classmates meet.",
                    sceneZh = "开学第一天，两个新同学见面。",
                    newPointIds = listOf("W-你好", "W-老师", "C-你"),
                ),
                lesson(
                    id = "L-3-02",
                    order = 2,
                    titleId = "Nama saya Ani",
                    titleEn = "My name is Ani",
                    titleZh = "我叫安妮",
                    sceneId = "Di kelas, guru menanyakan nama siswa.",
                    sceneEn = "In class, the teacher asks for names.",
                    sceneZh = "在教室里，老师问学生的名字。",
                    newPointIds = listOf("W-名字", "G-1-的-01"),
                ),
                lesson(
                    id = "L-3-03",
                    order = 3,
                    titleId = "Apakah kamu bisa bahasa Mandarin?",
                    titleEn = "Can you speak Chinese?",
                    titleZh = "你会说汉语吗",
                    sceneId = "Dua teman berbicara tentang bahasa.",
                    sceneEn = "Two friends talk about languages.",
                    sceneZh = "两个朋友聊语言。",
                    newPointIds = listOf("W-谢谢", "W-再见"),
                ),
            ),
        ),
        CourseUnit(
            id = "U-3-2",
            order = 2,
            title = localized("Bisa memesan makanan", "Can order food", "能在饭馆点菜"),
            topicIds = listOf("T-3-饮食"),
            guide = UnitGuide(
                keySentences = catalogSentences,
                pointIds = listOf(
                    "W-菜单",
                    "W-米饭",
                    "W-面条",
                    "W-杯",
                    "W-碗",
                    "W-服务员",
                    "W-想",
                    "W-要",
                    "W-一共",
                    "G-3-量词-01",
                    "G-3-想-01",
                ),
            ),
            testOutPaperId = "P-3-testout",
            lessons = listOf(
                lesson(
                    id = "L-3-04",
                    order = 4,
                    titleId = "Di restoran",
                    titleEn = "At the restaurant",
                    titleZh = "在饭馆",
                    sceneId = "Di restoran, memesan makanan.",
                    sceneEn = "Ordering food at a restaurant.",
                    sceneZh = "在饭馆点菜。",
                    newPointIds = listOf("W-菜单", "W-米饭", "W-碗", "G-3-量词-01"),
                ),
                lesson(
                    id = "L-3-05",
                    order = 5,
                    titleId = "Memesan makanan",
                    titleEn = "Ordering food",
                    titleZh = "点菜",
                    sceneId = "Melihat menu dan memesan makanan.",
                    sceneEn = "Reading the menu and ordering.",
                    sceneZh = "看菜单，点菜。",
                    newPointIds = listOf("W-茶", "W-钱"),
                ),
                lesson(
                    id = "L-3-06",
                    order = 6,
                    titleId = "Membayar",
                    titleEn = "Paying the bill",
                    titleZh = "结账",
                    sceneId = "Setelah makan, tamu membayar.",
                    sceneEn = "After the meal, the guest pays.",
                    sceneZh = "吃完饭，客人结账。",
                    newPointIds = listOf("W-服务员", "G-3-想-01"),
                ),
            ),
        ),
    ),
)

internal val catalogProgress: List<LessonProgress> = listOf(
    LessonProgress(
        lessonId = "L-3-01",
        sectionsDone = SectionKind.ALL,
        stars = 3,
        state = LessonStatus.DONE,
        completedAt = 1_795_000_000_000,
    ),
    LessonProgress(
        lessonId = "L-3-02",
        sectionsDone = SectionKind.ALL,
        stars = 3,
        state = LessonStatus.DONE,
        completedAt = 1_795_000_100_000,
    ),
    LessonProgress(
        lessonId = "L-3-03",
        sectionsDone = SectionKind.ALL,
        stars = 3,
        state = LessonStatus.DONE,
        completedAt = 1_795_000_200_000,
    ),
    LessonProgress(
        lessonId = "L-3-04",
        sectionsDone = listOf(SectionKind.DIALOGUE, SectionKind.WORDS),
        state = LessonStatus.IN_PROGRESS,
    ),
)

internal val catalogKnowledge: Map<String, KnowledgeState> = listOf(
    knowledge("W-你好", 0.9),
    knowledge("W-老师", 0.85),
    knowledge("C-你", 1.0, familiar = true),
    knowledge("W-名字", 0.9),
    knowledge("G-1-的-01", 0.3),
    knowledge("W-谢谢", 1.0),
    knowledge("W-再见", 0.8),
    knowledge("W-菜单", 0.95),
    knowledge("W-米饭", 0.85),
    knowledge("W-碗", 0.4),
    knowledge("G-3-量词-01", 0.2),
).associateBy { it.pointId }

internal val catalogPoints: List<KnowledgePoint> = listOf(
    topic("T-3-自我介绍", "Perkenalan diri", "Self-introduction", "自我介绍"),
    topic("T-3-饮食", "Makan", "Eating out", "吃饭"),
    word("W-菜单", "菜单", "càidān"),
    word("W-米饭", "米饭", "mǐfàn"),
    word("W-面条", "面条", "miàntiáo"),
    word("W-杯", "杯", "bēi"),
    word("W-碗", "碗", "wǎn"),
    word("W-服务员", "服务员", "fúwùyuán"),
    word("W-想", "想", "xiǎng"),
    word("W-要", "要", "yào"),
    word("W-一共", "一共", "yígòng"),
    grammar(
        id = "G-3-量词-01",
        pattern = "数词 + 量词 + 名词",
        titleId = "Angka + kata penggolong + kata benda",
        titleEn = "Number + measure word + noun",
        titleZh = "一 + 量词 + 名词",
    ),
    grammar(
        id = "G-3-想-01",
        pattern = "主语 + 想 + 动词 + 名词",
        titleId = "想 + kata kerja",
        titleEn = "想 + verb",
        titleZh = "想 + 动词",
    ),
)

/** 组合出一套假仓库；[outline] 传 null 模拟大纲请求失败。 */
internal fun catalogRepositories(
    course: CourseSummary? = catalogCourse,
    outline: CourseOutline? = catalogOutline,
    progress: List<LessonProgress> = catalogProgress,
    states: Map<String, KnowledgeState> = catalogKnowledge,
    points: List<KnowledgePoint> = catalogPoints,
    favorites: Set<String> = emptySet(),
): Repositories = Repositories(
    syllabus = FakeCatalogSyllabus(points),
    courses = FakeCatalogCourses(course, outline),
    study = FakeCatalogStudy(progress, states, favorites),
    speech = FakeCatalogSpeech,
)

private class FakeCatalogCourses(
    private val course: CourseSummary?,
    private val outline: CourseOutline?,
) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = listOfNotNull(course)
    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? = course?.takeIf { it.level == level }
    override suspend fun outline(courseId: String): CourseOutline =
        outline ?: error("outline unavailable")

    override suspend fun lesson(lessonId: String): CourseLesson = error("lesson() is not used by catalog screens")
    override suspend fun items(ids: List<String>): List<Item> = emptyList()
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()
    override suspend fun paper(paperId: String): PaperContent = error("paper() is not used by catalog screens")
}

private class FakeCatalogSyllabus(private val points: List<KnowledgePoint>) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()
    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(points)
    override suspend fun point(pointId: String): KnowledgePoint? = points.firstOrNull { it.id == pointId }
    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> points.firstOrNull { it.id == id } }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private class FakeCatalogStudy(
    progress: List<LessonProgress>,
    states: Map<String, KnowledgeState>,
    favorites: Set<String>,
) : StudyRepository {
    private val progressState = MutableStateFlow(progress)
    private val knowledgeState = MutableStateFlow(states)
    private val goalState = MutableStateFlow<Goal?>(null)
    private val scoreState = MutableStateFlow<ScoreEstimate?>(null)
    private val favoriteState = MutableStateFlow(favorites)

    override fun goal(): MutableStateFlow<Goal?> = goalState
    override suspend fun setGoal(goal: Goal) = Unit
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
    override suspend fun today(date: String): TodayPlan = TodayPlan(date = date, minutes = 0)
    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()
    override suspend fun dailySummaries(from: String, to: String): DailySummaries = DailySummaries()
    override suspend fun weeklyReport(week: String): WeeklyReport = WeeklyReport(week = week)
    override fun favorites(): Flow<Set<String>> = favoriteState
    override suspend fun setFavorite(pointId: String, on: Boolean) {
        favoriteState.value = if (on) favoriteState.value + pointId else favoriteState.value - pointId
    }
}

private object FakeCatalogSpeech : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment =
        SpeechAssessment(score = 0.0)

    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}
