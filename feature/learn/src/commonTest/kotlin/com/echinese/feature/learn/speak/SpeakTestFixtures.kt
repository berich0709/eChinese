package com.echinese.feature.learn.speak

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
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
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/*
 * 口语 Tab 的测试数据：只构造界面需要的数据结构，不联网、不读文件。
 * 课程大纲沿用演示内容 HSK 3（3 个单元 / 9 课，每单元一个话题、每课一个 dialogue 环节）。
 */

internal fun speakLocalized(id: String, en: String, zh: String): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

internal val speakGoal = Goal(level = 3, dailyMinutes = 10)

internal fun speakTopic(id: String, titleId: String, titleEn: String, titleZh: String): KnowledgePoint.Topic =
    KnowledgePoint.Topic(id = id, level = 3, title = speakLocalized(titleId, titleEn, titleZh))

internal val speakTopicPoints: List<KnowledgePoint> = listOf(
    speakTopic("T-3-自我介绍", "Perkenalan diri", "Self-introduction", "自我介绍"),
    speakTopic("T-3-饮食", "Makan", "Eating out", "吃饭"),
    speakTopic("T-3-出行", "Bepergian", "Getting around", "出行"),
)

internal val speakCourse = CourseSummary(
    id = "hsk3",
    level = 3,
    track = "exam",
    title = speakLocalized("Kursus HSK 3", "HSK 3 Course", "HSK 3 课程"),
    unitCount = 3,
    lessonCount = 9,
)

internal fun speakLesson(
    order: Int,
    titleId: String,
    titleEn: String,
    titleZh: String,
    sceneId: String,
    sceneEn: String,
    sceneZh: String,
    withDialogue: Boolean = true,
): LessonOutline = LessonOutline(
    id = "L-3-0$order",
    order = order,
    title = speakLocalized(titleId, titleEn, titleZh),
    scene = speakLocalized(sceneId, sceneEn, sceneZh),
    estMinutes = 21,
    sections = if (withDialogue) {
        listOf(
            SectionOutline(kind = SectionKind.DIALOGUE, itemCount = 2, estMinutes = 4),
            SectionOutline(kind = SectionKind.WORDS, itemCount = 3, estMinutes = 6),
        )
    } else {
        listOf(SectionOutline(kind = SectionKind.WORDS, itemCount = 3, estMinutes = 6))
    },
)

internal val speakOutline: CourseOutline = CourseOutline(
    id = "hsk3",
    level = 3,
    units = listOf(
        CourseUnit(
            id = "U-3-1",
            order = 1,
            title = speakLocalized("Perkenalan diri", "Self-introduction", "自我介绍"),
            topicIds = listOf("T-3-自我介绍"),
            lessons = listOf(
                speakLesson(
                    1, "Halo", "Hello", "你好",
                    "Hari pertama sekolah, dua siswa baru bertemu.",
                    "On the first day of school, two new classmates meet.",
                    "开学第一天，两个新同学第一次见面。",
                ),
                speakLesson(
                    2, "Nama saya Ani", "My name is Ani", "我叫安妮",
                    "Di kelas, guru menanyakan nama dan kebangsaan siswa.",
                    "In class, the teacher asks students' names and nationalities.",
                    "在教室，老师问学生的姓名和国籍。",
                ),
                speakLesson(
                    3, "Apakah kamu bisa bahasa Mandarin?", "Can you speak Chinese?", "你会说汉语吗",
                    "Dua teman berbicara tentang bahasa dan negara.",
                    "Two classmates talk about languages and countries.",
                    "两个同学聊语言和国籍。",
                ),
            ),
        ),
        CourseUnit(
            id = "U-3-2",
            order = 2,
            title = speakLocalized("Makan", "Eating out", "吃饭"),
            topicIds = listOf("T-3-饮食"),
            lessons = listOf(
                speakLesson(
                    4, "Di restoran", "At the restaurant", "在饭馆",
                    "Di restoran, memesan makanan: percakapan pelayan dan tamu.",
                    "Ordering at a restaurant: a waiter talks with a guest.",
                    "在饭馆点菜，服务员和客人对话。",
                ),
                speakLesson(
                    5, "Memesan makanan", "Ordering food", "点菜",
                    "Melihat menu dan memesan makanan serta minuman.",
                    "Looking at the menu and ordering food and drinks.",
                    "看菜单，点菜和饮料。",
                ),
                speakLesson(
                    6, "Membayar", "Paying the bill", "结账",
                    "Setelah makan, tamu membayar.",
                    "After the meal, the guest pays the bill.",
                    "吃完饭，客人结账。",
                ),
            ),
        ),
        CourseUnit(
            id = "U-3-3",
            order = 3,
            title = speakLocalized("Bepergian", "Getting around", "出行"),
            topicIds = listOf("T-3-出行"),
            lessons = listOf(
                speakLesson(
                    7, "Pergi ke bandara", "Going to the airport", "去机场",
                    "Menanyakan cara ke bandara dan membandingkan taksi dengan pesawat.",
                    "Asking how to get to the airport and comparing taxis with planes.",
                    "问怎么去机场，比较出租车和飞机。",
                ),
                speakLesson(
                    8, "Naik kereta bawah tanah", "Taking the subway", "坐地铁",
                    "Membahas MRT, kereta, dan pergi kerja.",
                    "Talking about the subway, trains and commuting.",
                    "聊地铁、火车和上班。",
                ),
                speakLesson(
                    9, "Di bank", "At the bank", "在银行",
                    "Menanyakan arah ke bank di jalan.",
                    "Asking the way to the bank on the street.",
                    "在路上问银行在哪儿。",
                ),
            ),
        ),
    ),
)

/** 组合出一套假仓库；[course] 为 null 时模拟这一级没有课程。 */
internal fun speakRepositories(
    goal: Goal? = speakGoal,
    course: CourseSummary? = speakCourse,
    courses: List<CourseSummary> = listOfNotNull(course),
    outline: CourseOutline = speakOutline,
    topics: List<KnowledgePoint> = speakTopicPoints,
): Repositories = Repositories(
    syllabus = FakeSpeakSyllabusRepository(topics),
    courses = FakeSpeakCourseRepository(courses, outline),
    study = FakeSpeakStudyRepository(goal),
    speech = FakeSpeakSpeechRepository,
)

private class FakeSpeakStudyRepository(goal: Goal?) : StudyRepository {
    private val goalState = MutableStateFlow(goal)
    private val progress = MutableStateFlow<List<LessonProgress>>(emptyList())

    override fun goal(): MutableStateFlow<Goal?> = goalState
    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        PlacementResult(
            estimate = ScoreEstimate(level = 3, total = 0.0, totalMax = 300.0, at = "2026-11-29"),
            startLessonId = "L-3-01",
        )

    override suspend fun lastPlacement(): PlacementResult? = null
    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = emptyList()
    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?): LessonProgress =
        LessonProgress(lessonId = lessonId)

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> = progress
    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult = PaperResult(paperId = paperId, total = 0.0, atMs = finishedAt)

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> = flowOf(emptyMap())
    override suspend fun setFamiliar(pointId: String, familiar: Boolean) = Unit
    override fun scoreEstimate(): Flow<ScoreEstimate?> = flowOf(null)
    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = emptyList()
    override suspend fun today(date: String): TodayPlan = TodayPlan(date = date, minutes = 0)
    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()
    override suspend fun dailySummaries(from: String, to: String): DailySummaries = DailySummaries()
    override suspend fun weeklyReport(week: String): WeeklyReport = WeeklyReport(week = week)
    override fun favorites(): Flow<Set<String>> = flowOf(emptySet())
    override suspend fun setFavorite(pointId: String, on: Boolean) = Unit
}

private class FakeSpeakCourseRepository(
    private val courses: List<CourseSummary>,
    private val outline: CourseOutline,
) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = courses
    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? =
        courses.firstOrNull { it.level == level }
    override suspend fun outline(courseId: String): CourseOutline = outline
    override suspend fun lesson(lessonId: String): CourseLesson = error("lesson() 不属于口语页")
    override suspend fun items(ids: List<String>): List<Item> = emptyList()
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()
    override suspend fun paper(paperId: String): PaperContent = error("paper() 不属于口语页")
}

private class FakeSpeakSyllabusRepository(private val topics: List<KnowledgePoint>) : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()
    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> =
        flowOf(topics.filter { it.level == level })
    override suspend fun point(pointId: String): KnowledgePoint? = topics.firstOrNull { it.id == pointId }
    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        ids.mapNotNull { id -> topics.firstOrNull { it.id == id } }
    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private object FakeSpeakSpeechRepository : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment =
        SpeechAssessment(score = 0.0)
    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}
