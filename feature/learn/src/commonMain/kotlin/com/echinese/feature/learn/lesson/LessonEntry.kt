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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.Langs
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.v2.PlayIds
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.engine.lesson.LessonResumeStats
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.resumeLesson
import com.echinese.engine.lesson.ui.LocalLessonProgressOffset
import com.echinese.engine.lesson.ui.done.LearnedWord
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import com.echinese.engine.step.api.StepMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.reflect.KClass

/**
 * 课时页（[Route.LessonRoute]）宿主：按 lessonId 取课时、按课程树取副标题，再把播放、完成页与
 * 课末错题重做交给 [LessonFlow] / [LessonEntryModel]。中途关闭直接回路径；完成页的「继续」也回路径，
 * 路径因为 completeNode 的乐观进度已经刷新；有下一课时主按钮直接进去下一课（先回路径再压入新课，
 * 不会叠两层课时页）。
 *
 * 首轮有错题时先显示过渡屏，点继续后以复习模式播放错题小课；完成进度在首轮结束时已经写好（B-4），
 * 整个流程结束后才显示完成页。
 *
 * [audio] 用于完成页点词发音；为空时（例如没有音频能力的宿主）完成页不显示发音图标。
 * [v2] 用于 v2 播放 id 的完成页数据（预计分数变化、学会的考点、课程大纲里的下一课）；v1 传 null。
 *
 * 快速测试（V-18，placement: 前缀的题组）走同一套播放器，走完最后一题不显示完成页：
 * 交卷（v2.study.submitPlacement）后弹掉本课，直接进入 P04 结果页（[Route.PlanResultRoute]）。
 */
class LessonEntry(
    private val repos: Repositories,
    private val runtime: LessonRuntime,
    /** 课时断点（E-06 接入「保存并退出 / 从上次的步骤继续」）。 */
    private val resume: LessonResumeStore,
    private val audio: AudioPlayer? = null,
    private val v2: RepositoriesV2? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.LessonRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.LessonRoute
        // 完成页「再练一遍本课」：换 key 重新加载数据（重新记下开始前的预计分数）并从头播放。
        var replay by remember { mutableStateOf(0) }
        // key 变化时连 produceState 的初始值一起重建：先回到加载态，播放器与完成页的临时状态全部丢弃。
        key(replay) {
            val data by produceState<LessonEntryData?>(null, r.courseId, r.nodeId, r.lessonId, v2) {
                value = loadLessonEntry(repos, r, resume, v2)
            }
            val loaded = data
            // 快速加载不显示占位：内容直接淡入；慢加载才显示骨架（见 LessonLoading.kt）。
            LessonLoadingReveal(
                loaded = loaded != null,
                skeleton = { LessonLoadingSkeleton() },
            ) {
                loaded?.let {
                    LessonFlowView(
                        data = it,
                        route = r,
                        repos = repos,
                        runtime = runtime,
                        nav = nav,
                        resume = resume,
                        audio = audio,
                        v2 = v2,
                        onReplay = { replay += 1 },
                    )
                }
            }
        }
    }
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
    v2: RepositoriesV2?,
    onReplay: () -> Unit,
) {
    // 今天的播放（PlayIds.today）完成页换成 P17 的今天完成页；其余仍是 engine:lesson 的课时完成页。
    val isToday = v2 != null && PlayIds.parse(route.lessonId) is PlayIds.Target.Today
    // 快速测试（V-18）：走完最后一题不显示完成页，交卷后进 P04 结果页。
    val placement = remember(route.lessonId, v2) { v2?.let { placementPlayOf(route.lessonId) } }
    val model = remember(route.courseId, route.lessonId, route.nodeId, data, resume, v2) {
        LessonEntryModel(
            repos = repos,
            courseId = route.courseId,
            nodeId = route.nodeId,
            lesson = data.lesson,
            subtitle = data.subtitle,
            resume = resume,
            resumeFrom = data.resumeFrom,
            resumeStats = data.resumeStats,
            v2 = v2,
            catalog = runtime.catalog,
            fullLesson = data.fullLesson,
            scoreFrom = data.scoreFrom,
        )
    }
    val state by model.state.collectAsState()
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
            // 续播课只含剩余步骤，进度条要加上断点前的步数；错题再练从小课第一步开始。
            val progressOffset = if (state.phase == LessonPhase.Playing) data.resumeFrom else 0
            // 引擎在走完最后一步的同一帧把播放器收掉，然后才回调 onFinished；完成写入（completeNode）
            // 还要等一两帧。这里在同一帧记下最后一题并画在播放器上层，避免中间露出一帧背景色。
            CompositionLocalProvider(LocalLessonProgressOffset provides progressOffset) {
                Box(Modifier.fillMaxSize()) {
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
                                // 快速测试：冻结最后一题（不显示完成页），交卷后弹掉本课进 P04 结果页。
                                if (!placementSubmitting) {
                                    placementSubmitting = true
                                    if (lastFinished.value == null) lastFinished.value = result
                                    scope.launch {
                                        submitPlacementPlay(v2, placement, result, data.fullLesson, runtime.catalog)
                                        nav.back()
                                        nav.go(Route.PlanResultRoute)
                                    }
                                }
                            } else {
                                // 同步记下最后一题（供同一帧的快照使用），再异步写进度、进完成页。
                                if (lastFinished.value == null) lastFinished.value = result
                                scope.launch { model.onFinished(result) }
                            }
                        },
                        // 错题再练用复习模式：不再发 XP；步骤本身已标 tag = retry，作答按「之前的错题」上报
                        mode = if (state.phase == LessonPhase.Retrying) StepMode.Review else StepMode.Learn,
                        context = state.context,
                        key = state.key,
                    )
                    lastFinished.value?.let { frozen ->
                        LessonSnapshot(
                            state = frozen,
                            resumeFrom = data.resumeFrom,
                            catalog = runtime.catalog,
                            settings = settings,
                            audio = audio,
                        )
                    }
                }
            }
        }

        // 首轮有错题：先停一屏过渡，用户点继续后再进错题小课。
        LessonPhase.RetryIntro -> LessonRetryIntro(
            wrongCount = state.retryLesson?.steps?.size ?: 0,
            onContinue = { model.onStartRetry() },
        )

        // 整个流程（含重做）走完：先等 completeNode 写完。期间继续显示最后一题，不露出整屏背景色。
        LessonPhase.Completing -> (lastFinished.value ?: state.result)?.let { result ->
            LessonSnapshot(
                state = result,
                resumeFrom = data.resumeFrom,
                catalog = runtime.catalog,
                settings = settings,
                audio = audio,
            )
        }

        LessonPhase.Done -> state.result?.let { result ->
            Box(Modifier.fillMaxSize()) {
                // 完成页的底：最后一题。完成页按 overlay.contentFadeMillis 从它上面淡入。
                if (!doneSettled) {
                    LessonSnapshot(
                        state = lastFinished.value ?: result,
                        resumeFrom = data.resumeFrom,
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
                        val nextLesson = state.next
                        val nextCourse = state.nextCourseLesson
                        val goNext: (() -> Unit)? = when {
                            nextCourse != null -> {
                                {
                                    // 先弹掉本课，再进入下一课的课页（P08）；返回时不会叠两层课时页。
                                    nav.back()
                                    nav.go(Route.CourseLessonRoute(route.courseId, nextCourse.lessonId))
                                }
                            }

                            nextLesson != null -> {
                                {
                                    // v1：先弹掉本课，再进入下一课；返回时只回一层就到路径。
                                    nav.back()
                                    nav.go(Route.LessonRoute(route.courseId, nextLesson.nodeId, nextLesson.lessonId))
                                }
                            }

                            else -> null
                        }
                        LessonDoneScreen(
                            state = result,
                            streakDays = state.streakDays,
                            isGuest = state.isGuest,
                            motion = motion,
                            onContinue = { nav.back() },
                            onSignUp = {
                                // 先离开课时页（返回时停在路径上），再打开登录页保存进度
                                nav.back()
                                nav.go(Route.LoginRoute("save_progress"))
                            },
                            subtitle = state.subtitle,
                            learnedWords = data.learnedWords,
                            onNext = goNext,
                            onPlayWord = audio?.let { player ->
                                { word: LearnedWord -> word.audio?.let { player.play(it) } }
                            },
                            scoreFrom = state.scoreFrom,
                            scoreTo = state.scoreTo,
                            learnedPoints = state.learnedPoints,
                            onRetryLesson = state.quizRate?.takeIf { it < QUIZ_RETRY_RATE }?.let { onReplay },
                        )
                    }
                }
            }
        }
    }
}

/**
 * 课时 + 副标题 + 断点。进度按步骤保存，下次进入从退出那一步继续：
 * [lesson] 已经是用 [resumeLesson] 截好的剩余步骤，[resumeFrom] 是原课时里的起始下标，
 * [resumeStats] 是断点里已经答过的统计（完成页加回去）。
 */
internal data class LessonEntryData(
    val lesson: Lesson,
    val subtitle: String?,
    val resumeFrom: Int = 0,
    val resumeStats: LessonResumeStats = LessonResumeStats.Empty,
    /** 本课学到的词：取完整课时的 word_card（续播课时只有剩余步骤，不能拿它算）。 */
    val learnedWords: List<LearnedWord> = emptyList(),
    /** 完整课时（未按断点裁剪）：完成页小测正确率与学到的词都看它。 */
    val fullLesson: Lesson = lesson,
    /** 本课开始前的预计分数（v2）；v1 或取不到时为 null，完成页不显示预计分数卡。 */
    val scoreFrom: Int? = null,
)

/**
 * 课时 + 副标题 + 断点。副标题取课程树里父单元与节点的中文标题（如「在饭馆 · 点菜」）；
 * 节点、父单元或中文标题任一取不到就不显示，不影响课时播放。
 * 断点下标无效（越界）时按从头开始处理，坏统计 JSON 由 [LessonResumeStats.fromJson] 降级为 0。
 */
internal suspend fun loadLessonEntry(
    repos: Repositories,
    route: Route.LessonRoute,
    resume: LessonResumeStore? = null,
    v2: RepositoriesV2? = null,
): LessonEntryData? {
    val lesson = try {
        repos.courses.lesson(route.lessonId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        return null
    }
    val v2Target = if (v2 != null) PlayIds.parse(route.lessonId) else null
    // 课时与今天的播放都记下开始前的预计分数：完成页要显示「a → b」。
    val scoreFrom = if (
        v2 != null && (v2Target is PlayIds.Target.Lesson || v2Target is PlayIds.Target.Today)
    ) {
        loadScoreFrom(v2)
    } else {
        null
    }
    val stored = try {
        resume?.load(lesson.id)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
    val valid = stored?.takeIf { it.stepIndex in lesson.steps.indices }
    val from = valid?.stepIndex ?: 0
    val stats = valid?.let { LessonResumeStats.fromJson(it.statsJson) } ?: LessonResumeStats.Empty
    val tree = try {
        repos.courses.tree(route.courseId).first()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
    val subtitle = tree?.let { t ->
        val node = t.nodes.firstOrNull { it.id == route.nodeId } ?: return@let null
        val unit = node.parentId?.let { parentId -> t.nodes.firstOrNull { it.id == parentId } } ?: return@let null
        val unitTitle = unit.title.values[Langs.ZH]?.takeIf { it.isNotBlank() } ?: return@let null
        val nodeTitle = node.title.values[Langs.ZH]?.takeIf { it.isNotBlank() } ?: return@let null
        "$unitTitle · $nodeTitle"
    }
    return LessonEntryData(
        lesson = resumeLesson(lesson, from),
        subtitle = subtitle,
        resumeFrom = from,
        resumeStats = stats,
        learnedWords = learnedWords(lesson),
        fullLesson = lesson,
        scoreFrom = scoreFrom,
    )
}

/** 开始播放前记下当前预计分数；取不到按 null 处理（完成页只是不显示预计分数卡）。 */
private suspend fun loadScoreFrom(v2: RepositoriesV2): Int? = try {
    v2.study.scoreEstimate().first()?.total?.roundToInt()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** 小测首轮正确率低于这个值时，完成页建议「再练一遍本课」。 */
private const val QUIZ_RETRY_RATE = 0.6f
