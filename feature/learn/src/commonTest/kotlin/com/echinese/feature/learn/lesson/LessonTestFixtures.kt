package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.MemoryAccount
import com.echinese.core.data.api.PlayRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Paper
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
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/*
 * 课时页测试数据：只实现课时页用到的几个仓库方法，不联网、不读文件。
 * play 固定返回测试提供的课时；courses.outline 提供副标题与「下一课」的大纲；
 * study 的连续天数 / 课进度按用例覆盖。
 */

internal fun lessonText(id: String, en: String, zh: String): LocalizedText =
    LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

/** 只有一课（可选下一课）的课程大纲；副标题用单元标题 + 本课标题。 */
internal fun lessonOutline(
    courseId: String = "hsk2",
    lessonId: String,
    nextLessonId: String? = null,
    unitTitle: LocalizedText = lessonText("Di restoran", "At the restaurant", "在饭馆"),
    lessonTitle: LocalizedText = lessonText("Memesan", "Ordering", "点菜"),
    sections: List<SectionOutline> = emptyList(),
): CourseOutline = CourseOutline(
    id = courseId,
    level = 3,
    units = listOf(
        CourseUnit(
            id = "unit-1",
            order = 1,
            title = unitTitle,
            lessons = buildList {
                add(LessonOutline(id = lessonId, order = 1, title = lessonTitle, sections = sections))
                nextLessonId?.let { id ->
                    add(
                        LessonOutline(
                            id = id,
                            order = 2,
                            title = lessonText("Memesan minuman", "Ordering drinks", "点饮料"),
                        ),
                    )
                }
            },
        ),
    ),
)

internal fun lessonProgressDone(
    lessonId: String,
    sections: List<String> = SectionKind.ALL,
): LessonProgress = LessonProgress(
    lessonId = lessonId,
    sectionsDone = sections,
    stars = 3,
    state = LessonStatus.DONE,
)

/** 课时页测试容器：一个假 play + 可选大纲 + 假学习记录；其余仓库用最小实现。 */
internal fun lessonRepositories(
    lesson: Lesson,
    outline: CourseOutline? = null,
    study: StudyRepository = FakeLessonStudy(),
    account: AccountRepository = MemoryAccount(),
): Repositories = Repositories(
    syllabus = FakeLessonSyllabus,
    courses = FakeLessonCourses(outline),
    study = study,
    speech = FakeLessonSpeech,
    play = FakeLessonPlay(lesson),
    account = account,
)

private class FakeLessonPlay(private val lesson: Lesson?) : PlayRepository {
    override suspend fun lesson(playId: String): Lesson? = lesson
    override suspend fun paper(paperId: String): Paper? = null
}

private class FakeLessonCourses(private val outline: CourseOutline?) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = emptyList()
    override suspend fun outline(courseId: String): CourseOutline =
        outline ?: CourseOutline(id = courseId, level = 3)
    override suspend fun lesson(lessonId: String): CourseLesson = error("课时页不从内容仓库取课")
    override suspend fun items(ids: List<String>): List<Item> = emptyList()
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()
    override suspend fun paper(paperId: String): PaperContent = error("课时页不取试卷")
}

private object FakeLessonSyllabus : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()
    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flowOf(emptyList())
    override suspend fun point(pointId: String): KnowledgePoint? = null
    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> = emptyList()
    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private object FakeLessonSpeech : SpeechRepository {
    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray) =
        SpeechAssessment(score = 0.0)
    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) = Unit
}

/**
 * 课时页用到的学习记录：[progress] 决定环节是否已经完成（完成页最多等 1.5s），
 * [summaries] 是完成页的连续天数；[hangSummaries] 让完成页停在保存态（Completing 截图用）。
 */
internal class FakeLessonStudy(
    private val progress: List<LessonProgress> = emptyList(),
    private val summaries: DailySummaries = DailySummaries(streakDays = 12),
    private val estimate: ScoreEstimate? = null,
    private val states: Map<String, KnowledgeState> = emptyMap(),
    private val plan: TodayPlan? = null,
    private val hangSummaries: Boolean = false,
) : StudyRepository {
    /** dailySummaries 的调用次数：验证完成页数据只取一次（重做复用）。 */
    var summaryCalls: Int = 0
        private set

    private val goalState = MutableStateFlow<Goal?>(null)
    private val scoreState = MutableStateFlow(estimate)
    private val progressState = MutableStateFlow(progress)
    private val knowledgeState = MutableStateFlow(states)
    private val favoriteState = MutableStateFlow<Set<String>>(emptySet())

    override fun goal(): MutableStateFlow<Goal?> = goalState
    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult =
        PlacementResult(
            estimate = estimate ?: ScoreEstimate(level = 3, total = 0.0, totalMax = 300.0),
            startLessonId = "",
        )

    override suspend fun lastPlacement(): PlacementResult? = null
    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = emptyList()

    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?) =
        LessonProgress(lessonId = lessonId, sectionsDone = listOf(sectionKind))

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
    override suspend fun today(date: String): TodayPlan = plan ?: TodayPlan(date = date, minutes = 0)
    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()

    override suspend fun dailySummaries(from: String, to: String): DailySummaries {
        summaryCalls += 1
        if (hangSummaries) awaitCancellation()
        return summaries
    }

    override suspend fun weeklyReport(week: String): WeeklyReport = WeeklyReport(week = week)
    override fun favorites(): Flow<Set<String>> = favoriteState
    override suspend fun setFavorite(pointId: String, on: Boolean) = Unit
}
