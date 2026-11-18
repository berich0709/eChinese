package com.echinese.engine.lesson

import com.echinese.core.model.content.Lesson

/**
 * 错题再练：用本课答错的步骤组成一节新课，宿主拿它新建一个 [LessonSession]。
 *
 * 步骤保持课内原顺序并去重；[wrongStepIds] 为空、或者一个都不在本课里时返回 null
 * （宿主据此隐藏「错题再练」入口）。本函数是纯函数，不改 [LessonSession]，也不记事件：
 * 再练仍然答错时由宿主记 retry_failed。
 */
fun retryLesson(lesson: Lesson, wrongStepIds: List<String>): Lesson? {
    if (wrongStepIds.isEmpty()) return null
    val wrong = wrongStepIds.toSet()
    val steps = lesson.steps.filter { it.id in wrong }
    if (steps.isEmpty()) return null
    return lesson.copy(id = lesson.id + "#retry", steps = steps)
}
