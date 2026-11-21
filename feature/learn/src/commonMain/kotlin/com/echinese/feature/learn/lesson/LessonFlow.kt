package com.echinese.feature.learn.lesson

import com.echinese.core.model.content.Lesson
import com.echinese.core.model.learning.EventContext
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.done.LearnedPoint
import com.echinese.engine.lesson.retryLesson as buildRetryLesson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 课时页的可见阶段。Completing 是走完最后一步到完成页之间的保存态；
 * RetryIntro 是首轮有错题时的过渡屏（「把刚才错的再练一遍」），点继续后进入 Retrying。
 */
enum class LessonPhase {
    Playing,
    RetryIntro,
    Retrying,
    Completing,
    Done,
}

/**
 * 课时页的不可变状态。界面只渲染它，不自己判断「该播放还是该显示完成页」。
 *
 * [lesson] / [context] / [key] 是当前要播放的课时；[result] 是**首轮**作答的结果，完成页的统计、
 * 星级与 completeNode 都只看它（错题重做的统计不并进来）；[retryLesson] 是过渡屏要播放的错题小课
 * （没有错题时为 null，直接完成）；[awaitingCompletion] 为 true 表示整个流程（含重做）已经走完、
 * 但 completeNode 还没写，界面不显示完成页。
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
    /** 完成节点后算出的下一课（v1 课程树）；为空时完成页不显示「下一课」。 */
    val next: NextLesson? = null,
    /** 完成后再从课程大纲算出的下一课（v2）；与 [next] 二选一。 */
    val nextCourseLesson: CourseNextLesson? = null,
    /** 本课开始前的预计分数（v2）；与 [scoreTo] 同时有值时才显示「预计分数」卡。 */
    val scoreFrom: Int? = null,
    /** 本课完成后的预计分数（v2）。 */
    val scoreTo: Int? = null,
    /** 本课新考点里已经掌握的（v2 完成页「学会的考点」）。 */
    val learnedPoints: List<LearnedPoint> = emptyList(),
    /** 本课小测首轮正确率（0–1）；低于 60% 时完成页次按钮为「再练一遍本课」。 */
    val quizRate: Float? = null,
)

/**
 * 课时页的小状态机（纯 Kotlin，不依赖 Compose）：
 * Playing →（有错题：RetryIntro → Retrying）→ Completing → Done。
 *
 * - 首轮走完有错题：先停在 [LessonPhase.RetryIntro] 显示过渡屏，用户点继续才切到 [LessonPhase.Retrying]；
 *   没有错题或错题不在本课时直接进入 [LessonPhase.Completing]；
 * - 整个流程结束（含重做）才进入 [LessonPhase.Completing]，由宿主写一次 completeNode，
 *   再调 [onCompletionSaved] 进入完成页；
 * - 重做完成不会再次进入过渡屏：再答错的题已经留给服务端按 retry 上下文放进错题本；
 * - 每次再练 key + 1，LessonRuntime 据此重建 LessonSession，保证从第一题重新开始。
 */
class LessonFlow(
    lesson: Lesson,
    subtitle: String? = null,
    context: EventContext = EventContext("lesson", lesson.id),
) {
    private val initialLesson = lesson
    private var generation = 0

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

    /**
     * 播放器走完最后一步。首轮有错题先进过渡屏；重做完成（再错也算）进入保存态。
     * [result] 只在首轮时被采纳为完成页统计，重做的结果不覆盖它。
     */
    fun onFinished(result: LessonState): LessonFlowState {
        val current = _state.value
        return when (current.phase) {
            LessonPhase.Playing -> finishFirstPass(current, result)
            LessonPhase.Retrying -> finishRetry(current)
            else -> current
        }
    }

    private fun finishFirstPass(current: LessonFlowState, result: LessonState): LessonFlowState {
        val retry = buildRetryLesson(initialLesson, result.wrongStepIds)
        val next = current.copy(
            phase = if (retry != null) LessonPhase.RetryIntro else LessonPhase.Completing,
            result = result,
            retryLesson = retry,
            awaitingCompletion = retry == null,
        )
        _state.value = next
        return next
    }

    private fun finishRetry(current: LessonFlowState): LessonFlowState {
        // 再练的结果（含再错的题）不并进完成页统计；错题本由作答事件按 retry 上下文更新。
        val next = current.copy(
            phase = LessonPhase.Completing,
            retryLesson = null,
            awaitingCompletion = true,
        )
        _state.value = next
        return next
    }

    /**
     * 整个流程走完、completeNode 已经写完：进入完成页，带回连续天数、游客状态、下一课与 v2 的完成页数据。
     * 首轮有错题时 [LessonEntryModel] 在过渡屏之前就把完成进度写好了，重做结束后直接用这份数据进完成页。
     */
    fun onCompletionSaved(
        streakDays: Int,
        isGuest: Boolean,
        next: NextLesson? = null,
        nextCourseLesson: CourseNextLesson? = null,
        scoreFrom: Int? = null,
        scoreTo: Int? = null,
        learnedPoints: List<LearnedPoint> = emptyList(),
        quizRate: Float? = null,
    ): LessonFlowState {
        val current = _state.value
        if (!current.awaitingCompletion) return current
        _state.value = current.copy(
            phase = LessonPhase.Done,
            awaitingCompletion = false,
            streakDays = streakDays,
            isGuest = isGuest,
            next = next,
            nextCourseLesson = nextCourseLesson,
            scoreFrom = scoreFrom,
            scoreTo = scoreTo,
            learnedPoints = learnedPoints,
            quizRate = quizRate,
        )
        return _state.value
    }

    /** 过渡屏「继续」：切到错题再练小课，换 key 让播放器从第一题重新开始。 */
    fun startRetry(): LessonFlowState {
        val current = _state.value
        if (current.phase != LessonPhase.RetryIntro) return current
        val retry = current.retryLesson ?: return current
        generation += 1
        _state.value = current.copy(
            phase = LessonPhase.Retrying,
            lesson = retry,
            context = EventContext("retry", initialLesson.id),
            key = generation,
            retryLesson = null,
        )
        return _state.value
    }
}
