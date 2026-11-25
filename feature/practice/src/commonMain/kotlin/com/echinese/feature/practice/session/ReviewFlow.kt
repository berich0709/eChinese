package com.echinese.feature.practice.session

import com.echinese.core.model.content.Lesson
import com.echinese.core.model.learning.EventContext
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.retryLesson as buildRetryLesson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 复习页的可见阶段：播放中 / 完成页。 */
enum class ReviewPhase {
    Playing,
    Done,
}

/**
 * 复习页的不可变状态。界面只渲染它，不自己判断「该播放还是该显示完成页」。
 *
 * [lesson] 是当前要播放的课时（第一次是先算复习题 id 拼出的整节，再练时是错题子课）；
 * [playId] 是第一次进复习页时的播放 id（错题再练仍用它记事件，AttemptRecorder 才能解析出复习来源）；
 * [source] 是来源（due / wrong …），用于完成页副标题；
 * [result] 是最近一次完成的结果；[retryLesson] 是「错题再练」要播放的课时（没有错题时为 null，入口隐藏）。
 */
data class ReviewFlowState(
    val phase: ReviewPhase,
    val lesson: Lesson,
    val playId: String,
    val source: String,
    val key: Int,
    val result: LessonState? = null,
    val retryLesson: Lesson? = null,
) {
    /** 学习事件上下文：复习统一记到 review / 播放 id 下，AttemptRecorder 据此写学习记录。 */
    val context: EventContext get() = EventContext(REVIEW_CONTEXT_SOURCE, playId)

    /** 完成页副标题的文案键。 */
    val subtitleKey: String get() = reviewSubtitleKey(source)
}

/** 复习事件的上下文来源（与学习页的 "lesson" 区分）。 */
internal const val REVIEW_CONTEXT_SOURCE = "review"

/**
 * 复习页的小状态机（纯 Kotlin，不依赖 Compose）：Playing → Done → Playing（错题再练）→ Done。
 *
 * 复习没有课程节点，完成时不需要写进度；每次再练 key + 1，LessonRuntime 据此重建播放会话，
 * 保证从第一题重新开始。
 */
internal class ReviewFlow(lesson: Lesson, private val source: String) {
    private var generation = 0
    private val playId = lesson.id

    private val _state = MutableStateFlow(
        ReviewFlowState(
            phase = ReviewPhase.Playing,
            lesson = lesson,
            playId = playId,
            source = source,
            key = generation,
        ),
    )
    val state: StateFlow<ReviewFlowState> = _state.asStateFlow()

    /** 播放器走完最后一步：进入完成页，并按错题生成再练课时（没有错题时为 null）。 */
    fun onFinished(result: LessonState): ReviewFlowState {
        val current = _state.value
        if (current.phase != ReviewPhase.Playing) return current
        _state.value = current.copy(
            phase = ReviewPhase.Done,
            result = result,
            retryLesson = buildRetryLesson(current.lesson, result.wrongStepIds),
        )
        return _state.value
    }

    /** 完成页「错题再练」：换 key 重新播放本课错题；没有错题或不在完成页时状态不变。 */
    fun startRetry(): ReviewFlowState {
        val current = _state.value
        if (current.phase != ReviewPhase.Done) return current
        val retry = current.retryLesson ?: return current
        generation += 1
        _state.value = current.copy(
            phase = ReviewPhase.Playing,
            lesson = retry,
            key = generation,
            result = null,
            retryLesson = null,
        )
        return _state.value
    }
}

/** 空课时（服务端没有可练的题）显示空态页，而不是打开一个没有步骤的播放器。 */
internal fun reviewIsEmpty(lesson: Lesson): Boolean = lesson.steps.isEmpty()
