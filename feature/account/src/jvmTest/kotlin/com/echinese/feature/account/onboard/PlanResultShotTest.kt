package com.echinese.feature.account.onboard

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.mock.MockSpeechRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.study.Coverage
import com.echinese.core.model.study.CoverageCount
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.DrillQuota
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
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Q-07 截图：P04 结果页的两种计划状态。
 * - plan_result_behind：按每天 15 分钟考前约 137 分，计划卡提示每天 20 分钟可到及格线；
 * - plan_result_ok：按计划考前可到 195 分（已过线），不显示需要每天多少分钟的提示。
 */
@OptIn(ExperimentalTestApi::class)
class PlanResultShotTest {
    private fun state(plan: WeeklyPlan): PlanResultUiState = planResultState(
        result = PlacementResult(
            estimate = ScoreEstimate(
                level = 3,
                total = 96.0,
                totalMax = 300.0,
                passLine = 180.0,
                isEstimate = true,
                parts = mapOf("listening" to 38.0, "reading" to 41.0, "writing" to 17.0),
                coverage = Coverage(words = CoverageCount(mastered = 310, total = 1000)),
            ),
            startLessonId = "L-3-01",
            plan = plan,
        ),
        courseId = "hsk3",
        unitTitle = LocalizedText.of(Langs.ID to "Perkenalan diri", Langs.ZH to "自我介绍"),
        lessonTitle = LocalizedText.of(Langs.ID to "Halo", Langs.ZH to "你好"),
        dailyMinutes = 15,
    )

    private fun weeklyPlan(projectedScore: Int, requiredDailyMinutes: Int?): WeeklyPlan = WeeklyPlan(
        week = "2026-W47",
        lessonIds = listOf("L-3-01", "L-3-02", "L-3-03"),
        drills = listOf(DrillQuota(qtypeId = "Q-3-listening", count = 10)),
        projectedScoreAtExam = projectedScore,
        requiredDailyMinutes = requiredDailyMinutes,
    )

    private fun shot(name: String, plan: WeeklyPlan) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(OnboardStrings, DesignStrings))) {
                    PlanResultScreen(
                        state = state(plan),
                        onStart = {},
                        onChangeDailyMinutes = {},
                    )
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun planResultBehind() = shot("plan_result_behind", weeklyPlan(projectedScore = 137, requiredDailyMinutes = 20))

    @Test
    fun planResultOk() = shot("plan_result_ok", weeklyPlan(projectedScore = 195, requiredDailyMinutes = null))

    /**
     * Z-06 / B-18：结果页「开始第一课」用一次 `replaceAll(learn, [起点课])` 清空所有 Tab 的栈。
     *
     * 桩记录导航调用，断言页面发出的就是这一条：不再是「TabRoute + go」两步——
     * 那两步会把结果页留在「我的」Tab 的返回栈里。
     */
    @Test
    fun planResultStartReplacesStacks() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val plan = weeklyPlan(projectedScore = 195, requiredDailyMinutes = null)
        val nav = RecordingNavigator()
        val entry = PlanResultEntry(planResultRepos(placementFor(plan), plan))
        val startLabel = OnboardStrings.id.getValue("account.onboard.start_first")

        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(OnboardStrings, DesignStrings))) {
                    entry.Content(Route.PlanResultRoute, nav)
                }
            }
        }
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText(startLabel, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText(startLabel, ignoreCase = true).performScrollTo().performClick()
        waitUntil(timeoutMillis = 3_000) { nav.replaceAlls.isNotEmpty() }

        assertEquals(
            listOf(RecordingNavigator.ReplaceAll(LEARN_TAB, listOf(Route.CourseLessonRoute("hsk3", "L-3-01")))),
            nav.replaceAlls,
            "结果页开第一课：清空所有 Tab 的栈，学习 Tab 里压入起点课",
        )
        assertTrue(nav.routes.isEmpty(), "结果页是终态，不再用 go / switchTab 分步压栈")
    }
}

/** 记录导航调用的桩：断言结果页只发一次 replaceAll。 */
private class RecordingNavigator : Navigator {
    data class ReplaceAll(val tab: String, val routes: List<Route>)

    val replaceAlls = mutableListOf<ReplaceAll>()
    val routes = mutableListOf<Route>()

    override fun go(route: Route) {
        routes += route
    }

    override fun back() = Unit

    override fun switchTab(tab: String) = Unit

    override fun replaceAll(tab: String, routes: List<Route>) {
        replaceAlls += ReplaceAll(tab, routes)
    }

    override fun popTo(inclusive: Boolean, predicate: (Route) -> Boolean) = Unit
}

/** 结果页测试用定级结果：HSK 3 起点课 L-3-01，分项与主截图一致。 */
private fun placementFor(plan: WeeklyPlan): PlacementResult = PlacementResult(
    estimate = ScoreEstimate(
        level = 3,
        total = 96.0,
        totalMax = 300.0,
        passLine = 180.0,
        isEstimate = true,
        parts = mapOf("listening" to 38.0, "reading" to 41.0, "writing" to 17.0),
        coverage = Coverage(words = CoverageCount(mastered = 310, total = 1000)),
    ),
    startLessonId = "L-3-01",
    plan = plan,
)

/** 最小可用的 repos 仓库：只有结果页真正读的四个方法有实现，其余调用直接失败（测到即说明用例假设错了）。 */
private fun planResultRepos(placement: PlacementResult, plan: WeeklyPlan): Repositories {
    val course = CourseSummary(id = "hsk3", level = 3)
    val outline = CourseOutline(
        id = "hsk3",
        level = 3,
        units = listOf(
            CourseUnit(
                id = "U-3-1",
                order = 1,
                lessons = listOf(LessonOutline(id = "L-3-01", order = 1)),
            ),
        ),
    )
    return Repositories(
        syllabus = FakeSyllabusRepository(),
        courses = FakeCourses(course, outline),
        study = FakeStudyRepository(
            placement = placement,
            plan = plan,
            goal = Goal(level = 3, dailyMinutes = 15, startLessonId = "L-3-01"),
        ),
        speech = MockSpeechRepository(),
    )
}

private class FakeSyllabusRepository : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = error("unused")
    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = error("unused")
    override suspend fun point(pointId: String): KnowledgePoint? = error("unused")
    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> = error("unused")
    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = error("unused")
}

private class FakeCourses(
    private val course: CourseSummary,
    private val outline: CourseOutline,
) : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = listOf(course)
    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? = course.takeIf { it.level == level }
    override suspend fun outline(courseId: String): CourseOutline = outline
    override suspend fun lesson(lessonId: String): CourseLesson = error("unused")
    override suspend fun items(ids: List<String>): List<Item> = error("unused")
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = error("unused")
    override suspend fun paper(paperId: String): PaperContent = error("unused")
}

private class FakeStudyRepository(
    private val placement: PlacementResult,
    private val plan: WeeklyPlan,
    goal: Goal,
) : StudyRepository {
    private val goalState = MutableStateFlow<Goal?>(goal)

    override fun goal(): StateFlow<Goal?> = goalState
    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun lastPlacement(): PlacementResult = placement
    override suspend fun weeklyPlan(): WeeklyPlan = plan
    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult = error("unused")
    override suspend fun record(attempts: List<Attempt>): List<KnowledgeState> = error("unused")
    override suspend fun completeSection(
        lessonId: String,
        sectionKind: String,
        correctRate: Double?,
    ): LessonProgress = error("unused")

    override fun lessonProgress(courseId: String): Flow<List<LessonProgress>> = error("unused")
    override suspend fun submitPaper(
        paperId: String,
        attempts: List<Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult = error("unused")

    override fun knowledgeStates(): Flow<Map<String, KnowledgeState>> = error("unused")
    override suspend fun setFamiliar(pointId: String, familiar: Boolean) = error("unused")
    override fun scoreEstimate(): Flow<ScoreEstimate?> = error("unused")
    override suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate> = error("unused")
    override suspend fun today(date: String): TodayPlan = error("unused")
    override suspend fun dailySummaries(from: String, to: String): DailySummaries = error("unused")
    override suspend fun weeklyReport(week: String): WeeklyReport = error("unused")
    override fun favorites(): Flow<Set<String>> = error("unused")
    override suspend fun setFavorite(pointId: String, on: Boolean) = error("unused")
}
