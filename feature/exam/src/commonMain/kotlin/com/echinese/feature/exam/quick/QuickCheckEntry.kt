package com.echinese.feature.exam.quick

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.LocalProgress
import com.echinese.core.data.api.PaperRepository
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.model.route.Route
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.feature.exam.run.ConfirmKind
import com.echinese.feature.exam.run.ConfirmSpec
import com.echinese.feature.exam.run.ExamConfirmSheet
import com.echinese.feature.exam.run.ExamLoadingReveal
import com.echinese.feature.exam.run.ExamLoadingSkeleton
import com.echinese.feature.exam.run.ExamRunScreen
import com.echinese.feature.exam.run.backConfirmation
import com.echinese.feature.exam.run.sectionConfirmation
import com.echinese.feature.exam.run.submitConfirmation
import com.echinese.feature.exam.sheet.AnswerSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 快速水平测试（[Route.QuickCheckRoute]）：开场说明 → 从定级卷随机抽 count 道题，
 * 用考试板块的 [ExamRunScreen] / [ExamRuntime] 以练习模式作答 → 交卷后按分部得分率换
 * [PlacementOutcome] → 用本机进度 [LocalProgress.startFrom] 设定起点并写当前课程 → 结果页。
 *
 * 跳过时直接把当前课程第一课设为起点。作答页复用考试板块，计时 untimed、翻页 free。
 */
class QuickCheckEntry(
    private val papers: PaperRepository,
    private val courses: CourseRepository,
    private val settings: SettingsRepository,
    private val exams: ExamRuntime,
    private val localProgress: LocalProgress,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.QuickCheckRoute::class
    override val fullScreen = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val quickRoute = route as? Route.QuickCheckRoute ?: return
        val load by produceState(initialValue = QuickCheckLoad(), key1 = quickRoute.count) {
            value = QuickCheckLoad(plan = loadQuickCheckPlan(papers, courses, settings, quickRoute.count), done = true)
        }
        // 加载很快不显示占位；超过 150ms 才显示骨架，内容按 overlay.contentFadeMillis 淡入。
        ExamLoadingReveal(loaded = load.done, skeleton = { ExamLoadingSkeleton() }) {
            val plan = load.plan
            when {
                plan == null -> QuickCheckStatusScreen("exam.quick.error", onClose = { nav.back() })
                else -> QuickCheckFlow(
                    plan = plan,
                    papers = papers,
                    courses = courses,
                    settings = settings,
                    exams = exams,
                    localProgress = localProgress,
                    nav = nav,
                )
            }
        }
    }
}

private data class QuickCheckLoad(val plan: QuickCheckPlan? = null, val done: Boolean = false)

@Composable
private fun QuickCheckFlow(
    plan: QuickCheckPlan,
    papers: PaperRepository,
    courses: CourseRepository,
    settings: SettingsRepository,
    exams: ExamRuntime,
    localProgress: LocalProgress,
    nav: Navigator,
) {
    val scope = rememberCoroutineScope()
    val session = remember(plan, exams, scope) { exams.open(plan.paper, practice = true, scope) }
    val examState by session.state.collectAsState()
    val result by session.result.collectAsState()
    var started by remember(plan) { mutableStateOf(false) }
    var outcome by remember(session) { mutableStateOf<PlacementOutcome?>(null) }
    var sheetOpen by remember(session) { mutableStateOf(false) }
    var confirm by remember(session) { mutableStateOf<ConfirmSpec?>(null) }

    // 交卷后只请求一次定级结果；请求中是过渡页，失败时停在错误页（可关闭）。
    LaunchedEffect(result) {
        val finished = result ?: return@LaunchedEffect
        if (outcome == null) outcome = loadQuickCheckOutcome(papers, finished)
    }

    val settled = outcome
    when {
        !started -> QuickCheckIntroScreen(
            count = plan.paper.sections.sumOf { section -> section.groups.sumOf { it.items.size } },
            onStart = { started = true },
            onSkip = {
                scope.launch {
                    startQuickCheckFromFirstLesson(settings, localProgress, plan)
                    nav.back()
                    nav.switchTab(QUICK_CHECK_LEARN_TAB)
                }
            },
        )

        settled != null -> QuickCheckResultScreen(
            outcome = settled,
            onStart = {
                scope.launch {
                    // 结果页「开始学习」直接打开起点课时；起点不是课时（例如测验）时才回学习路径。
                    val applied = applyQuickCheckOutcome(courses, settings, localProgress, settled)
                    val lesson = if (applied) quickCheckLessonRoute(courses, settled) else null
                    nav.back()
                    if (lesson != null) nav.go(lesson) else nav.switchTab(QUICK_CHECK_LEARN_TAB)
                }
            },
        )

        result != null -> QuickCheckStatusScreen("exam.quick.calculating", onClose = { nav.back() })

        else -> {
            val answered = examState.responses.keys
            InterceptBack(enabled = true) {
                confirm = if (confirm != null) null else backConfirmation(examState.finished, practice = true)
            }
            ExamRunScreen(
                session = session,
                catalog = exams.catalog,
                audio = exams.platform.audio,
                recorder = exams.platform.recorder,
                onClose = { confirm = backConfirmation(examState.finished, practice = true) },
                onOpenSheet = { sheetOpen = true },
                onFinished = {},
                onSubmitSection = {
                    confirm = sectionConfirmation(plan.paper, answered, examState.position.section)
                },
                onSubmit = { confirm = submitConfirmation(plan.paper, answered) },
            )
            if (sheetOpen) {
                AnswerSheet(
                    session = session,
                    onDismiss = { sheetOpen = false },
                    onSubmitSection = {
                        confirm = sectionConfirmation(plan.paper, answered, examState.position.section)
                    },
                    onSubmit = { confirm = submitConfirmation(plan.paper, answered) },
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

private suspend fun loadQuickCheckOutcome(
    papers: PaperRepository,
    result: ExamResult,
): PlacementOutcome? = try {
    papers.placementOutcome(result.paperId, quickCheckSectionRates(result))
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

private const val QUICK_CHECK_LEARN_TAB = "learn"
