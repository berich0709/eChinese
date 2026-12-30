package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.ai.CloudLearningAiApi
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.overlay.ConfirmSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.Step
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.MediaCache
import com.echinese.core.platform.api.NoopMediaCache
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.engine.exam.session.DefaultExamSession
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepResolver
import com.echinese.engine.step.api.encodeResponse as encodePluginResponse
import com.echinese.feature.exam.run.ConfirmKind
import com.echinese.feature.exam.run.ConfirmSpec
import com.echinese.feature.exam.run.ExamConfirmSheet
import com.echinese.feature.exam.run.ExamLoadingSkeleton
import com.echinese.feature.exam.run.ExamRunScreen
import com.echinese.feature.exam.run.backConfirmation
import com.echinese.feature.exam.run.interceptBack
import com.echinese.feature.exam.run.sectionConfirmation
import com.echinese.feature.exam.run.submitConfirmation
import com.echinese.feature.exam.sheet.AnswerSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlin.reflect.KClass

/**
 * 后端正式考试页面宿主（[Route.OnlineExamRoute]，REQ-006）。
 * 复用 [ExamRuntime] / [ExamRunScreen] / [AnswerSheet] 与 [OnlineExamController]，
 * 完成准备 → 开考/接管 → 作答与节流保存 → 409 会话接管 → 交卷轮询出分 → 逐题回看闭环。
 */
class OnlineExamEntry(
    private val exams: ExamRuntime,
    private val repos: Repositories,
    private val media: MediaCache = NoopMediaCache,
    private val clock: Clock = exams.platform.clock,
    private val cloudLearningAi: CloudLearningAiApi? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.OnlineExamRoute::class
    override val fullScreen: Boolean = true
    override val skinTier: Int = 3

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val target = route as Route.OnlineExamRoute
        val scope = rememberCoroutineScope()
        val controller = remember(target.examId, target.attemptId, repos.examApi) {
            OnlineExamController(
                api = repos.examApi,
                media = media,
                clock = clock,
                uiLang = { repos.settings.settings.value.uiLang },
                scope = scope,
            )
        }
        DisposableEffect(controller) {
            controller.load(target.examId, target.attemptId)
            onDispose { controller.dispose() }
        }
        val phase by controller.phase.collectAsState()
        when (val current = phase) {
            OnlineExamPhase.Loading -> ExamLoadingSkeleton()
            is OnlineExamPhase.NeedAppUpdate -> {
                InterceptBack { nav.back() }
                OnlineExamNeedUpdateScreen(onBack = nav::back)
            }
            is OnlineExamPhase.Error -> {
                InterceptBack { nav.back() }
                OnlineExamErrorScreen(
                    phase = current,
                    onRetry = { controller.load(target.examId, target.attemptId) },
                    onBack = nav::back,
                    onGoVerify = { nav.go(Route.AccountSecurityRoute) },
                )
            }
            is OnlineExamPhase.Preparing -> {
                InterceptBack { nav.back() }
                OnlineExamPrepScreen(
                    phase = current,
                    onRetryMedia = controller::retryFailedMedia,
                    onStart = controller::startExam,
                    onBack = nav::back,
                )
            }
            is OnlineExamPhase.Running -> OnlineExamRunningHost(
                running = current,
                exams = exams,
                controller = controller,
                nav = nav,
            )
            is OnlineExamPhase.Grading -> {
                InterceptBack { nav.back() }
                OnlineExamGradingScreen(
                    phase = current,
                    onRefresh = controller::refreshResultNow,
                    onBack = nav::back,
                )
            }
            is OnlineExamPhase.Result -> {
                val settings by repos.settings.settings.collectAsState()
                InterceptBack { nav.back() }
                OnlineExamResultScreen(
                    phase = current,
                    onBack = nav::back,
                    cloudLearningAi = cloudLearningAi,
                    sessionProvider = { repos.account.session.value },
                    explainLang = settings.explainLang,
                    onReload = controller::refreshResultNow,
                    onOpenFullReview = { questionNumber ->
                        nav.go(
                            Route.AttemptReviewRoute(
                                paperId = current.result.examId.ifBlank { target.examId },
                                questionNumber = questionNumber,
                                attemptId = current.result.attemptId,
                            ),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun OnlineExamRunningHost(
    running: OnlineExamPhase.Running,
    exams: ExamRuntime,
    controller: OnlineExamController,
    nav: Navigator,
) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val paper = running.converted.paper
    val stepsById = remember(paper) { paperStepsById(paper) }
    val session = remember(running.attempt.id, running.restoreEpoch) {
        exams.open(paper, practice = false, scope = scope).also { opened ->
            val engine = opened as? DefaultExamSession
            if (engine != null) {
                val decoded = decodeRestoredForSession(running.restoredPluginResponses, stepsById, exams.catalog)
                engine.restore(
                    startedAtMs = exams.platform.clock.nowMs(),
                    position = running.initialPosition,
                    responses = decoded,
                    submittedSections = running.initialSubmittedSections,
                    timer = running.initialTimer,
                )
            }
        }
    }
    val state by session.state.collectAsState()
    var lastObservedResponses by remember(session) { mutableStateOf(state.responses) }
    var sheetOpen by remember(session) { mutableStateOf(false) }
    var confirm by remember(session) { mutableStateOf<ConfirmSpec?>(null) }

    // 监听作答变更：将客户端插件作答增量送进节流队列（递增 clientSeq + 批量上传）。
    LaunchedEffect(session, state.responses) {
        val prev = lastObservedResponses
        val curr = state.responses
        if (prev !== curr) {
            val allKeys = (prev.keys + curr.keys)
            for (itemId in allKeys) {
                val oldVal = prev[itemId]
                val newVal = curr[itemId]
                if (oldVal != newVal) {
                    val pluginJson = newVal?.let { encodeStepResponse(stepsById[itemId], it, exams.catalog) }
                    controller.onPluginAnswerChanged(itemId, pluginJson)
                }
            }
            lastObservedResponses = curr
        }
    }

    // 驱动本地每秒计时；引擎计时到点自动进入 finished 时立即向后端交卷。
    LaunchedEffect(session) {
        while (!session.state.value.finished) {
            session.tick()
            delay(1_000L)
        }
        controller.submitExam()
    }

    val answered = state.responses.keys
    InterceptBack(enabled = interceptBack(state.finished)) {
        confirm = if (confirm != null) null else backConfirmation(state.finished, practice = false)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            OnlineSyncBanner(
                status = running.syncStatus,
                bannerKey = running.bannerKey,
                onRetry = controller::retrySyncAnswers,
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                ExamRunScreen(
                    session = session,
                    catalog = exams.catalog,
                    audio = exams.platform.audio,
                    recorder = exams.platform.recorder,
                    onClose = { confirm = backConfirmation(state.finished, practice = false) },
                    onOpenSheet = { sheetOpen = true },
                    onFinished = { controller.submitExam() },
                    onSubmitSection = {
                        confirm = sectionConfirmation(paper, answered, state.position.section)
                    },
                    onSubmit = { confirm = submitConfirmation(paper, answered) },
                )
            }
        }
        if (sheetOpen) {
            AnswerSheet(
                session = session,
                onDismiss = { sheetOpen = false },
                onSubmitSection = { confirm = sectionConfirmation(paper, answered, state.position.section) },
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
                        ConfirmKind.Exit -> scope.launch {
                            controller.flushBeforeExit()
                            nav.back()
                        }
                        ConfirmKind.SubmitSection -> scope.launch {
                            val secId = paper.sections.getOrNull(state.position.section)?.id
                            if (secId != null && controller.finishPart(secId)) {
                                session.submitSection()
                            }
                        }
                        ConfirmKind.Submit -> controller.submitExam()
                    }
                },
            )
        }
        if (running.sessionReplaced) {
            ConfirmSheet(
                title = s["exam.hall.online.replaced_title"],
                message = s["exam.hall.online.replaced_desc"],
                primaryText = s["exam.hall.online.replaced_claim"],
                onPrimary = controller::claimReplacedSession,
                onDismiss = {},
                dangerText = s["exam.hall.online.replaced_exit"],
                onDanger = { nav.back() },
            )
        }
    }
}

@Composable
private fun OnlineSyncBanner(
    status: AnswerSyncStatus,
    bannerKey: String?,
    onRetry: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val text = when {
        bannerKey != null -> s[bannerKey]
        status == AnswerSyncStatus.Syncing -> s["exam.hall.online.syncing"]
        status == AnswerSyncStatus.Failed -> s["exam.hall.online.sync_failed"]
        else -> null
    } ?: return
    val isError = bannerKey != null || status == AnswerSyncStatus.Failed
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isError) t.colors.badBg else t.colors.brandSoft)
            .clickable(enabled = isError, role = Role.Button, onClick = onRetry)
            .padding(horizontal = t.spacing.page, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EText(
            text = text,
            style = TextStyles.Micro,
            color = if (isError) t.colors.badDark else t.colors.brandInk,
            maxLines = 1,
        )
    }
}

private fun paperStepsById(paper: Paper): Map<String, Step> =
    paper.sections.flatMap { it.groups }.flatMap { it.items }.associateBy { it.id }

private fun encodeStepResponse(step: Step?, response: Any, catalog: StepCatalog): JsonObject? {
    val target = step ?: return null
    val playable = StepResolver.resolve(target, catalog, StepMode.Exam) as? Resolution.Playable ?: return null
    return runCatching { encodePluginResponse(playable.plugin, response) }.getOrNull()
}

@Suppress("UNCHECKED_CAST")
private fun decodeRestoredForSession(
    raw: Map<String, JsonObject>,
    stepsById: Map<String, Step>,
    catalog: StepCatalog,
): Map<String, Any> = buildMap {
    for ((id, json) in raw) {
        val step = stepsById[id] ?: continue
        val playable = StepResolver.resolve(step, catalog, StepMode.Exam) as? Resolution.Playable ?: continue
        val decoded = runCatching { (playable.plugin as StepPlugin<Any, Any>).decodeResponse(json) }.getOrNull() ?: continue
        put(id, decoded)
    }
}
