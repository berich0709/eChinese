package com.echinese.feature.learn.lesson

import com.echinese.core.model.content.Lesson
import com.echinese.core.model.learning.EventContext
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.retryLesson as buildRetryLesson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 课时页的可见阶段。Completing 是走完最后一步到完成页之间的保存态。 */
enum class LessonPhase {
    Playing,
    Completing,
    Done,
    Retrying,
}

/**
 * 课时页的不可变状态。界面只渲染它，不自己判断「该播放还是该显示完成页」。
 *
 * [lesson] / [context] / [key] 是当前要播放的课时；[result] 是最近一次完成的结果；
 * [retryLesson] 是「错题再练」要播放的课时（没有错题时为 null，入口隐藏）；
 * [awaitingCompletion] 为 true 表示第一次完成还没写 completeNode，界面不显示完成页。
 */
data class LessonFlowState(
    val phase: LessonPhase,
    val lesson: Lesson,
    val context: EventContext,
    val key: Int,
    val result: LessonState? = null,
    val retryLesson: Lesson? = null,
    val awaitingCompletion: Boolean = false,
    val streakDays: Int = 0,
    val isGuest: Boolean = false,
    val subtitle: String? = null,
    /** 完成节点后算出的下一课；为空时完成页不显示「下一课」。 */
    val next: NextLesson? = null,
)

/**
 * 课时页的小状态机（纯 Kotlin，不依赖 Compose）：Playing → Completing → Done → Retrying → Done。
 *
 * - 第一次完成进入 [LessonPhase.Completing]，由宿主先写 completeNode，再调 [onCompletionSaved] 进入完成页；
 * - 错题再练的完成直接回到 [LessonPhase.Done]，不会再次要求写 completeNode；
 * - 每次再练 key + 1，LessonRuntime 据此重建 LessonSession，保证从第一题重新开始。
 */
class LessonFlow(
    lesson: Lesson,
    subtitle: String? = null,
    context: EventContext = EventContext("lesson", lesson.id),
) {
    private val initialLesson = lesson
    private var generation = 0
    private var firstFinished = false

    private val _state = MutableStateFlow(
        LessonFlowState(
            phase = LessonPhase.Playing,
            lesson = lesson,
            context = context,
            key = generation,
            subtitle = subtitle,
        ),
    )
    val state: StateFlow<LessonFlowState> = _state.asStateFlow()

    /** 播放器走完最后一步。第一次完成等待宿主保存；再练完成直接回完成页。 */
    fun onFinished(result: LessonState): LessonFlowState {
        val current = _state.value
        if (current.phase != LessonPhase.Playing && current.phase != LessonPhase.Retrying) return current
        val first = !firstFinished
        if (first) firstFinished = true
        val sourceLesson = if (first) initialLesson else current.lesson
        _state.value = current.copy(
            phase = if (first) LessonPhase.Completing else LessonPhase.Done,
            result = result,
            retryLesson = buildRetryLesson(sourceLesson, result.wrongStepIds),
            awaitingCompletion = first,
        )
        return _state.value
    }

    /** 第一次完成的 completeNode 已经写完：进入完成页，带回连续天数、游客状态与下一课。 */
    fun onCompletionSaved(streakDays: Int, isGuest: Boolean, next: NextLesson? = null): LessonFlowState {
        val current = _state.value
        if (!current.awaitingCompletion) return current
        _state.value = current.copy(
            phase = LessonPhase.Done,
            awaitingCompletion = false,
            streakDays = streakDays,
            isGuest = isGuest,
            next = next,
        )
        return _state.value
    }

    /** 完成页「错题再练」：切到再练课时，换 key 让播放器重新开始。 */
    fun startRetry(): LessonFlowState {
        val current = _state.value
        if (current.phase != LessonPhase.Done) return current
        val retry = current.retryLesson ?: return current
        generation += 1
        _state.value = current.copy(
            phase = LessonPhase.Retrying,
            lesson = retry,
            context = EventContext("retry", initialLesson.id),
            key = generation,
            result = null,
            retryLesson = null,
            awaitingCompletion = false,
        )
        return _state.value
    }
}
