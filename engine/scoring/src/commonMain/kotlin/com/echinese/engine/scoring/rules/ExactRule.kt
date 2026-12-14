package com.echinese.engine.scoring.rules

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * exact：作答的 "answer" 与规则参数的 "answer" 完全相等（字符串、布尔、数字都可以）。
 * 单选、判断、看图、声调、短文阅读使用。
 *
 * 可选 normalization（trim / trim-lower / trim-lower-stripPunct / collapse-space）：只对字符串答案生效，
 * 两边按同一策略归一化后比较；布尔 / 数字 / 对象仍然完全相等。没写时保持既有行为。
 * 约定：所有规则在 detail.expected 里放标准答案，插件据此在检查后标出正确项。其余规则照这个写法：一个 object、一个 type、纯函数。
 */
object ExactRule : ScoringRule {
    override val type = "exact"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val expected = spec["answer"] ?: return ScoreResult.Ungraded
        val actual = response["answer"]
        val correct = actual != null && matches(spec, expected, actual)
        val points = spec.pointIds()?.let { ids -> listOf(booleanPoint(ids.first(), correct)) }
        val detail = JsonObject(mapOf("expected" to expected)).withPoints(points)
        return ScoreResult.Graded(if (correct) 1.0 else 0.0, detail = detail)
    }

    private fun matches(spec: JsonObject, expected: JsonElement, actual: JsonElement): Boolean {
        val normalization = TextNormalization.of((spec["normalization"] as? JsonPrimitive)?.contentOrNull) ?: return actual == expected
        // normalization 是文本比较策略：只对字符串答案生效；布尔 / 数字 / 对象保持完全相等。
        val expectedText = expected.stringValue() ?: return actual == expected
        val actualText = actual.stringValue() ?: return false
        return normalizeText(actualText, normalization) == normalizeText(expectedText, normalization)
    }

    private fun JsonElement.stringValue(): String? =
        (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
}
