package com.echinese.engine.lesson.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.StepPhase

/**
 * 续播课已经完成的步骤数。恢复后的课只包含剩余步骤，会话的 index / total 从 0 开始，
 * 进度条要加上这个偏移才能显示整节课里的真实位置。宿主在播放恢复课时提供，其余情况为 0。
 */
val LocalLessonProgressOffset = staticCompositionLocalOf { 0 }

/**
 * 进度条值：已完成的步骤（含断点前的）除以整节课的总步数。
 * [resumeFrom] 为 0 时与 [LessonState.progress] 完全一致。
 */
internal fun lessonProgress(state: LessonState, resumeFrom: Int): Float {
    val total = state.total + resumeFrom
    if (total <= 0) return 1f
    val done = resumeFrom + state.index + if (state.phase == StepPhase.Answering) 0 else 1
    return (done.toFloat() / total).coerceIn(0f, 1f)
}
