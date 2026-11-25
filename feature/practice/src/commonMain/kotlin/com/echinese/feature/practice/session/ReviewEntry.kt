package com.echinese.feature.practice.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.PlayRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.data.study.ReviewItemSource
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.v2.PlayIds
import com.echinese.core.platform.api.Clock
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.step.api.StepMode
import kotlinx.coroutines.CancellationException
import kotlin.reflect.KClass

/**
 * 复习页宿主（[Route.ReviewRoute]）：先从学习记录算出复习题（due / wrong），拼成题组播放 id，
 * 交给 [LessonRuntime] 以复习模式播放，完成后显示 engine:lesson 的完成页。
 * 错题再练用 [ReviewFlow] 的错题子课重新播放。
 *
 * 加载中显示空白底；课时步骤为空时显示空态页；取课时失败也保持空白底（不崩溃），与学习课时页一致。
 */
class ReviewEntry(
    private val repos: RepositoriesV2,
    /** 复习题来源（到期考点 / 最近错题）：从学习记录算，不再经过旧练习仓库。 */
    private val reviewItems: ReviewItemSource,
    private val runtime: LessonRuntime,
    private val clock: Clock,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.ReviewRoute::class
    override val fullScreen = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val review = route as Route.ReviewRoute
        val lesson by produceState<Lesson?>(initialValue = null, review.source) {
            value = loadReviewLesson(repos.play, reviewItems, review.source)
        }
        val loaded = lesson
        when {
            loaded == null -> Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))
            reviewIsEmpty(loaded) -> ReviewEmptyScreen(onBack = { nav.back() })
            else -> ReviewFlowView(loaded, review.source, repos, runtime, clock, nav)
        }
    }
}

/** 复习页渲染器：只读 [ReviewFlowState]，把播放器事件交给状态机。 */
@Composable
private fun ReviewFlowView(
    lesson: Lesson,
    source: String,
    repos: RepositoriesV2,
    runtime: LessonRuntime,
    clock: Clock,
    nav: Navigator,
) {
    val flow = remember(lesson, source) { ReviewFlow(lesson, source) }
    val state by flow.state.collectAsState()
    when (state.phase) {
        ReviewPhase.Playing -> runtime.Player(
            lesson = state.lesson,
            onClose = { nav.back() },
            onFinished = { result -> flow.onFinished(result) },
            mode = StepMode.Review,
            context = state.context,
            key = state.key,
        )

        ReviewPhase.Done -> state.result?.let { result ->
            val session by repos.account.session.collectAsState()
            // 复习不发 XP，但完成页仍显示连续学习天数：按设备时区的日历日从学习记录算；取不到时按 0 处理。
            val streakDays by produceState(0, clock, repos) { value = loadStreakDays(repos, clock) }
            ReviewDoneScreen(
                state = result,
                source = source,
                streakDays = streakDays,
                isGuest = session?.guest ?: true,
                motion = LocalMotion.current,
                onRetryWrong = if (state.retryLesson != null) {
                    { flow.startRetry() }
                } else {
                    null
                },
                onContinue = { nav.back() },
                onSignUp = {
                    // 先离开课时页（返回时停在路径上），再打开登录页保存进度
                    nav.back()
                    nav.go(Route.LoginRoute("save_progress"))
                },
            )
        }
    }
}

/** 连续学习天数：今天（今天没学则从昨天）往前数有作答或完成环节的连续天数；取不到按 0。 */
private suspend fun loadStreakDays(repos: RepositoriesV2, clock: Clock): Int = try {
    val today = localDate(clock.nowMs()).toString()
    repos.study.dailySummaries(today, today).streakDays
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    0
}

/**
 * 先算复习题 id，再用唯一容器的播放实现取课时。
 * 没有可复习的题时返回空课时（页面显示空态）；取课时失败（网络 / 未知来源）返回 null，页面显示空白底而不崩溃。
 */
internal suspend fun loadReviewLesson(
    play: PlayRepository,
    reviewItems: ReviewItemSource,
    source: String,
): Lesson? = try {
    val itemIds = reviewItems.itemIds(source)
    if (itemIds.isEmpty()) {
        Lesson(id = REVIEW_PLAY_KEY_PREFIX + source)
    } else {
        play.lesson(PlayIds.items(REVIEW_PLAY_KEY_PREFIX + source, itemIds))
    }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** 复习题组播放 id 的来源前缀（与 AttemptRecorder 的题组来源约定一致）。 */
internal const val REVIEW_PLAY_KEY_PREFIX = "review:"
