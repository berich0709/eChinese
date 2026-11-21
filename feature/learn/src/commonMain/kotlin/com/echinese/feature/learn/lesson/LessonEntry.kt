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
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.Langs
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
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
import kotlin.reflect.KClass

/**
 * 课时页（[Route.LessonRoute]）宿主：按 lessonId 取课时、按课程树取副标题，再把播放、完成页与
 * 课末错题重做交给 [LessonFlow] / [LessonEntryModel]。中途关闭直接回路径；完成页的「继续」也回路径，
 * 路径因为 completeNode 的乐观进度已经刷新；有下一课时主按钮直接进去下一课（先回路径再压入新课，
 * 不会叠两层课时页）。
 *
 * 首轮有错题时先显示过渡屏，点继续后以复习模式播放错题小课，整个流程结束才写完成进度并进完成页。
 *
 * [audio] 用于完成页点词发音；为空时（例如没有音频能力的宿主）完成页不显示发音图标。
 */
class LessonEntry(
    private val repos: Repositories,
    private val runtime: LessonRuntime,
    /** 课时断点（E-06 接入「保存并退出 / 从上次的步骤继续」）。 */
    private val resume: LessonResumeStore,
    private val audio: AudioPlayer? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.LessonRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.LessonRoute
        val data by produceState<LessonEntryData?>(null, r.courseId, r.nodeId, r.lessonId) {
            value = loadLessonEntry(repos, r, resume)
        }
        val loaded = data
        // 快速加载不显示占位：内容直接淡入；慢加载才显示骨架（见 LessonLoading.kt）。
        LessonLoadingReveal(
            loaded = loaded != null,
            skeleton = { LessonLoadingSkeleton() },
        ) {
            loaded?.let { LessonFlowView(it, r, repos, runtime, nav, resume, audio) }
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
) {
    val model = remember(route.courseId, route.lessonId, route.nodeId, data, resume) {
        LessonEntryModel(
            repos = repos,
            courseId = route.courseId,
            nodeId = route.nodeId,
            lesson = data.lesson,
            subtitle = data.subtitle,
            resume = resume,
            resumeFrom = data.resumeFrom,
            resumeStats = data.resumeStats,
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
                            // 同步记下最后一题（供同一帧的快照使用），再异步写进度、进完成页。
                            if (lastFinished.value == null) lastFinished.value = result
                            scope.launch { model.onFinished(result) }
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
                        onNext = state.next?.let { next ->
                            {
                                // 先弹掉本课，再进入下一课：返回时只回一层就到路径，不会叠两层课时页。
                                nav.back()
                                nav.go(Route.LessonRoute(route.courseId, next.nodeId, next.lessonId))
                            }
                        },
                        onPlayWord = audio?.let { player ->
                            { word: LearnedWord -> word.audio?.let { player.play(it) } }
                        },
                    )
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
): LessonEntryData? {
    val lesson = try {
        repos.courses.lesson(route.lessonId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        return null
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
    return LessonEntryData(resumeLesson(lesson, from), subtitle, from, stats, learnedWords(lesson))
}
