package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.content.Lesson
import com.echinese.engine.lesson.LessonState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow

/**
 * 课时页宿主模型：把 [LessonFlow] 和仓库接起来，界面只读 [state]、只往上送事件。
 *
 * 第一次完成时先写 completeNode（乐观进度），再读连续天数和游客状态，最后才让状态机进入完成页；
 * 错题再练完成不写 completeNode。
 */
class LessonEntryModel(
    private val repos: Repositories,
    private val courseId: String,
    private val nodeId: String,
    lesson: Lesson,
    subtitle: String? = null,
) {
    private val flow = LessonFlow(lesson, subtitle)
    val state: StateFlow<LessonFlowState> = flow.state

    /** 播放器走完最后一步。第一次完成会等 completeNode 返回后才显示完成页。 */
    suspend fun onFinished(result: LessonState) {
        val phase = flow.state.value.phase
        if (phase != LessonPhase.Playing && phase != LessonPhase.Retrying) return
        val next = flow.onFinished(result)
        if (!next.awaitingCompletion) return
        try {
            repos.courses.completeNode(courseId, nodeId, result.stars)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 写进度失败不阻塞完成页；恢复联网后以服务端状态为准
        }
        val streakDays = repos.learning.progress(courseId).value.streakDays
        val session = repos.account.session.value
        flow.onCompletionSaved(streakDays = streakDays, isGuest = session == null || session.guest)
    }

    /** 完成页「错题再练」：没有错题时状态机保持不动。 */
    fun onRetry() {
        flow.startRetry()
    }
}
