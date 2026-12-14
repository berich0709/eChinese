package com.echinese.engine.scoring.rules

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * per_blank：逐空判分，填空和句库匹配共用。
 *
 * 规则参数：
 * - answers（别名 acceptedAnswers）：每个空的可接受答案数组，例如 [["bei"], ["C", "D"]]。
 *   外层每个元素对应一个空；内层列出这个空所有可接受的答案（至少一个）。
 * - normalization：可选。字符串（所有空同一策略）或数组（每个空一个），见 [TextNormalization]。
 *   没写时按原样比较，保持既有判分不变。
 * - numeric：可选。布尔或数组；为 true 的空先按数字比较（"01" == "1"，与后端 input 的 number 模式一致），
 *   比不出数字时再按 normalization 比较字符串。
 *
 * 作答结果：{"blanks": [...]}，每个元素对应一个空填的内容。
 * 分数 = 答对的空数，满分 = 空总数（[ScoreResult.Graded.max] = 空数，部分得分按此）；
 * 与考试引擎未作答时按空数计满分保持一致（P1-9）。
 * 参数缺失、answers 为空或某个空没有可接受答案时返回 Ungraded；
 * 作答缺失的空按答错处理。
 *
 * detail：
 * - expected：标准答案（每个空的可接受答案数组），插件据此展示正确答案；
 * - results：每个空是否答对（布尔数组），插件据此逐空标对错（normalization / numeric 的判定以规则为准）。
 */
object PerBlankRule : ScoringRule {
    override val type = "per_blank"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val answers = (spec["answers"] ?: spec["acceptedAnswers"]) as? JsonArray ?: return ScoreResult.Ungraded
        val accepted = answers.map { blank ->
            when (blank) {
                is JsonArray -> blank.toList()
                else -> listOf(blank)
            }
        }
        if (accepted.isEmpty() || accepted.any { it.isEmpty() }) return ScoreResult.Ungraded
        val acceptedKeys = accepted.map { blank -> blank.mapTo(mutableSetOf()) { it.setKey() } }
        val actual = response["blanks"] as? JsonArray
        val results = accepted.indices.map { index ->
            val value = actual?.getOrNull(index) ?: return@map false
            isCorrect(
                value = value,
                accepted = accepted[index],
                acceptedKeys = acceptedKeys[index],
                normalization = normalizationAt(spec, index),
                numeric = numericAt(spec, index),
            )
        }
        // 约定：detail.expected 放标准答案（每个空的可接受答案），插件据此标出正确项
        val detail = buildJsonObject {
            put("expected", answers)
            put("results", JsonArray(results.map(::JsonPrimitive)))
        }
        // 逐计分点（后端 cloze 每个空位一个 bl_ / input 一个 ci_）：每个空 1 分，对错如实记录。
        val pointIds = spec.pointIds()?.takeIf { it.size == accepted.size }
        val points = pointIds?.mapIndexed { index, id -> booleanPoint(id, results[index]) }
        return ScoreResult.Graded(
            score = results.count { it }.toDouble(),
            max = accepted.size.toDouble(),
            detail = detail.withPoints(points),
        )
    }

    private fun isCorrect(
        value: JsonElement,
        accepted: List<JsonElement>,
        acceptedKeys: Set<String>,
        normalization: TextNormalization?,
        numeric: Boolean,
    ): Boolean {
        if (numeric) {
            val actualText = value.textOrNull() ?: return false
            return accepted.any { candidate ->
                val expectedText = candidate.textOrNull() ?: return@any false
                numberEquals(actualText, expectedText) ||
                    (normalization != null && normalizeText(actualText, normalization) == normalizeText(expectedText, normalization))
            }
        }
        if (normalization == null) return value.setKey() in acceptedKeys
        val actualText = value.textOrNull() ?: return false
        return accepted.any { candidate ->
            val expectedText = candidate.textOrNull() ?: return@any false
            normalizeText(actualText, normalization) == normalizeText(expectedText, normalization)
        }
    }

    /** 与后端 input number 模式一致：两边都能转成有限数字时按数值比较。 */
    private fun numberEquals(actual: String, expected: String): Boolean {
        val left = actual.trim().toDoubleOrNull() ?: return false
        val right = expected.trim().toDoubleOrNull() ?: return false
        return left.isFinite() && right.isFinite() && left == right
    }

    private fun normalizationAt(spec: JsonObject, index: Int): TextNormalization? {
        val raw = spec["normalization"] ?: return null
        val name = when (raw) {
            is JsonArray -> (raw.getOrNull(index) as? JsonPrimitive)?.contentOrNull
            is JsonPrimitive -> raw.contentOrNull
            else -> null
        }
        return TextNormalization.of(name)
    }

    private fun numericAt(spec: JsonObject, index: Int): Boolean {
        val raw = spec["numeric"] ?: return false
        val element = when (raw) {
            is JsonArray -> raw.getOrNull(index)
            else -> raw
        }
        val value = (element as? JsonPrimitive)?.contentOrNull?.lowercase() ?: return false
        return value == "true" || value == "1"
    }
}
