package com.echinese.engine.lesson

import com.echinese.core.model.content.Lesson

/** 重做步骤的来源标签（Step.tag）：课时页据此显示「之前的错题」。 */
private const val RETRY_TAG = "retry"

/**
 * 错题再练：用本课答错的步骤组成一节新课，宿主拿它新建一个 [LessonSession]。
 *
 * 步骤保持课内原顺序并去重，并统一标上 `tag = retry`（界面显示「之前的错题」，作答事件按 retry 上报）；
 * 宿主用复习模式播放，不再发 XP。课首的热身题也一并改成 retry：这一遍它们的身份是「之前的错题」。
 *
 * [wrongStepIds] 为空、或者一个都不在本课里时返回 null（宿主据此跳过过渡屏、直接完成本课）。
 * 本函数是纯函数，不改 [LessonSession]，也不记事件：再练仍然答错时由宿主记 retry_failed。
 */
fun retryLesson(lesson: Lesson, wrongStepIds: List<String>): Lesson? {
    if (wrongStepIds.isEmpty()) return null
    val wrong = wrongStepIds.toSet()
    val steps = lesson.steps.filter { it.id in wrong }.map { it.copy(tag = RETRY_TAG) }
    if (steps.isEmpty()) return null
    return lesson.copy(id = lesson.id + "#retry", steps = steps)
}
