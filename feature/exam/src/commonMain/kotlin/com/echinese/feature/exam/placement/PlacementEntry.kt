package com.echinese.feature.exam.placement

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.feature.exam.run.ConfirmKind
import com.echinese.feature.exam.run.ConfirmSpec
import com.echinese.feature.exam.run.ExamConfirmSheet
import com.echinese.feature.exam.run.ExamRunScreen
import com.echinese.feature.exam.run.backConfirmation
import com.echinese.feature.exam.run.sectionConfirmation
import com.echinese.feature.exam.run.submitConfirmation
import com.echinese.feature.exam.sheet.AnswerSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 定级测试宿主（[Route.PlacementRoute]）：加载定级卷 → 用考试引擎的练习模式作答 → 交卷 →
 * 按分部得分率向服务端换 [PlacementOutcome] → 结果页。作答页完全复用考试板块（[ExamRunScreen] /
 * [AnswerSheet] / 确认面板），本卡只新增结果整理与结果页。
 *
 * 定级卷由服务端下发为不计时、自由翻页；这里不驱动计时 tick，也没有成绩报告页。
 * 系统返回键在作答阶段拦截并弹退出确认，交卷后放行。
 */
class PlacementEntry(
    private val repos: Repositories,
    private val exams: ExamRuntime,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.PlacementRoute::class
    override val fullScreen = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val scope = rememberCoroutineScope()
        val paper by produceState<Paper?>(initialValue = null) {
            value = loadPlacementPaper(repos)
        }
        val loaded = paper
        if (loaded == null) {
            PlacementStatusScreen("exam.placement.loading", onClose = { nav.back() })
            return
        }
        PlacementRun(repos = repos, exams = exams, paper = loaded, nav = nav, scope = scope)
    }
}

@Composable
private fun PlacementRun(
    repos: Repositories,
    exams: ExamRuntime,
    paper: Paper,
    nav: Navigator,
    scope: CoroutineScope,
) {
    val session = remember(paper, exams, scope) { exams.open(paper, practice = true, scope) }
    val examState by session.state.collectAsState()
    val result by session.result.collectAsState()
    var outcome by remember(session) { mutableStateOf<PlacementOutcome?>(null) }
    var sheetOpen by remember(session) { mutableStateOf(false) }
    var confirm by remember(session) { mutableStateOf<ConfirmSpec?>(null) }

    // 交卷后只计算一次：成绩报告的 result 只是中间数据，最终展示用服务端的定级结果。
    LaunchedEffect(result) {
        val finished = result ?: return@LaunchedEffect
        if (outcome == null) {
            outcome = loadPlacementOutcome(repos, paper.id, finished)
        }
    }

    val answered = examState.responses.keys
    InterceptBack(enabled = result == null) {
        confirm = if (confirm != null) null else backConfirmation(examState.finished, practice = true)
    }

    val settled = outcome
    when {
        settled != null -> PlacementResultScreen(
            outcome = settled,
            onClose = { nav.back() },
            onStart = {
                scope.launch {
                    startRecommendedCourse(repos, settled)
                    nav.back()
                    nav.switchTab(PLACEMENT_LEARN_TAB)
                }
            },
            onPickCourse = {
                nav.back()
                nav.go(Route.CoursePickerRoute)
            },
        )

        result != null -> PlacementStatusScreen("exam.placement.calculating", onClose = { nav.back() })

        else -> {
            ExamRunScreen(
                session = session,
                catalog = exams.catalog,
                audio = exams.platform.audio,
                recorder = exams.platform.recorder,
                onClose = { confirm = backConfirmation(examState.finished, practice = true) },
                onOpenSheet = { sheetOpen = true },
                onFinished = {},
                onSubmitSection = {
                    confirm = sectionConfirmation(paper, answered, examState.position.section)
                },
                onSubmit = { confirm = submitConfirmation(paper, answered) },
            )
            if (sheetOpen) {
                AnswerSheet(
                    session = session,
                    onDismiss = { sheetOpen = false },
                    onSubmitSection = {
                        confirm = sectionConfirmation(paper, answered, examState.position.section)
                    },
                    onSubmit = { confirm = submitConfirmation(paper, answered) },
                )
            }
            confirm?.let { spec ->
                ExamConfirmSheet(
                    spec = spec,
                    onDismiss = { confirm = null },
                    onConfirm = {
                        confirm = null
                        sheetOpen = false
                        when (spec.kind) {
                            ConfirmKind.Exit -> nav.back()
                            ConfirmKind.SubmitSection -> session.submitSection()
                            ConfirmKind.Submit -> session.submit()
                        }
                    },
                )
            }
        }
    }
}

/** 取定级卷；失败时返回 null，页面显示可关闭的加载页而不是崩溃。 */
private suspend fun loadPlacementPaper(repos: Repositories): Paper? = try {
    repos.papers.placementPaper()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** 交卷后换定级结果；服务端失败时返回 null（页面停在计算中，可关闭）。 */
private suspend fun loadPlacementOutcome(
    repos: Repositories,
    paperId: String,
    result: ExamResult,
): PlacementOutcome? = try {
    repos.papers.placementOutcome(paperId, sectionScoreRates(result.sections))
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
