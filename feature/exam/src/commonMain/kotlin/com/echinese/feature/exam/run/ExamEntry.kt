package com.echinese.feature.exam.run

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.data.study.V2PaperBridge
import com.echinese.core.designsystem.components.basic.SkeletonBlock
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.feature.exam.PAPER_MODE_PRACTICE
import com.echinese.feature.exam.result.ExamResultScreen
import com.echinese.feature.exam.result.ResultRecorder
import com.echinese.feature.exam.sheet.AnswerSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlin.reflect.KClass

/**
 * 考试作答页宿主（[Route.PaperRoute]）：按 paperId 取试卷、按 mode 决定练习 / 考试模式，
 * 打开 [ExamRuntime] 的会话并驱动每秒 `tick`。系统返回键由 [InterceptBack] 交给本页，
 * 与左上角关闭、底部 / 答题卡的交卷一起弹确认（逻辑在 [ConfirmLogic.kt]）；确认后退出直接 nav.back()。
 * 计时到点由引擎自动交卷，不经过这里的确认。交卷后 [session.result] 不为空时在同一路由内
 * 切换到 [ExamResultScreen]（成绩报告不另开路由），成绩回写只调用一次。
 *
 * v2 试卷（[v2] 不为空且内容仓库能按 id 取到 PaperV2）交卷后另走一条路：把作答写成 v2 的
 * Attempt（source = paper）调用 [RepositoriesV2.study] 的 submitPaper，然后退掉本页并打开
 * [Route.PaperReportRoute]（P23）。v1 试卷的取卷、成绩页、成绩回写都不变。
 *
 * 取卷很快时不显示占位；超过 150ms 才显示试卷骨架，内容按 `overlay.contentFadeMillis` 淡入。
 */
class ExamEntry(
    private val repos: Repositories,
    private val exams: ExamRuntime,
    /** v2 仓库：只为 v2 试卷注入；为 null 时与 v1 行为一致。 */
    private val v2: RepositoriesV2? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.PaperRoute::class
    override val fullScreen = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val paperRoute = route as Route.PaperRoute
        val scope = rememberCoroutineScope()
        val load by produceState(initialValue = ExamPaperLoad(), key1 = paperRoute.paperId) {
            // 先取卷（V2PaperBridge 会记下这张卷是否来自 v2），再决定交卷后的去向。
            val paper = loadPaper(repos, paperRoute.paperId)
            value = ExamPaperLoad(
                paper = paper,
                v2Paper = isV2Paper(repos, v2, paperRoute.paperId),
                done = true,
            )
        }
        ExamLoadingReveal(loaded = load.done, skeleton = { ExamLoadingSkeleton() }) {
            val paper = load.paper
            if (paper == null) {
                // 取卷失败：保持原来的空背景，不崩溃（不把失败当成一直在加载）。
                Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))
            } else {
                ExamPaperContent(paperRoute, paper, repos, exams, scope, nav, if (load.v2Paper) v2 else null)
            }
        }
    }
}

/** 取卷期间的状态：完成前即使 paper 为空也还在加载，不能把空值当成失败。 */
private data class ExamPaperLoad(
    val paper: Paper? = null,
    /** 这张卷来自 v2 内容仓库（交卷后写 v2 成绩并跳报告）。 */
    val v2Paper: Boolean = false,
    val done: Boolean = false,
)

/**
 * 是否是 v2 试卷：装配了 v2 仓库、且取卷时 V2PaperBridge 确实从 v2 内容转换了这张卷。
 * 不再额外请求内容仓库（v1 卷不会多一次 404）。
 */
private fun isV2Paper(repos: Repositories, v2: RepositoriesV2?, paperId: String): Boolean {
    if (v2 == null) return false
    return (repos.papers as? V2PaperBridge)?.isV2Paper(paperId) == true
}

@Composable
private fun ExamPaperContent(
    paperRoute: Route.PaperRoute,
    loaded: Paper,
    repos: Repositories,
    exams: ExamRuntime,
    scope: CoroutineScope,
    nav: Navigator,
    v2: RepositoriesV2?,
) {
    val practice = paperRoute.mode == PAPER_MODE_PRACTICE
    val session = remember(loaded, practice, exams, scope) { exams.open(loaded, practice, scope) }
    LaunchedEffect(session) {
        while (!session.state.value.finished) {
            delay(1000)
            session.tick()
        }
    }
    var sheetOpen by remember(session) { mutableStateOf(false) }
    var confirm by remember(session) { mutableStateOf<ConfirmSpec?>(null) }
    val state by session.state.collectAsState()
    val result by session.result.collectAsState()
    val recorder = remember(session, repos) { ResultRecorder(repos.papers) }
    // v2 交卷：写成绩成功后离开本页去报告；写失败时退回 v1 的成绩页（至少还能看到分数）。
    var v2Submitting by remember(session) { mutableStateOf(false) }
    var v2Failed by remember(session) { mutableStateOf(false) }
    LaunchedEffect(result) {
        val examResult = result ?: return@LaunchedEffect
        if (v2 == null) {
            recorder.record(examResult)
            return@LaunchedEffect
        }
        if (v2Submitting || v2Failed) return@LaunchedEffect
        v2Submitting = true
        val submitted = submitPaperToV2(
            v2 = v2,
            paper = loaded,
            result = examResult,
            state = session.state.value,
            catalog = exams.catalog,
        )
        v2Submitting = false
        if (submitted) {
            // 报告替换掉作答页：从报告返回直接回到来时的页面，而不是已经交卷的试卷。
            nav.back()
            nav.go(Route.PaperReportRoute(loaded.id))
        } else {
            v2Failed = true
        }
    }
    val answered = state.responses.keys
    InterceptBack(enabled = interceptBack(state.finished)) {
        // 确认面板已经打开时，返回键先关面板；否则弹退出确认。
        confirm = if (confirm != null) null else backConfirmation(state.finished, practice)
    }
    Box(Modifier.fillMaxSize()) {
        val examResult = result
        when {
            // v2 试卷正在写成绩：短暂空白，随后跳报告。
            examResult != null && v2 != null && !v2Failed -> Unit
            examResult != null -> {
                ExamResultScreen(
                    result = examResult,
                    paper = loaded,
                    sheet = remember(examResult) { session.sheet() },
                    onBack = { nav.back() },
                )
            }
            else -> {
                ExamRunScreen(
                    session = session,
                    catalog = exams.catalog,
                    audio = exams.platform.audio,
                    recorder = exams.platform.recorder,
                    onClose = { confirm = backConfirmation(state.finished, practice) },
                    onOpenSheet = { sheetOpen = true },
                    onFinished = {},
                    onSubmitSection = {
                        confirm = sectionConfirmation(loaded, answered, state.position.section)
                    },
                    onSubmit = { confirm = submitConfirmation(loaded, answered) },
                )
                if (sheetOpen) {
                    AnswerSheet(
                        session = session,
                        onDismiss = { sheetOpen = false },
                        onSubmitSection = {
                            confirm = sectionConfirmation(loaded, answered, state.position.section)
                        },
                        onSubmit = { confirm = submitConfirmation(loaded, answered) },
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
}

/**
 * 加载 → 内容的过渡（与课时页同一规则）：150ms 内取到试卷就不显示占位，内容按
 * `overlay.contentFadeMillis` 淡入；更慢才显示骨架。MotionLevel.Off 直接到终态。
 */
@Composable
internal fun ExamLoadingReveal(
    loaded: Boolean,
    skeleton: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val level = LocalMotion.current
    val fadeMillis = remember(level) { MotionSpec.of(level).overlay.contentFadeMillis }
    var showSkeleton by remember { mutableStateOf(false) }
    LaunchedEffect(loaded) {
        if (!loaded) {
            showSkeleton = false
            delay(EXAM_SKELETON_DELAY_MS)
            showSkeleton = true
        }
    }
    val animated by animateFloatAsState(
        targetValue = if (loaded) 1f else 0f,
        animationSpec = if (fadeMillis > 0) tween(fadeMillis, easing = LinearOutSlowInEasing) else snap(),
        label = "exam.loading.content",
    )
    val progress = if (fadeMillis > 0) animated else if (loaded) 1f else 0f
    Box(Modifier.fillMaxSize()) {
        if (showSkeleton && (!loaded || progress < 1f)) skeleton()
        if (loaded) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress }) { content() }
        }
    }
}

/**
 * 试卷骨架：深色考试头部（标题 / 计时 / 分部占位）、题干占位、两张选项卡占位和底部操作占位。
 * 全部是静态浅灰块，不做 shimmer 动画。
 */
@Composable
internal fun ExamLoadingSkeleton(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val onExam = t.colors.onBrand.copy(alpha = 0.18f)
    Column(modifier.fillMaxSize().background(t.colors.bg).navigationBarsPadding()) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(t.colors.exam)
                .statusBarsPadding()
                .padding(start = t.spacing.xs, end = t.spacing.page, bottom = t.spacing.md),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBlock(Modifier.size(40.dp), color = onExam, radius = t.radii.sm)
                SkeletonBlock(
                    Modifier.weight(1f).padding(horizontal = t.spacing.sm).height(18.dp),
                    color = onExam,
                )
                SkeletonBlock(Modifier.width(72.dp).height(30.dp), color = onExam, radius = t.radii.md)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = t.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                repeat(3) {
                    SkeletonBlock(
                        Modifier.weight(1f).height(34.dp),
                        color = onExam,
                        radius = t.radii.sm,
                    )
                }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
        ) {
            SkeletonBlock(Modifier.width(140.dp).height(16.dp))
            SkeletonBlock(Modifier.fillMaxWidth().height(24.dp))
            SkeletonBlock(Modifier.fillMaxWidth(0.78f).height(24.dp))
            SkeletonBlock(Modifier.fillMaxWidth().height(72.dp), radius = t.radii.lg)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
                SkeletonBlock(Modifier.weight(1f).height(72.dp), radius = t.radii.lg)
                SkeletonBlock(Modifier.weight(1f).height(72.dp), radius = t.radii.lg)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = t.spacing.page, vertical = t.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            repeat(2) {
                SkeletonBlock(Modifier.weight(1f).height(48.dp), radius = t.radii.md)
            }
            SkeletonBlock(Modifier.weight(1.4f).height(48.dp), radius = t.radii.md)
        }
    }
}

/** 加载超过这个时间才显示骨架（与课时页一致）。 */
private const val EXAM_SKELETON_DELAY_MS = 150L

/** 取试卷；失败时返回 null，页面显示空背景而不是崩溃。 */
internal suspend fun loadPaper(repos: Repositories, paperId: String): Paper? = try {
    repos.papers.paper(paperId)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
