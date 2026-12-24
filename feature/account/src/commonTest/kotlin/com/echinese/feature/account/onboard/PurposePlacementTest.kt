package com.echinese.feature.account.onboard

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.mock.MockSpeechRepository
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperGroup
import com.echinese.core.model.course.PaperPart
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 3 种学习目的分别命中对应定级卷，且定级结果在目标级缺课时回退到最接近已上线课程。 */
class PurposePlacementTest {
    @Test
    fun 三种学习目的分别匹配对应的定级试卷() = runBlocking {
        val repos = reposWith(goal = Goal(level = 3, purposes = listOf(Purpose.WORK)))

        val workRoute = placementLessonRoute(repos, level = 3, purpose = Purpose.WORK)
        val dailyRoute = placementLessonRoute(repos, level = 3, purpose = Purpose.DAILY)
        val examRoute = placementLessonRoute(repos, level = 3, purpose = Purpose.EXAM)

        assertNotNull(workRoute)
        assertNotNull(dailyRoute)
        assertNotNull(examRoute)
        assertTrue(workRoute.lessonId.contains("placement:quick-work"))
        assertTrue(dailyRoute.lessonId.contains("placement:quick-daily"))
        assertTrue(examRoute.lessonId.contains("placement:quick-hsk3"))
    }

    @Test
    fun 定级结果页在精确课程缺失时回退最接近课程且保留主目的() = runBlocking {
        val repos = reposWith(
            goal = Goal(level = 3, purposes = listOf(Purpose.DAILY), dailyMinutes = 15),
            placement = PlacementResult(
                estimate = ScoreEstimate(level = 3, total = 180.0, totalMax = 300.0, passLine = 180.0),
                startLessonId = "L-3-01",
            ),
            exactCourseExists = false,
        )

        val state = loadPlacementResultState(repos)
        assertEquals(Purpose.DAILY, state.primaryPurpose)
        assertEquals("hsk2", state.courseId)
        assertEquals("L-2-01", state.startLessonId)
    }

    private fun reposWith(
        goal: Goal,
        placement: PlacementResult? = null,
        exactCourseExists: Boolean = true,
    ): Repositories = Repositories(
        syllabus = StubSyllabus(),
        courses = PurposePaperCourses(exactCourseExists),
        study = StubStudy(goal, placement),
        speech = MockSpeechRepository(),
    )
}

private class PurposePaperCourses(private val exactCourseExists: Boolean) : CourseRepository {
    private val quickPapers = listOf(
        PaperSummary(id = "quick-hsk3", level = 3, kind = "quick"),
        PaperSummary(id = "quick-work", level = 3, kind = "quick"),
        PaperSummary(id = "quick-daily", level = 3, kind = "quick"),
    )

    override suspend fun courses(): List<CourseSummary> = listOf(
        CourseSummary(id = "hsk1", level = 1, track = Purpose.EXAM),
        CourseSummary(id = "hsk2", level = 2, track = Purpose.EXAM),
    )

    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? =
        if (exactCourseExists) CourseSummary(id = "hsk$level-$purpose", level = level, track = purpose) else null

    override suspend fun outline(courseId: String): CourseOutline = CourseOutline(
        id = courseId,
        level = 2,
        units = listOf(
            CourseUnit(
                id = "U-1",
                order = 1,
                title = LocalizedText.of("zh" to "第一单元"),
                lessons = listOf(
                    LessonOutline(id = "L-2-01", order = 1, title = LocalizedText.of("zh" to "第 1 课")),
                ),
            ),
        ),
    )

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> =
        quickPapers.filter { (level == null || it.level == level) && (kind == null || it.kind == kind) }

    override suspend fun paper(paperId: String): PaperContent = PaperContent(
        id = paperId,
        kind = "quick",
        level = 3,
        parts = listOf(
            PaperPart(
                id = "part-1",
                part = "reading",
                groups = listOf(
                    PaperGroup(
                        id = "grp-1",
                        items = listOf(Item(id = "I-$paperId-1", type = "choice", primaryPointId = "W-工作")),
                    ),
                ),
            ),
        ),
    )

    override suspend fun lesson(lessonId: String): CourseLesson = error("unused")
    override suspend fun items(ids: List<String>): List<Item> = error("unused")
}

private class StubSyllabus : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = emptyList()
    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = error("unused")
    override suspend fun point(pointId: String): KnowledgePoint? = null
    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> = emptyList()
    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = emptyList()
}

private class StubStudy(goal: Goal, private val placement: PlacementResult?) : StudyRepository {
    private val goalFlow = MutableStateFlow<Goal?>(goal)
    override fun goal(): StateFlow<Goal?> = goalFlow
    override suspend fun setGoal(goal: Goal) {
        goalFlow.value = goal
    }
    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult = error("unused")
    override suspend fun lastPlacement(): PlacementResult? = placement
    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = error("unused")
    override suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double?): LessonProgress = error("unused")
    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> = error("unused")
    override suspend fun submitPaper(paperId: String, attempts: List<Attempt>, startedAt: Long, finishedAt: Long): PaperResult = error("unused")
    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> = error("unused")
    override suspend fun setFamiliar(pointId: String, familiar: Boolean) = error("unused")
    override fun scoreEstimate(): Flow<ScoreEstimate?> = error("unused")
    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = error("unused")
    override suspend fun today(date: String): TodayPlan = error("unused")
    override suspend fun weeklyPlan(): WeeklyPlan = WeeklyPlan()
    override suspend fun dailySummaries(from: String, to: String): DailySummaries = error("unused")
    override suspend fun weeklyReport(week: String): WeeklyReport = error("unused")
    override fun favorites(): Flow<Set<String>> = error("unused")
    override suspend fun setFavorite(pointId: String, on: Boolean) = error("unused")
}
