package com.echinese.feature.learn.lesson

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.course.PlayIds
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.MediaCache
import com.echinese.core.platform.api.NoopMediaCache
import com.echinese.core.platform.api.Recorder
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.lessonSections
import com.echinese.engine.lesson.ui.LocalLessonSectionLabels
import com.echinese.engine.lesson.ui.LessonEmptyScreen
import com.echinese.engine.lesson.ui.done.DoneNextLesson
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import com.echinese.engine.step.api.StepMode
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 课时页（[Route.LessonRoute]）宿主：按 lessonId（repos 播放 id）取课时、按课程大纲取副标题，再把播放、
 * 完成页与课末错题重做交给 [LessonFlow] / [LessonEntryModel]。中途关闭直接回来源页；完成页的「继续」回来源页，
 * 有下一课时主按钮直接进去下一课（先回来源页再压入新课，不会叠两层课时页）。
 *
 * 首轮有错题时先显示过渡屏，点继续后以复习模式播放错题小课；完成进度在首轮结束时已经写好（B-4），
 * 整个流程结束后才显示完成页。
 *
 * [audio] 用于播放器里的发音；为空时（例如没有音频能力的宿主）不提供发音能力。
 *
 * 快速测试（V-18，placement: 前缀的题组）走同一套播放器，走完最后一题不显示完成页：
 * 交卷（study.submitPlacement）后弹掉本课，直接进入 P04 结果页（[Route.PlanResultRoute]）。
 */
class LessonEntry(
    private val repos: Repositories,
    private val runtime: LessonRuntime,
    /** 课时断点（E-06 接入「保存并退出 / 从上次的步骤继续」）。 */
    private val resume: LessonResumeStore,
    /** 完成页的连续学习天数按设备时区算日历日（与今日计划同一口径）。 */
    private val clock: Clock,
    private val audio: AudioPlayer? = null,
    private val media: MediaCache = NoopMediaCache,
    private val recorder: Recorder? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.LessonRoute::class
    override val skinTier: Int = 3

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.LessonRoute
        val loadState by produceState<LessonLoadResult>(LessonLoadResult.Loading, r.courseId, r.nodeId, r.lessonId, repos) {
            val res = loadLessonEntry(repos, r, resume)
            value = if (res != null) LessonLoadResult.Ready(res) else LessonLoadResult.Failed
        }
        val current = loadState
        // 快速加载不显示占位：内容直接淡入；慢加载才显示骨架（见 LessonLoading.kt）；加载失败立即进入可返回空态。
        LessonLoadingReveal(
            loaded = current !is LessonLoadResult.Loading,
            skeleton = { LessonLoadingSkeleton(onClose = { nav.back() }) },
        ) {
            when (current) {
                LessonLoadResult.Loading -> Unit
                LessonLoadResult.Failed -> LessonEmptyScreen(onBack = { nav.back() })
                is LessonLoadResult.Ready -> {
                    val it = current.data
                    if (lessonIsEmpty(it.lesson)) {
                        // P1-16：没有可学步骤时不打开播放器，宿主直接显示空态并可返回。
                        LessonEmptyScreen(onBack = { nav.back() })
                    } else {
                        LessonFlowView(
                            data = it,
                            route = r,
                            repos = repos,
                            runtime = runtime,
                            nav = nav,
                            resume = resume,
                            audio = audio,
                            media = media,
                            recorder = recorder,
                            clock = clock,
                        )
                    }
                }
            }
        }
    }
}

private sealed interface LessonLoadResult {
    data object Loading : LessonLoadResult
    data class Ready(val data: LessonEntryData) : LessonLoadResult
    data object Failed : LessonLoadResult
}

/** 课时页渲染器：只读 [LessonFlowState]，把用户事件交给 [LessonEntryModel]。 */
@Composable
private fun LessonFlowView(
    data: LessonEntryData,
    route: Route.LessonRoute,
    repos: Repositories,
    runtime: LessonRuntime,
    nav: Navigator,
    resume: LessonResumeStore,
    audio: AudioPlayer?,
    media: MediaCache = NoopMediaCache,
    recorder: Recorder? = null,
    clock: Clock,
) {
    // 今天的播放（PlayIds.today）完成页换成 P17 的今天完成页；其余是 engine:lesson 的课时完成页。
    val isToday = PlayIds.parse(route.lessonId) is PlayIds.Target.Today
    // 快速测试（V-18）：走完最后一题不显示完成页，交卷后进 P04 结果页。
    val placement = remember(route.lessonId) { placementPlayOf(route.lessonId) }
    val model = remember(route.courseId, route.lessonId, route.nodeId, data, resume, clock) {
        LessonEntryModel(
            repos = repos,
            clock = clock,
            courseId = route.courseId,
            lesson = data.lesson,
            subtitle = data.subtitle,
            resume = resume,
            resumeFrom = data.resumeFrom,
            resumeStats = data.resumeStats,
            catalog = runtime.catalog,
            fullLesson = data.fullLesson,
            scoreFrom = data.scoreFrom,
        )
    }
    val state by model.state.collectAsState()
    val strings = LocalStrings.current
    // 整课的环节：续播 / 重做的课时只含部分步骤，顶部标签行仍按整课显示（B-2）。
    val fullSections = remember(data.fullLesson) { lessonSections(data.fullLesson.steps) }
    // 后端课程按大纲里的实际环节列表显示（没有可播放步骤的环节也占一个标签）；演示课 / 取不到大纲时按步骤算。
    val sectionKinds = remember(data.sections, fullSections) {
        data.sections.map { it.kind }.ifEmpty { fullSections }
    }
    // 后端课程的环节 kind 是 se_ id：把大纲里的环节标题交给播放页作标签（本地演示课的固定五种不传）。
    val sectionLabels = remember(data.sections, strings.lang) {
        data.sections.associate { section -> section.kind to section.summary[strings.lang] }
            .filterValues { it.isNotBlank() }
    }
    val settings by repos.settings.settings.collectAsState()
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    val fadeMillis = remember(motion) { MotionSpec.of(motion).overlay.contentFadeMillis }
    // 完成页从最后一题淡入：Off 档位第一帧就是终态，不播放透明度过渡。
    val doneAlpha = remember(state.phase, fadeMillis) {
        Animatable(if (state.phase == LessonPhase.Done && fadeMillis > 0) 0f else 1f)
    }
    // 完成页完全盖上最后一题后就不再绘制快照，避免一层看不见的页面一直留在组合里。
    var doneSettled by remember(state.phase, fadeMillis) { mutableStateOf(fadeMillis <= 0) }
    // 最后一题的静态快照：首轮 / 错题重做各记一次（换 key 时重置）。保存与完成页淡入期间都画它，
    // 避免重做结束后露出首轮的最后一题。
    val lastFinished = remember(state.key) { mutableStateOf<LessonState?>(null) }
    // 快速测试交卷中：防止重复提交 / 重复导航（onFinished 可能被重复回调）。
    var placementSubmitting by remember(route.lessonId) { mutableStateOf(false) }
    LaunchedEffect(state.phase, fadeMillis) {
        if (state.phase == LessonPhase.Done && fadeMillis > 0) {
            doneAlpha.animateTo(1f, tween(fadeMillis, easing = LinearOutSlowInEasing))
            doneSettled = true
        }
    }
    when (state.phase) {
        LessonPhase.Playing, LessonPhase.Retrying -> {
            // 进度偏移交给会话的 progressBefore：续播 = 断点前的步数，错题重做 = 首轮整课的步数
            // （进度条分母变成「首轮 + N」，B-3）。环节标签始终按整课显示（B-2）。
            val retrying = state.phase == LessonPhase.Retrying
            // 引擎在走完最后一步的同一帧把播放器收掉，然后才回调 onFinished；完成写入（完成页数据）
            // 还要等一两帧。这里在同一帧记下最后一题并画在播放器上层，避免中间露出一帧背景色。
            Box(Modifier.fillMaxSize()) {
                LessonFocusBarHost(
                    route = route,
                    lesson = data.fullLesson,
                    learnedWords = data.learnedWords,
                    repos = repos,
                    audio = audio,
                    recorder = recorder,
                    media = media,
                ) {
                    CompositionLocalProvider(LocalLessonSectionLabels provides sectionLabels) {
                        runtime.Player(
                            lesson = state.lesson,
                            onClose = { result ->
                                if (model.state.value.phase == LessonPhase.Playing) {
                                    scope.launch {
                                        model.saveResume(result)
                                        nav.back()
                                    }
                                } else {
                                    nav.back()
                                }
                            },
                            onFinished = { result ->
                                if (placement != null) {
                                    if (!placementSubmitting) {
                                        placementSubmitting = true
                                        if (lastFinished.value == null) lastFinished.value = result
                                        scope.launch {
                                            submitPlacementPlay(repos, placement, result, data.fullLesson, runtime.catalog)
                                            nav.back()
                                            nav.go(Route.PlanResultRoute)
                                        }
                                    }
                                } else {
                                    if (lastFinished.value == null) lastFinished.value = result
                                    scope.launch { model.onFinished(result) }
                                }
                            },
                            mode = if (retrying) StepMode.Review else StepMode.Learn,
                            context = state.context,
                            key = state.key,
                            sections = sectionKinds,
                            progressBefore = if (retrying) data.fullLesson.steps.size else data.resumeFrom,
                            retry = retrying,
                            isPlacement = placement != null,
                        )
                    }
                }
                lastFinished.value?.let { frozen ->
                    LessonSnapshot(
                        state = frozen,
                        catalog = runtime.catalog,
                        settings = settings,
                        audio = audio,
                    )
                }
            }
        }

        // 首轮有错题：先停一屏过渡，用户点继续后再进错题小课。
        LessonPhase.RetryIntro -> LessonRetryIntro(
            wrongCount = state.retryLesson?.steps?.size ?: 0,
            onContinue = { model.onStartRetry() },
        )

        // 整个流程（含重做）走完：先等完成页数据取好。期间继续显示最后一题，不露出整屏背景色。
        LessonPhase.Completing -> (lastFinished.value ?: state.result)?.let { result ->
            LessonSnapshot(
                state = result,
                catalog = runtime.catalog,
                settings = settings,
                audio = audio,
            )
        }

        LessonPhase.Done -> state.result?.let { result ->
            // 答题纸：用首轮作答记录 + 本次实际播放的步骤；错题重做的作答不进答题纸。
            // 续播时 data.lesson 只有剩余步骤，避免把上次已答的题误标成未作答。
            val sheetCells = remember(result, data.lesson, runtime.catalog) {
                answerSheetCells(data.lesson.steps, result.answers, runtime.catalog)
            }
            var openSheetCell by remember(state.key) { mutableStateOf<AnswerSheetCell?>(null) }
            val sheetContent: (@Composable () -> Unit)? = if (sheetCells.isEmpty()) {
                null
            } else {
                { AnswerSheetCard(cells = sheetCells, onOpen = { openSheetCell = it }) }
            }
            Box(Modifier.fillMaxSize()) {
                // 完成页的底：最后一题。完成页按 overlay.contentFadeMillis 从它上面淡入。
                if (!doneSettled) {
                    LessonSnapshot(
                        state = lastFinished.value ?: result,
                        catalog = runtime.catalog,
                        settings = settings,
                        audio = audio,
                    )
                }
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = doneAlpha.value }) {
                    if (isToday) {
                        TodayDoneScreen(
                            minutes = elapsedMinutes(result),
                            streakDays = state.streakDays,
                            learnedPoints = state.learnedPoints,
                            scoreFrom = state.scoreFrom,
                            scoreTo = state.scoreTo,
                            onContinue = { nav.back() },
                        )
                    } else {
                        // 下一课的文案取课程大纲（teaser → scene 回退），点击先弹掉本课再进下一课的课页（P08）。
                        val nextOutline = data.nextLesson
                        val next = nextOutline?.let { lesson ->
                            DoneNextLesson(
                                lessonId = lesson.id,
                                order = lesson.order,
                                title = lesson.title[strings.lang],
                                minutes = lesson.estMinutes,
                                subtitle = nextLessonSubtitle(lesson, strings.lang),
                            )
                        }
                        val goNext: (() -> Unit)? = next?.let {
                            {
                                nav.back()
                                nav.go(Route.LessonRoute(route.courseId, PlayIds.NODE, PlayIds.lesson(it.lessonId)))
                            }
                        }
                        LessonDoneScreen(
                            state = result,
                            streakDays = state.streakDays,
                            isGuest = state.isGuest,
                            motion = motion,
                            onRetryWrong = null,
                            onContinue = { nav.back() },
                            onSignUp = {
                                // 先离开课时页（返回时停在来源页），再打开登录页保存进度
                                nav.back()
                                nav.go(Route.LoginRoute("save_progress"))
                            },
                            subtitle = state.subtitle,
                            onNext = goNext,
                            learnedPoints = state.learnedPoints,
                            lessonOrder = data.lessonOrder,
                            lessonTitle = data.lessonTitle[strings.lang],
                            nextLesson = next,
                            answerSheet = sheetContent,
                        )
                    }
                }
                // 面板独立于完成页（LazyColumn）绘制，避免被列表裁掉。
                openSheetCell?.let { cell ->
                    AnswerSheetPanel(
                        cell = cell,
                        catalog = runtime.catalog,
                        audio = audio,
                        onDismiss = { openSheetCell = null },
                        onGoMistakes = {
                            openSheetCell = null
                            nav.back()
                            nav.go(Route.BookRoute(MISTAKES_BOOK_ID))
                        },
                        pinyinDisplay = settings.pinyinDisplay,
                    )
                }
            }
        }
    }
}

/** 书房错题本的 BookRoute id（feature:practice 的 MistakesBook 用同一个 id）。 */
private const val MISTAKES_BOOK_ID = "mistakes"

/** 课时步骤为空（内容解析后没有可学步骤）：宿主显示空态页，不创建空播放器。 */
internal fun lessonIsEmpty(lesson: Lesson): Boolean = lesson.steps.isEmpty()
