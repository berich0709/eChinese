package com.echinese.feature.learn.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 课时页（[Route.LessonRoute]）宿主：按 lessonId 取课时、按课程树取副标题，再把播放、完成页与
 * 错题再练交给 [LessonFlow] / [LessonEntryModel]。中途关闭直接回路径；完成页的「继续」也回路径，
 * 路径因为 completeNode 的乐观进度已经刷新。
 */
class LessonEntry(
    private val repos: Repositories,
    private val runtime: LessonRuntime,
    /** 课时断点（E-06 接入「保存并退出 / 从上次的步骤继续」）。 */
    private val resume: LessonResumeStore,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.LessonRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.LessonRoute
        val data by produceState<LessonEntryData?>(null, r.courseId, r.nodeId, r.lessonId) {
            value = loadLessonEntry(repos, r)
        }
        val loaded = data
        if (loaded == null) {
            Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))
            return
        }
        LessonFlowView(loaded, r, repos, runtime, nav)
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
) {
    val model = remember(route.courseId, route.lessonId, route.nodeId, data) {
        LessonEntryModel(repos, route.courseId, route.nodeId, data.lesson, data.subtitle)
    }
    val state by model.state.collectAsState()
    val scope = rememberCoroutineScope()
    when (state.phase) {
        LessonPhase.Playing, LessonPhase.Retrying -> runtime.Player(
            lesson = state.lesson,
            onClose = { nav.back() },
            onFinished = { result -> scope.launch { model.onFinished(result) } },
            // 错题再练用复习模式：不再发 XP，答错的题由服务端按 retry 上下文放进复习
            mode = if (state.phase == LessonPhase.Retrying) StepMode.Review else StepMode.Learn,
            context = state.context,
            key = state.key,
        )

        // 第一次完成：先等 completeNode 写完，不提前露出完成页
        LessonPhase.Completing -> Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))

        LessonPhase.Done -> state.result?.let { result ->
            LessonDoneScreen(
                state = result,
                streakDays = state.streakDays,
                isGuest = state.isGuest,
                motion = LocalMotion.current,
                onRetryWrong = if (state.retryLesson != null) {
                    { model.onRetry() }
                } else {
                    null
                },
                onContinue = { nav.back() },
                onSignUp = {
                    // 先离开课时页（返回时停在路径上），再打开登录页保存进度
                    nav.back()
                    nav.go(Route.LoginRoute("save_progress"))
                },
                subtitle = state.subtitle,
            )
        }
    }
}

internal data class LessonEntryData(val lesson: Lesson, val subtitle: String?)

/**
 * 课时 + 副标题。副标题取课程树里父单元与节点的中文标题（如「在饭馆 · 点菜」）；
 * 节点、父单元或中文标题任一取不到就不显示，不影响课时播放。
 */
internal suspend fun loadLessonEntry(repos: Repositories, route: Route.LessonRoute): LessonEntryData? {
    val lesson = try {
        repos.courses.lesson(route.lessonId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        return null
    }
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
    return LessonEntryData(lesson, subtitle)
}
