package com.echinese.feature.learn.lesson

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.play.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepResolver
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** 正确答案：优先用判分结果里的 expected；未作答 / 跳过的题从判分规则里取标准答案。 */
internal fun expectedAnswerOf(cell: AnswerSheetCell): JsonElement? {
    val graded = cell.answer?.result as? ScoreResult.Graded
    return graded?.detail?.get("expected") ?: scoringExpected(cell.step)
}

/**
 * 判分规则里的标准答案（与判分结果的 detail.expected 同构）：
 * exact / set / numeric 用 spec.answer；order 取第一组可接受顺序；per_blank 用 spec.answers。
 * 描红、远程评分等没有可展示文字答案的规则返回 null，面板就不显示「正确答案」一行。
 */
private fun scoringExpected(step: Step): JsonElement? {
    val scoring = step.scoring ?: return null
    val spec = scoring.spec
    return when (scoring.rule) {
        "exact", "set", "numeric" -> spec["answer"]
        "order" -> (spec["answers"] as? JsonArray)?.firstOrNull()
        "per_blank" -> spec["answers"]
        "teacher" -> step.payload["referenceAnswer"]
        else -> null
    }
}

/**
 * 把作答 / 标准答案转成人能看懂的文字：先问插件（单选把选项 id 换成选项文字），
 * 插件没有实现或返回空时退回通用的 JSON 显示；布尔值用课时文案表的对 / 错。
 */
internal fun answerTextFor(
    step: Step,
    response: JsonObject?,
    expected: JsonElement?,
    catalog: StepCatalog,
    strings: Strings,
): String? {
    val playable = StepResolver.resolve(step, catalog, StepMode.Learn) as? Resolution.Playable
    val value = if (response != null) responseAnswerElement(response) else expected
    val fromPlugin = if (playable != null && value != null && value !is JsonNull) {
        try {
            playable.plugin.answerTextFor(playable.payload, value)
        } catch (_: Exception) {
            null
        }
    } else {
        null
    }
    return fromPlugin?.takeIf { it.isNotBlank() }
        ?: booleanAnswerText(value, strings)
        ?: genericAnswerText(value)
}

private fun responseAnswerElement(response: JsonObject): JsonElement? =
    response["answer"] ?: response["order"] ?: response["blanks"] ?: response["pairs"] ?: response["text"]

private fun booleanAnswerText(value: JsonElement?, strings: Strings): String? {
    val primitive = value as? JsonPrimitive ?: return null
    if (primitive.isString) return null
    return when (primitive.booleanOrNull) {
        true -> strings["lesson.answer.true"]
        false -> strings["lesson.answer.false"]
        null -> null
    }
}

private fun genericAnswerText(value: JsonElement?): String? = when (value) {
    null, JsonNull -> null
    is JsonPrimitive -> value.content.takeIf { it.isNotBlank() }
    is JsonArray -> value.mapNotNull(::genericAnswerText)
        .takeIf { it.isNotEmpty() }
        ?.joinToString(", ")
    is JsonObject -> genericAnswerText(value["text"] ?: value["answer"] ?: value["value"])
}

@Suppress("UNCHECKED_CAST")
private fun StepPlugin<*, *>.answerTextFor(payload: Any, expected: JsonElement): String? =
    (this as StepPlugin<Any, Any>).answerText(payload, expected)
