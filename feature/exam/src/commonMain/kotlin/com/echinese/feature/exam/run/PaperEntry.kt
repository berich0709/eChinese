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
import com.echinese.core.data.api.PlayRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.basic.SkeletonBlock
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.Paper
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.feature.exam.sheet.AnswerSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 试卷作答页宿主（[Route.PaperRoute]）：按 paperId 取试卷、按 mode 决定练习 / 考试模式，
 * 打开 [ExamRuntime] 的会话并驱动每秒 `tick`。系统返回键由 [InterceptBack] 交给本页，
 * 与左上角关闭、底部 / 答题卡的交卷一起弹确认（逻辑在 [ConfirmLogic.kt]）；确认后退出直接 nav.back()。
 * 计时到点由引擎自动交卷，不经过这里的确认。
 *
 * 交卷后把作答写成学习记录的 repos 作答（source = paper）并打开 [Route.PaperReportRoute]（P23）；
 * 写失败时留在作答页（已交卷、计时停止），可以关闭退出，不再有独立的 v1 成绩页。
 *
 * 取卷很快时不显示占位；超过 150ms 才显示试卷骨架，内容按 `overlay.contentFadeMillis` 淡入。
 */
class PaperEntry(
    private val exams: ExamRuntime,
    private val repos: Repositories,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.PaperRoute::class
    override val fullScreen = true
    override val skinTier: Int = 3

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val paperRoute = route as Route.PaperRoute
        val scope = rememberCoroutineScope()
        val practice = paperModeOf(paperRoute.mode) == PAPER_MODE_PRACTICE
        val load by produceState(
            initialValue = ExamPaperLoad(),
            key1 = paperRoute.paperId,
            key2 = practice,
        ) {
            val paper = loadPaper(repos.play, paperRoute.paperId)
            val draft = if (paper != null && !practice) loadPaperDraft(repos, paper.id) else null
            value = ExamPaperLoad(paper = paper, draft = draft, done = true)
        }
        ExamLoadingReveal(loaded = load.done, skeleton = { ExamLoadingSkeleton() }) {
            val paper = load.paper
            if (paper == null) {
                // 取卷失败：保持原来的空背景，不崩溃（不把失败当成一直在加载）。
                Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))
            } else {
                ExamPaperContent(paperRoute, paper, load.draft, exams, scope, nav, repos)
            }
        }
    }
}

/** 取卷期间的状态：完成前即使 paper 为空也还在加载，不能把空值当成失败。 */
private data class ExamPaperLoad(
    val paper: Paper? = null,
    val draft: String? = null,
    val done: Boolean = false,
)

@Composable
private fun ExamPaperContent(
    paperRoute: Route.PaperRoute,
    loaded: Paper,
    draftJson: String?,
    exams: ExamRuntime,
    scope: CoroutineScope,
    nav: Navigator,
    repos: Repositories,
) {
    val practice = paperModeOf(paperRoute.mode) == PAPER_MODE_PRACTICE
    // RB-5（P1-15）：开考前预检；有不支持的题型就不 open。
    val unsupported = remember(loaded, exams) { exams.preflight(loaded) }
    if (unsupported.isNotEmpty()) {
        InterceptBack { nav.back() }
        ExamPreflightFailedScreen(onBack = { nav.back() })
        return
    }
    val draft = remember(draftJson) { decodePaperDraft(draftJson) }
    val session = remember(loaded, practice, exams, scope, draft) {
        exams.open(loaded, practice, scope).also { opened ->
            if (!practice && draft != null) {
                restorePaperSession(opened, loaded, draft, exams.catalog, exams.platform.clock.nowMs())
            }
        }
    }
    LaunchedEffect(session) {
        while (!session.state.value.finished) {
            session.tick()
            delay(1000)
        }
    }
    var sheetOpen by remember(session) { mutableStateOf(false) }
    var confirm by remember(session) { mutableStateOf<ConfirmSpec?>(null) }
    val state by session.state.collectAsState()
    val result by session.result.collectAsState()
    // RB-5（P0-4）：作答 / 位置变化后去抖合并写草稿；练习模式不存。
    LaunchedEffect(session, practice, state.responses, state.position, state.finished) {
        if (practice || state.finished) return@LaunchedEffect
        delay(DRAFT_SAVE_DEBOUNCE_MS)
        savePaperDraft(repos, loaded, session.state.value, exams.catalog, exams.platform.clock.nowMs())
    }
    val flushDraft: suspend () -> Unit = {
        val current = session.state.value
        if (!practice && !current.finished) {
            savePaperDraft(repos, loaded, current, exams.catalog, exams.platform.clock.nowMs())
        }
    }
    // 交卷：写成绩成功后离开本页去报告；写失败时停在已交卷的作答页并盖重试层，成绩同时进待提交。
    var resultSubmitting by remember(session) { mutableStateOf(false) }
    var resultFailed by remember(session) { mutableStateOf(false) }
    var resultAttempt by remember(session) { mutableStateOf(0) }
    LaunchedEffect(result, resultAttempt) {
        val examResult = result ?: return@LaunchedEffect
        resultSubmitting = true
        val submitted = submitPaperResultWithPending(
            repos = repos,
            paper = loaded,
            result = examResult,
            state = session.state.value,
            catalog = exams.catalog,
        )
        resultSubmitting = false
        if (submitted) {
            // 报告替换掉作答页：从报告返回直接回到来时的页面，而不是已经交卷的试卷。
            nav.back()
            nav.go(Route.PaperReportRoute(loaded.id))
        } else {
            resultFailed = true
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
            // 写成绩期间短暂空白，随后跳报告。
            examResult != null && !resultFailed -> Unit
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
                                ConfirmKind.Exit -> scope.launch {
                                    flushDraft()
                                    nav.back()
                                }
                                ConfirmKind.SubmitSection -> session.submitSection()
                                ConfirmKind.Submit -> session.submit()
                            }
                        },
                    )
                }
                if (examResult != null && resultFailed) {
                    ExamResultSaveFailedOverlay(
                        onRetry = {
                            if (!resultSubmitting) {
                                resultFailed = false
                                resultAttempt += 1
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

/** 作答 / 位置变化后合并写入草稿的等待时间（连续切换不逐次写库）。 */
private const val DRAFT_SAVE_DEBOUNCE_MS = 400L

/** 取试卷（内容模型 → 播放协议由唯一容器负责）；失败时返回 null，页面显示空背景而不是崩溃。 */
internal suspend fun loadPaper(play: PlayRepository, paperId: String): Paper? = try {
    play.paper(paperId)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
