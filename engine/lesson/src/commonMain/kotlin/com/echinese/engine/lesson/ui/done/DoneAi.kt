package com.echinese.engine.lesson.ui.done

import com.echinese.core.model.ai.AiSlots
import com.echinese.engine.lesson.LessonState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * session.complete 插槽的 payload（sop/19 第 08 节）：本次作答摘要。
 * 页面只把数字和课名交给宿主，AI 怎么小结、开不开由宿主的配置决定。
 */
internal fun doneAiPayload(
    state: LessonState,
    minutes: Int,
    accuracy: Int?,
    lessonOrder: Int,
    lessonTitle: String,
): JsonObject = buildJsonObject {
    put("slot", AiSlots.SESSION_COMPLETE)
    put("lessonId", state.lessonId)
    put("answered", state.answered)
    put("correct", state.correct)
    put("minutes", minutes)
    put("accuracy", accuracy ?: 0)
    put("lessonOrder", lessonOrder)
    put("lessonTitle", lessonTitle)
}
