package com.echinese.feature.account.onboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.net.ApiAuth
import com.echinese.core.data.placement.CloudPlacementApi
import com.echinese.core.data.placement.CloudPlacementScoreResponseDto
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 定级结果与推荐课程（[Route.PlanResultRoute]）：读 StudyRepository 的最近一次定级结果，
 * 用印章样式给出「相当于 HSK n」、听读写说四条与推荐课程（课程名 + 起点课 + 本周计划）。
 * 「完全零基础」分流没有定级结果，走独立的 [Route.ZeroStartRoute]（ZeroStartEntry），不借用本页。
 *
 * 只依赖 [Repositories]，数据由 [loadPlacementResultState] 一次读完。非考级目的的级别表示当前水平，
 * 进页面时把定级结果写回目标（考级目的的级别是用户选的目标，不覆盖；跳过定级时写 1）。
 *
 * 主按钮「开始第一课」用 [Navigator.replaceAll] 清空所有 Tab 的返回栈并回到学习页，有起点课时
 * 同时压入起点课；「换一门课」同样的方式打开课程目录。系统返回键由 [InterceptBack] 拦截：结果页是终态，
 * 返回也用 [Navigator.replaceAll] 回学习首页，不回到说明页、原 Tab 的栈里也不留结果页。
 */
class PlacementResultEntry(
    private val repos: Repositories,
    private val cloudPlacement: CloudPlacementApi? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.PlanResultRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        var state by remember(repos) { mutableStateOf(PlacementResultUiState()) }
        var cloudScore by remember(repos) {
            mutableStateOf<CloudPlacementScoreResponseDto?>(repos.pendingPlacementClaim?.loadScoreSnapshot())
        }
        var aiDiagnosis by remember(repos, cloudPlacement) {
            mutableStateOf<PlacementAiDiagnosisUiState>(PlacementAiDiagnosisUiState.Hidden)
        }
        val session by repos.account.session.collectAsState()
        val settings by repos.settings.settings.collectAsState()
        val signedIn = session != null && session?.guest == false
        val scope = rememberCoroutineScope()
        LaunchedEffect(repos) {
            // 定级结果先写回目标：只改非考级目的的当前级别（考级目的是目标级，由用户在目标页选）。
            // 先写后读：本周计划按新级别重算，推荐卡里的「每周 n 课」才是定级之后的口径。
            val goal = repos.study.goal().value
            val result = loadOrNull { repos.study.lastPlacement() }
            if (goal != null && result != null) {
                val updated = goalAfterPlacement(goal, result)
                if (updated != goal) loadOrNull { repos.study.setGoal(updated) }
            }
            val loaded = loadPlacementResultState(repos)
            if (loaded.courseId.isNotBlank()) {
                loadOrNull { repos.settings.update { it.copy(currentCourseId = loaded.courseId) } }
            }
            state = loaded
        }

        // REQ-023：已登录用户存在云端摸底档案时自动探测最新档案与缓存诊断报告；无档案或 404 静默隐藏。
        LaunchedEffect(cloudPlacement, session?.userId, settings.explainLang) {
            val api = cloudPlacement ?: return@LaunchedEffect
            val authed = session?.takeIf { ApiAuth.bearerToken(it) != null } ?: run {
                aiDiagnosis = PlacementAiDiagnosisUiState.Hidden
                return@LaunchedEffect
            }
            val listRes = api.attempts(session = authed, limit = 1)
            val latest = (listRes as? CloudAiResult.Success)?.value?.attempts?.firstOrNull()
            if (latest == null) {
                aiDiagnosis = PlacementAiDiagnosisUiState.Hidden
                return@LaunchedEffect
            }
            val detail = (api.attemptDetail(authed, latest.id, locale = settings.explainLang) as? CloudAiResult.Success)?.value
            if (detail != null) {
                cloudScore = CloudPlacementScoreResponseDto(
                    attemptId = detail.attempt.id,
                    configId = detail.attempt.configId,
                    subject = detail.attempt.subject,
                    heritageBackground = detail.attempt.heritageBackground,
                    routedBranch = detail.attempt.routedBranch,
                    oral = detail.attempt.oral,
                    literacy = detail.attempt.literacy,
                    profileKind = detail.attempt.profileKind,
                    weakEntryIds = detail.attempt.weakEntryIds,
                    recommendedCourses = detail.recommendedCourses,
                    remedialLessons = detail.remedialLessons,
                    completedAt = detail.attempt.completedAt,
                )
            }
            val cached = detail?.diagnosticReport
            aiDiagnosis = if (cached != null) {
                PlacementAiDiagnosisUiState.Ready(attempt = latest, report = cached)
            } else {
                PlacementAiDiagnosisUiState.Available(attempt = latest)
            }
        }

        InterceptBack { nav.replaceAll(LEARN_TAB, emptyList()) }

        val activeCloudScore = cloudScore
        if (cloudPlacement != null && activeCloudScore != null && !state.hasResult) {
            CloudPlacementResultView(
                score = activeCloudScore,
                signedIn = signedIn,
                aiDiagnosis = aiDiagnosis,
                onGenerateDiagnosis = {
                    val authed = session?.takeIf { ApiAuth.bearerToken(it) != null } ?: return@CloudPlacementResultView
                    val current = aiDiagnosis
                    val attempt = when (current) {
                        is PlacementAiDiagnosisUiState.Available -> current.attempt
                        is PlacementAiDiagnosisUiState.Failed -> current.attempt
                        else -> return@CloudPlacementResultView
                    }
                    scope.launch {
                        aiDiagnosis = PlacementAiDiagnosisUiState.Loading(attempt)
                        aiDiagnosis = when (val res = cloudPlacement.diagnose(authed, attempt.id, settings.explainLang, current is PlacementAiDiagnosisUiState.Failed)) {
                            is CloudAiResult.Success -> PlacementAiDiagnosisUiState.Ready(attempt, res.value)
                            is CloudAiResult.Failure -> PlacementAiDiagnosisUiState.Failed(attempt, res.error.kind)
                        }
                    }
                },
                onOpenCourse = { courseId ->
                    scope.launch {
                        loadOrNull { repos.settings.update { it.copy(currentCourseId = courseId, pinnedCourseId = courseId) } }
                        nav.replaceAll(LEARN_TAB, listOf(Route.CourseRoute(courseId)))
                    }
                },
                onOpenLesson = { courseId, lessonId ->
                    nav.replaceAll(LEARN_TAB, listOf(Route.LessonRoute(courseId, PlayIds.NODE, PlayIds.lesson(lessonId))))
                },
                onRequireLogin = { nav.go(Route.LoginRoute("register_first")) },
                onRetake = { nav.replaceAll(LEARN_TAB, listOf(Route.QuickCheckRoute())) },
                onFinishHome = { nav.replaceAll(LEARN_TAB, emptyList()) },
            )
            return
        }

        PlacementResultScreen(
            state = state,
            // 结果页是终态：清空所有 Tab 的返回栈（含「我的」Tab 里本页的位置），一次更新回学习页 / 开起点课。
            onStart = {
                if (state.courseId.isNotBlank()) {
                    scope.launch {
                        loadOrNull { repos.settings.update { it.copy(currentCourseId = state.courseId) } }
                    }
                }
                nav.replaceAll(
                    tab = LEARN_TAB,
                    routes = listOfNotNull(
                        if (state.hasStartLesson) {
                            Route.CourseLessonRoute(state.courseId, state.startLessonId)
                        } else {
                            null
                        },
                    ),
                )
            },
            onChangeCourse = {
                nav.replaceAll(
                    tab = LEARN_TAB,
                    routes = listOf(Route.CoursesSquareRoute),
                )
            },
            onPurposeAction = {
                val target: Route = when (Purpose.normalize(state.primaryPurpose)) {
                    Purpose.WORK -> Route.AiChatRoute("free")
                    Purpose.DAILY -> Route.MicroReviewRoute("due")
                    else -> Route.BookRoute("papers")
                }
                nav.replaceAll(tab = LEARN_TAB, routes = listOf(target))
            },
            aiDiagnosis = aiDiagnosis,
            onGenerateDiagnosis = {
                val api = cloudPlacement ?: return@PlacementResultScreen
                val authed = session?.takeIf { ApiAuth.bearerToken(it) != null } ?: return@PlacementResultScreen
                val current = aiDiagnosis
                val attempt = when (current) {
                    is PlacementAiDiagnosisUiState.Available -> current.attempt
                    is PlacementAiDiagnosisUiState.Failed -> current.attempt
                    else -> return@PlacementResultScreen
                }
                val retry = current is PlacementAiDiagnosisUiState.Failed
                scope.launch {
                    aiDiagnosis = PlacementAiDiagnosisUiState.Loading(attempt)
                    aiDiagnosis = when (val res = api.diagnose(authed, attempt.id, settings.explainLang, retryFailed = retry)) {
                        is CloudAiResult.Success -> PlacementAiDiagnosisUiState.Ready(attempt, res.value)
                        is CloudAiResult.Failure -> PlacementAiDiagnosisUiState.Failed(attempt, res.error.kind)
                    }
                }
            },
            onOpenRemedialLesson = { courseId, lessonId ->
                nav.replaceAll(
                    tab = LEARN_TAB,
                    routes = listOf(Route.CourseLessonRoute(courseId, lessonId)),
                )
            },
        )
    }
}
