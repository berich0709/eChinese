package com.echinese.engine.scoring.rules

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonObject

/**
 * exact：作答的 "answer" 与规则参数的 "answer" 完全相等（字符串、布尔、数字都可以）。
 * 单选、判断、看图、声调、短文阅读使用。
 * 约定：所有规则在 detail.expected 里放标准答案，插件据此在检查后标出正确项。其余规则照这个写法：一个 object、一个 type、纯函数。
 */
object ExactRule : ScoringRule {
    override val type = "exact"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val expected = spec["answer"] ?: return ScoreResult.Ungraded
        val detail = JsonObject(mapOf("expected" to expected))
        val actual = response["answer"] ?: return ScoreResult.Graded(0.0, detail = detail)
        return ScoreResult.Graded(if (actual == expected) 1.0 else 0.0, detail = detail)
    }
}

/** 内置规则清单。新增规则：新建一个 object，再在这里加一项。 */
fun builtInRules(): List<com.echinese.engine.scoring.api.ScoringRule> =
    listOf(ExactRule, OrderRule, SetRule, PerBlankRule, NumericRule)
