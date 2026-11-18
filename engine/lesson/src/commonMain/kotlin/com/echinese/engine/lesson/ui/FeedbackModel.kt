package com.echinese.engine.lesson.ui

import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 反馈浮层的三种语义：答对、答错、待出分。展示类和不认识的判分结果返回 null（不弹浮层）。 */
internal enum class FeedbackTone { Ok, Bad, Pending }

internal fun feedbackTone(result: ScoreResult?): FeedbackTone? = when (result) {
    is ScoreResult.Graded -> if (result.correct) FeedbackTone.Ok else FeedbackTone.Bad
    is ScoreResult.Pending -> FeedbackTone.Pending
    else -> null
}

/**
 * 把判分结果 detail.expected 转成可展示的正确答案。
 * expected 与作答同构：字符串直接显示；数组（多选 / 排序 / 每空答案）用逗号连接；
 * 对象只在带 text / answer / value 时显示（描红那种纯坐标数据不显示，避免把 JSON 画到屏幕上）。
 */
internal fun expectedAnswerText(element: JsonElement?): String? = when (element) {
    null, JsonNull -> null
    is JsonPrimitive -> element.content.takeIf { it.isNotBlank() }
    is JsonArray -> element.mapNotNull(::expectedAnswerText)
        .takeIf { it.isNotEmpty() }
        ?.joinToString(", ")
    is JsonObject -> expectedAnswerText(element["text"] ?: element["answer"] ?: element["value"])
}
