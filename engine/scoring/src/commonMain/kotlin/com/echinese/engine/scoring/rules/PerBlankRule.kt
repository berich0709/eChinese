package com.echinese.engine.scoring.rules

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * per_blank：逐空判分，填空和句库匹配共用。
 *
 * 规则参数：
 * - answers：每个空的可接受答案数组，例如 [["bei"], ["C", "D"]]。
 *   外层每个元素对应一个空；内层列出这个空所有可接受的答案（至少一个）。
 *
 * 作答结果：{"blanks": [...]}，每个元素对应一个空填的内容。
 * 分数 = 答对的空数 / 空总数。参数缺失、answers 为空或某个空没有可接受答案时返回 Ungraded；
 * 作答缺失的空按答错处理。
 */
object PerBlankRule : ScoringRule {
    override val type = "per_blank"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val accepted = acceptedAnswers(spec) ?: return ScoreResult.Ungraded
        val actual = response["blanks"] as? JsonArray
        val correct = accepted.indices.count { index ->
            val value = actual?.getOrNull(index) ?: return@count false
            value.setKey() in accepted[index]
        }
        // 约定：detail.expected 放标准答案（每个空的第一个可接受答案），插件据此标出正确项
        val expected = spec["answers"]?.let { JsonObject(mapOf("expected" to it)) }
        return ScoreResult.Graded(correct.toDouble() / accepted.size, detail = expected)
    }

    private fun acceptedAnswers(spec: JsonObject): List<Set<String>>? {
        val answers = spec["answers"] as? JsonArray ?: return null
        val accepted = answers.map { blank ->
            when (blank) {
                is JsonArray -> blank.mapTo(mutableSetOf()) { it.setKey() }
                else -> setOf(blank.setKey())
            }
        }
        return accepted.takeIf { blanks -> blanks.isNotEmpty() && blanks.all { it.isNotEmpty() } }
    }
}
