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
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.Coverage
import com.echinese.core.model.study.CoverageCount
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.DrillQuota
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
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * D-1 截图：定级结果与推荐课程。
 * - placement_result：相当于 HSK 3（绿色 Pass 方章）、听读写说四条、推荐「Kursus HSK 3」与起点课；
 * - 主按钮「开始第一课」用一次 replaceAll(learn, [起点课]) 清空所有 Tab 的栈，「换一门课」打开课程目录。
 */
@OptIn(ExperimentalTestApi::class)
class PlacementResultShotTest {
    private fun placement(plan: WeeklyPlan): PlacementResult = PlacementResult(
        estimate = ScoreEstimate(
            level = 3,
            total = 96.0,
            totalMax = 300.0,
            passLine = 180.0,
            isEstimate = true,
            parts = mapOf("listening" to 60.0, "reading" to 70.0, "writing" to 35.0, "speaking" to 50.0),
            coverage = Coverage(words = CoverageCount(mastered = 310, total = 1000)),
        ),
        startLessonId = "L-3-01",
        plan = plan,
    )

    private val plan = WeeklyPlan(
        week = "2026-W47",
        lessonIds = listOf("L-3-01", "L-3-02", "L-3-03"),
        drills = listOf(DrillQuota(qtypeId = "Q-3-listening", count = 10)),
    )

    private fun state(): PlacementResultUiState = placementResultState(
        result = placement(plan),
        courseId = "hsk3",
        courseTitle = LocalizedText.of(
            Langs.ID to "Kursus HSK 3",
            Langs.ZH to "HSK 3 · 考试课",
        ),
        unitTitle = LocalizedText.of(Langs.ID to "Perkenalan diri", Langs.ZH to "自我介绍"),
        lessonTitle = LocalizedText.of(Langs.ID to "Halo", Langs.ZH to "你好"),
        dailyMinutes = 15,
    )

    @Test
    fun placementResult() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(OnboardStrings, DesignStrings))) {
                    PlacementResultScreen(
                        state = state(),
                        onStart = {},
                        onChangeCourse = {},
                    )
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/placement_result.png")
    }

    /** 结果页是终态：开始第一课只发一次 replaceAll，不在「我的」Tab 里留下结果页。 */
    @Test
    fun placementResultStartReplacesStacks() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val nav = RecordingNavigator()
        val entry = PlacementResultEntry(resultRepos())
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

    /** 「换一门课」同样清空返回栈，学习 Tab 里打开推荐课程的目录。 */
    @Test
    fun placementResultChangeCourseOpensCatalog() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val nav = RecordingNavigator()
        val entry = PlacementResultEntry(resultRepos())
        val changeLabel = OnboardStrings.id.getValue("account.onboard.result_change_course")

        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(OnboardStrings, DesignStrings))) {
                    entry.Content(Route.PlanResultRoute, nav)
                }
            }
        }
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText(changeLabel, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText(changeLabel, ignoreCase = true).performScrollTo().performClick()
        waitUntil(timeoutMillis = 3_000) { nav.replaceAlls.isNotEmpty() }

        assertEquals(
            listOf(RecordingNavigator.ReplaceAll(LEARN_TAB, listOf(Route.CourseRoute("hsk3")))),
            nav.replaceAlls,
            "换一门课：清空所有 Tab 的栈，学习 Tab 里打开课程目录",
        )
    }

    /** 结果页测试用 repos：定级结果、目标（职场）、推荐课程 hsk3 与本周计划。 */
    private fun resultRepos(): Repositories {
        val goal = Goal(level = 3, purposes = listOf(Purpose.WORK), dailyMinutes = 15)
        return Repositories(
            syllabus = ShotUnusedSyllabus(),
            courses = ShotFakeCourses(),
            study = ShotFakeStudy(goal = goal, placement = placement(plan), plan = plan),
            speech = MockSpeechRepository(),
        )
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

private class ShotFakeCourses : CourseRepository {
    override suspend fun courses(): List<CourseSummary> = listOf(CourseSummary(id = "hsk3", level = 3))

    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary = CourseSummary(
        id = "hsk3",
        level = level,
        title = LocalizedText.of(Langs.ID to "Kursus HSK 3"),
    )

    override suspend fun outline(courseId: String): CourseOutline = CourseOutline(
        id = courseId,
        level = 3,
        units = listOf(
            CourseUnit(
                id = "U-3-1",
                order = 1,
                title = LocalizedText.of(Langs.ID to "Perkenalan diri"),
                lessons = listOf(
                    LessonOutline(id = "L-3-01", order = 1, title = LocalizedText.of(Langs.ID to "Halo")),
                ),
            ),
        ),
    )

    override suspend fun lesson(lessonId: String): CourseLesson = error("unused")
    override suspend fun items(ids: List<String>): List<Item> = error("unused")
    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = error("unused")
    override suspend fun paper(paperId: String): PaperContent = error("unused")
}

private class ShotUnusedSyllabus : SyllabusRepository {
    override suspend fun levels(): List<SyllabusLevel> = error("unused")
    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = error("unused")
    override suspend fun point(pointId: String): KnowledgePoint? = error("unused")
    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> = error("unused")
    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = error("unused")
}

private class ShotFakeStudy(
    goal: Goal,
    private val placement: PlacementResult,
    private val plan: WeeklyPlan,
) : StudyRepository {
    private val goalState = MutableStateFlow<Goal?>(goal)

    override fun goal(): StateFlow<Goal?> = goalState
    override suspend fun setGoal(goal: Goal) {
        goalState.value = goal
    }

    override suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult = error("unused")
    override suspend fun lastPlacement(): PlacementResult = placement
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
    override suspend fun weeklyPlan(): WeeklyPlan = plan
    override suspend fun dailySummaries(from: String, to: String): DailySummaries = error("unused")
    override suspend fun weeklyReport(week: String): WeeklyReport = error("unused")
    override fun favorites(): Flow<Set<String>> = error("unused")
    override suspend fun setFavorite(pointId: String, on: Boolean) = error("unused")
}
