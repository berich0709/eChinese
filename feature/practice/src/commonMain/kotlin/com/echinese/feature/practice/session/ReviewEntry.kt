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
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.step.api.StepMode
import kotlinx.coroutines.CancellationException
import kotlin.reflect.KClass

/**
 * 复习页宿主（[Route.ReviewRoute]）：按来源取服务端编排好的一节课，交给 [LessonRuntime] 以复习模式播放，
 * 完成后显示 engine:lesson 的完成页。错题再练用 [ReviewFlow] 的错题子课重新播放。
 *
 * 加载中显示空白底；课时步骤为空时显示空态页；取课时失败也保持空白底（不崩溃），与学习课时页一致。
 */
class ReviewEntry(
    private val repos: Repositories,
    private val runtime: LessonRuntime,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.ReviewRoute::class
    override val fullScreen = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val review = route as Route.ReviewRoute
        val lesson by produceState<Lesson?>(initialValue = null, review.source) {
            value = loadReviewLesson(repos, review.source)
        }
        val loaded = lesson
        when {
            loaded == null -> Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))
            reviewIsEmpty(loaded) -> ReviewEmptyScreen(onBack = { nav.back() })
            else -> ReviewFlowView(loaded, review.source, repos, runtime, nav)
        }
    }
}

/** 复习页渲染器：只读 [ReviewFlowState]，把播放器事件交给状态机。 */
@Composable
private fun ReviewFlowView(
    lesson: Lesson,
    source: String,
    repos: Repositories,
    runtime: LessonRuntime,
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
            val settings by repos.settings.settings.collectAsState()
            val session by repos.account.session.collectAsState()
            val courseId = settings.currentCourseId
            // 复习不发 XP，但完成页仍显示连续学习天数：取当前课程进度；没有当前课程时按 0 处理。
            val streakDays = remember(courseId) {
                courseId?.let { repos.learning.progress(it).value.streakDays } ?: 0
            }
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

/** 取服务端编排的复习课时；失败（网络 / 未知来源）返回 null，页面显示空白底而不是崩溃。 */
internal suspend fun loadReviewLesson(repos: Repositories, source: String): Lesson? = try {
    repos.learning.practiceLesson(source)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
