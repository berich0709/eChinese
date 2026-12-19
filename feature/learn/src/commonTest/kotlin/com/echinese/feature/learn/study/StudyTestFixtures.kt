package com.echinese.feature.learn.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.MemorySettings
import com.echinese.core.data.api.NoResume
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.SectionOutline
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
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone

/*
 * XLG-CS-6 测试数据：学习页路线图需要的课程 / 大纲 / 字词 / 进度 / 断点，全部在内存里构造，不联网、不读文件。
 * 课程取自草图里的 HSK 1 · 问候与自我介绍（两个单元四课），另加一门 HSK 2 作为横向课程路线上的下一门。
 */

internal val JAKARTA: TimeZone = TimeZone.of("Asia/Jakarta")

internal fun localized(id: String, en: String, zh: String): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

internal fun learnWord(id: String, hanzi: String, pinyin: String): KnowledgePoint.Word =
    KnowledgePoint.Word(id = id, level = 1, hanzi = hanzi, pinyin = pinyin)

internal val testGoal = Goal(level = 1, examDate = "2027-03-16", dailyMinutes = 15)
internal val testExamGoal = testGoal.copy(purposes = listOf(Purpose.EXAM))
internal val testWorkGoal = testGoal.copy(purposes = listOf(Purpose.WORK))

internal val hsk1Course = CourseSummary(
    id = "hsk1",
    level = 1,
    track = Purpose.EXAM,
    title = localized(
        "Kursus HSK 1 · Sapaan dan perkenalan",
        "HSK 1 · Greetings and introductions",
        "HSK 1 · 问候与自我介绍",
    ),
    unitCount = 2,
    lessonCount = 4,
)

internal val hsk2Course = CourseSummary(
    id = "hsk2",
    level = 2,
    track = Purpose.EXAM,
    title = localized(
        "Kursus HSK 2 · Belanja dan angka",
        "HSK 2 · Shopping and numbers",
        "HSK 2 · 购物与数字",
    ),
    unitCount = 2,
    lessonCount = 4,
)

internal val testCourses: List<CourseSummary> = listOf(hsk1Course, hsk2Course)
internal val testCourse: CourseSummary = hsk1Course

internal val testLearnPoints: List<KnowledgePoint> = listOf(
    learnWord("kp_ni", "你", "nǐ"),
    learnWord("kp_hao", "好", "hǎo"),
    learnWord("kp_xie", "谢", "xiè"),
    learnWord("kp_zaijian", "再", "zài"),
    learnWord("kp_wo", "我", "wǒ"),
    learnWord("kp_jiao", "叫", "jiào"),
    learnWord("kp_shenme", "什么", "shénme"),
    learnWord("kp_mingzi", "名字", "míngzi"),
    learnWord("kp_pengyou", "朋友", "péngyou"),
    learnWord("kp_xuexiao", "学校", "xuéxiào"),
    learnWord("kp_shi", "是", "shì"),
    learnWord("kp_xuesheng", "学生", "xuésheng"),
    learnWord("kp_laoshi", "老师", "lǎoshī"),
    learnWord("kp_zhongguo", "中国", "Zhōngguó"),
    learnWord("kp_hanyu", "汉语", "Hànyǔ"),
    learnWord("kp_xuexi", "学习", "xuéxí"),
)

internal const val DONE_DEC_15: Long = 1_797_310_800_000L
internal const val DONE_DEC_16: Long = 1_797_397_200_000L
internal const val DONE_DEC_17: Long = 1_797_483_600_000L

private fun section(id: String, titleId: String, titleEn: String, titleZh: String, items: Int): SectionOutline =
    SectionOutline(
        kind = id,
        summary = localized(titleId, titleEn, titleZh),
        itemCount = items,
        estMinutes = items * 2,
    )

private fun learn(
    id: String,
    order: Int,
    title: LocalizedText,
    goals: List<LocalizedText>,
    points: List<String>,
    sections: List<SectionOutline>,
): LessonOutline = LessonOutline(
    id = id,
    order = order,
    title = title,
    newPointIds = points,
    estMinutes = sections.sumOf { it.estMinutes },
    sections = sections,
    goals = goals,
)

private val learnSection = section("se_learn", "Belajar", "Learn", "学一学", 2)
private val practiceSection = section("se_practice", "Latihan", "Practice", "练一练", 2)
private val readSection = section("se_read", "Baca", "Read", "读一读", 1)

internal val testOutline: CourseOutline = CourseOutline(
    id = "hsk1",
    level = 1,
    version = 1,
    goals = listOf(
        localized(
            "Bisa menyapa, berterima kasih, dan berpamitan dalam bahasa Mandarin",
            "Can greet, thank, and say goodbye in Chinese",
            "能用汉语打招呼、表示感谢和告别",
        ),
        localized(
            "Bisa memperkenalkan nama dan identitas diri",
            "Can introduce your name and identity",
            "能简单介绍自己的名字和身份",
        ),
    ),
    units = listOf(
        CourseUnit(
            id = "un_h1u1",
            order = 1,
            title = localized("Sapaan", "Greetings", "问候"),
            lessons = listOf(
                learn(
                    id = "ls_h1l1",
                    order = 1,
                    title = localized("Halo!", "Hello!", "你好！"),
                    goals = listOf(
                        localized(
                            "Bisa menyapa dengan 「你好」「您好」「你们好」",
                            "Can greet with 「你好」「您好」「你们好」",
                            "会用「你好」「您好」「你们好」打招呼",
                        ),
                        localized(
                            "Tahu kapan memakai 「您」",
                            "Know when to use 「您」",
                            "知道什么时候用「您」",
                        ),
                    ),
                    points = listOf("kp_ni", "kp_hao"),
                    sections = listOf(learnSection, practiceSection),
                ),
                learn(
                    id = "ls_h1l2",
                    order = 2,
                    title = localized("Terima kasih, sampai jumpa", "Thank you, goodbye", "谢谢，再见"),
                    goals = listOf(
                        localized(
                            "Bisa mengatakan 「谢谢」 dan 「不客气」",
                            "Can say 「谢谢」 and 「不客气」",
                            "会说「谢谢」和「不客气」",
                        ),
                        localized(
                            "Bisa berpamitan dengan 「再见」「明天见」",
                            "Can say goodbye with 「再见」「明天见」",
                            "会用「再见」「明天见」告别",
                        ),
                    ),
                    points = listOf("kp_xie", "kp_zaijian"),
                    sections = listOf(learnSection, practiceSection),
                ),
            ),
        ),
        CourseUnit(
            id = "un_h1u2",
            order = 2,
            title = localized("Perkenalan diri", "Introducing yourself", "自我介绍"),
            lessons = listOf(
                learn(
                    id = "ls_h1l3",
                    order = 1,
                    title = localized("Nama saya Wang Ming", "My name is Wang Ming", "我叫王明"),
                    goals = listOf(
                        localized(
                            "Bisa menyebut nama dengan 「我叫……」",
                            "Can say your name with 「我叫……」",
                            "会用「我叫……」说出自己的名字",
                        ),
                        localized(
                            "Bisa bertanya 「你叫什么名字？」",
                            "Can ask 「你叫什么名字？」",
                            "会问别人「你叫什么名字？」",
                        ),
                    ),
                    points = listOf("kp_wo", "kp_jiao", "kp_shenme", "kp_mingzi", "kp_pengyou", "kp_xuexiao"),
                    sections = listOf(
                        section("se_h1l3s1", "Belajar", "Learn", "学一学", 1),
                        section("se_h1l3s2", "Latihan", "Practice", "练一练", 2),
                        section("se_h1l3s3", "Baca", "Read", "读一读", 1),
                    ),
                ),
                learn(
                    id = "ls_h1l4",
                    order = 2,
                    title = localized("Saya pelajar", "I am a student", "我是学生"),
                    goals = listOf(
                        localized(
                            "Bisa memperkenalkan diri dengan 「是」",
                            "Can introduce yourself with 「是」",
                            "会用「是」介绍身份",
                        ),
                        localized(
                            "Bisa menyebut kewarganegaraan dan apa yang kamu pelajari",
                            "Can say which country you are from and what you study",
                            "会说自己是哪国人、学什么",
                        ),
                    ),
                    points = listOf(
                        "kp_shi", "kp_xuesheng", "kp_laoshi", "kp_zhongguo", "kp_hanyu", "kp_xuexi",
                    ),
                    sections = listOf(
                        section("se_h1l4s1", "Belajar", "Learn", "学一学", 1),
                        section("se_h1l4s2", "Latihan", "Practice", "练一练", 2),
                        section("se_h1l4s3", "Baca", "Read", "读一读", 1),
                    ),
                ),
            ),
        ),
    ),
)

internal val hsk2Outline: CourseOutline = CourseOutline(
    id = "hsk2",
    level = 2,
    version = 1,
    goals = listOf(localized("Bisa berbelanja dan menyebut angka", "Can shop and say numbers", "能购物和说数字")),
    units = listOf(
        CourseUnit(
            id = "un_h2u1",
            order = 1,
            title = localized("Belanja", "Shopping", "购物"),
            lessons = listOf(
                learn(
                    id = "ls_h2l1",
                    order = 1,
                    title = localized("Berapa harganya?", "How much is it?", "多少钱？"),
                    goals = listOf(localized("Bisa bertanya harga", "Can ask the price", "会问价格")),
                    points = listOf("kp_duoshao"),
                    sections = listOf(learnSection, practiceSection),
                ),
            ),
        ),
    ),
)

internal fun doneLesson(id: String, completedAt: Long = DONE_DEC_15): LessonProgress = LessonProgress(
    lessonId = id,
    sectionsDone = listOf("se_learn", "se_practice"),
    stars = 0,
    state = LessonStatus.DONE,
    completedAt = completedAt,
)

/** 正在学：第 1 单元学完，第 4 课学到「练一练」（第 4 课断点停在第二环节）。 */
internal val testProgress: List<LessonProgress> = listOf(
    doneLesson("ls_h1l1", DONE_DEC_15),
    doneLesson("ls_h1l2", DONE_DEC_15),
    doneLesson("ls_h1l3", DONE_DEC_16),
    LessonProgress(
        lessonId = "ls_h1l4",
        sectionsDone = listOf("se_h1l4s1"),
        state = LessonStatus.IN_PROGRESS,
    ),
)

/** 第 1 单元学完、第 3 课还没开始（单元学完的截图）。 */
internal val unitDoneProgress: List<LessonProgress> = listOf(
    doneLesson("ls_h1l1", DONE_DEC_15),
    doneLesson("ls_h1l2", DONE_DEC_15),
)

/** 整门课学完（第 4 课 12-17 学完）。 */
internal val allDoneProgress: List<LessonProgress> = listOf(
    doneLesson("ls_h1l1", DONE_DEC_15),
    doneLesson("ls_h1l2", DONE_DEC_15),
    doneLesson("ls_h1l3", DONE_DEC_16),
    doneLesson("ls_h1l4", DONE_DEC_17),
)

/** 组合出一套假仓库；参数覆盖课程路线、进度、断点、设置与失败态。 */
internal fun studyRepositories(
    goal: Goal? = testExamGoal,
    progress: List<LessonProgress> = testProgress,
    courses: List<CourseSummary> = testCourses,
    outlines: Map<String, CourseOutline> = mapOf("hsk1" to testOutline, "hsk2" to hsk2Outline),
    points: List<KnowledgePoint> = testLearnPoints,
    settings: SettingsRepository = MemorySettings(UserSettings(currentCourseId = hsk1Course.id)),
    resume: LessonResumeStore = NoResume,
    summaries: DailySummaries = DailySummaries(streakDays = 3),
    outlineFailure: (() -> Exception?)? = null,
    progressByCourse: Map<String, List<LessonProgress>>? = null,
): Repositories = Repositories(
    syllabus = FakeSyllabusRepository(points),
    courses = FakeCourseRepository(courses, outlines, outlineFailure),
    study = FakeStudyRepository(
        goal = goal,
        progressByCourse = progressByCourse ?: mapOf(hsk1Course.id to progress),
        summaries = summaries,
    ),
    speech = FakeSpeechRepository,
    settings = settings,
    resume = resume,
)

private class FakeCourseRepository(
    private val allCourses: List<CourseSummary>,
    private val outlines: Map<String, CourseOutline>,
    private val outlineFailure: (() -> Exception?)?,
) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = allCourses

    override suspend fun outline(courseId: String): CourseOutline {
        outlineFailure?.invoke()?.let { throw it }
        return outlines[courseId] ?: error("no outline for $courseId")
    }

    override suspend fun lesson(lessonId: String): CourseLesson = error("lesson() is not used by the study home")

    override suspend fun items(ids: List<String>): List<Item> = emptyList()

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()

    override suspend fun paper(paperId: String): PaperContent = error("paper() is not used by the study home")
}

private class FakeStudyRepository(
    goal: Goal?,
    progressByCourse: Map<String, List<LessonProgress>>,
    private val summaries: DailySummaries,
) : StudyRepository {
    private val goalState = MutableStateFlow(goal)
    private val progressStates = progressByCourse.mapValues { MutableStateFlow(it.value) }
    private val emptyProgress = MutableStateFlow(emptyList<LessonProgress>())
    private val knowledgeState = MutableStateFlow<Map<String, KnowledgeState>>(emptyMap())
    private val scoreState = MutableStateFlow<ScoreEstimate?>(null)
    private val favoriteState = MutableStateFlow<Set<String>>(emptySet())

    override fun goal(): MutableStateFlow<Goal?> = goalState
    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        PlacementResult(
            estimate = ScoreEstimate(level = 1, total = 0.0, totalMax = 200.0),
            startLessonId = "ls_h1l1",
        )

    override suspend fun lastPlacement(): PlacementResult? = null
    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = emptyList()

    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?): LessonProgress =
        LessonProgress(lessonId = lessonId)

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> =
        progressStates[courseId] ?: emptyProgress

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
    override suspend fun dailySummaries(from: String, to: String): DailySummaries = summaries
    override suspend fun weeklyReport(week: String): WeeklyReport = WeeklyReport(week = week)
    override fun favorites(): Flow<Set<String>> = favoriteState
    override suspend fun setFavorite(pointId: String, on: Boolean) = Unit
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
