package com.echinese.engine.lesson.ui

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPlugin
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** 反馈浮层的三种语义：答对、答错、待出分。展示类和不认识的判分结果返回 null（不弹浮层）。 */
internal enum class FeedbackTone { Ok, Bad, Pending }

internal fun feedbackTone(result: ScoreResult?): FeedbackTone? = when (result) {
    is ScoreResult.Graded -> if (result.correct) FeedbackTone.Ok else FeedbackTone.Bad
    is ScoreResult.Pending -> FeedbackTone.Pending
    else -> null
}

/** 答对标题的条数（lesson.feedback.ok.1…3）。 */
private const val OkTitleCount = 3

/** 答错标题的条数（lesson.feedback.bad.1…2）。 */
private const val BadTitleCount = 2

/**
 * 反馈标题的文案 key：答对三条、答错两条，按步骤序号轮换；待出分固定一条。
 * 用步骤序号而不是随机数：同一道题每次进入都是同一条文案，顺序稳定、可测试。
 */
internal fun feedbackTitleKey(tone: FeedbackTone, stepIndex: Int): String = when (tone) {
    FeedbackTone.Ok -> "lesson.feedback.ok.${rotation(stepIndex, OkTitleCount) + 1}"
    FeedbackTone.Bad -> "lesson.feedback.bad.${rotation(stepIndex, BadTitleCount) + 1}"
    FeedbackTone.Pending -> "lesson.pending"
}

/**
 * 取反馈标题文案。新 key 还没登记进文案表时（例如文案还没合入）退回原来的单条标题，
 * 界面上不会出现 "lesson.feedback.ok.1" 这样的 key。
 */
internal fun feedbackTitle(strings: Strings, tone: FeedbackTone, stepIndex: Int): String {
    val key = feedbackTitleKey(tone, stepIndex)
    val text = strings[key]
    if (text != key) return text
    return strings[legacyTitleKey(tone)]
}

private fun legacyTitleKey(tone: FeedbackTone): String = when (tone) {
    FeedbackTone.Ok -> "lesson.ok"
    FeedbackTone.Bad -> "lesson.bad"
    FeedbackTone.Pending -> "lesson.pending"
}

private fun rotation(index: Int, count: Int): Int = ((index % count) + count) % count

/**
 * 标准答案文字：先问插件把 expected 转成人能看懂的文字（单选把选项 id 转成「菜单 càidān」），
 * 插件返回 null 或转换失败时退回通用规则 [expectedAnswerText]。
 * 判断题这类布尔答案插件不实现 answerText：引擎按期望值的 JSON 类型兜底成「对 / 错」，
 * 不把 JSON 的 true / false 画到屏幕上。插件可能对坏数据抛异常（契约要求返回 null），
 * 引擎仍然兜底，不能因为展示答案而崩溃。
 */
internal fun answerTextFor(
    playable: Resolution.Playable?,
    expected: JsonElement?,
    strings: Strings,
): String? {
    val fromPlugin = if (playable != null && expected != null && expected !is JsonNull) {
        try {
            playable.plugin.convertAnswerText(playable.payload, expected)
        } catch (_: Exception) {
            null
        }
    } else {
        null
    }
    return fromPlugin?.takeIf { it.isNotBlank() }
        ?: booleanAnswerText(expected, strings)
        ?: expectedAnswerText(expected)
}

/**
 * 期望值是 JSON 布尔（不是字符串 "true" / "false"）时用文案 lesson.answer.true / lesson.answer.false。
 * 只处理布尔：其他类型返回 null，交给 [expectedAnswerText] 的通用显示。
 */
private fun booleanAnswerText(expected: JsonElement?, strings: Strings): String? {
    val primitive = expected as? JsonPrimitive ?: return null
    if (primitive.isString) return null
    return when (primitive.booleanOrNull) {
        true -> strings["lesson.answer.true"]
        false -> strings["lesson.answer.false"]
        null -> null
    }
}

/** 引擎持有的是 StepPlugin<*, *>；和 engine:step 的 encodeResponse 一样，只在这里做不安全转换。 */
@Suppress("UNCHECKED_CAST")
private fun StepPlugin<*, *>.convertAnswerText(payload: Any, expected: JsonElement): String? =
    (this as StepPlugin<Any, Any>).answerText(payload, expected)

/**
 * 把判分结果 detail.expected 转成可展示的正确答案。
 * expected 与作答同构：字符串直接显示；数组（多选 / 排序 / 每空答案）用逗号连接；
 * 对象只在带 text / answer / value 时显示（描红那种纯坐标数据不显示，避免把 JSON 画到屏幕上）。
 * 插件自己的 answerText 优先，这里只是所有题型都能用的兜底。
 */
internal fun expectedAnswerText(element: JsonElement?): String? = when (element) {
    null, JsonNull -> null
    is JsonPrimitive -> element.content.takeIf { it.isNotBlank() }
    is JsonArray -> element.mapNotNull(::expectedAnswerText)
        .takeIf { it.isNotEmpty() }
        ?.joinToString(", ")
    is JsonObject -> expectedAnswerText(element["text"] ?: element["answer"] ?: element["value"])
}
