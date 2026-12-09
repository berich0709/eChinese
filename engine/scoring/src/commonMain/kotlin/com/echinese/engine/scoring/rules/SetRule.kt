package com.echinese.engine.scoring.rules

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * set：集合相等判分，多选与配对共用。
 *
 * 规则参数：
 * - answer：期望集合。多选是 ["a","b"]，配对是 [["l1","r1"],["l2","r2"]]；
 * - mode：all_or_nothing（默认）/ proportional / partial（按比例给分，误选倒扣）/ matched（配对数计分，
 *   错配不额外扣分）。matched 用于后端 match 组件的 proportional 规则（docs/sop/24 第 3.3 节）：
 *   得分 = 命中项 / 期望项数。
 *
 * 作答结果：{"answer": [...]}，与 answer 同构。集合语义：顺序无关、重复项忽略。
 * proportional 的分数 =（命中项 - 误选/错配项）/ 期望项数，并截断到 0..1；
 * matched 的分数 = 命中项 / 期望项数。
 * 参数缺失或 answer 不是数组时返回 Ungraded；作答缺失按空集处理，得 0 分。
 */
object SetRule : ScoringRule {
    override val type = "set"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val expected = expectedSet(spec) ?: return ScoreResult.Ungraded
        val actual = (response["answer"] as? JsonArray)?.mapTo(mutableSetOf()) { it.setKey() }.orEmpty()
        val matched = actual.count { it in expected }
        val wrong = actual.size - matched
        val score = when (modeOf(spec)) {
            Mode.AllOrNothing -> if (actual == expected) 1.0 else 0.0
            Mode.Proportional -> ((matched - wrong).toDouble() / expected.size).coerceIn(0.0, 1.0)
            Mode.Matched -> (matched.toDouble() / expected.size).coerceIn(0.0, 1.0)
        }
        // 约定：detail.expected 放标准答案集合，插件据此标出正确项
        return ScoreResult.Graded(score, detail = spec["answer"]?.let { JsonObject(mapOf("expected" to it)) })
    }

    private fun expectedSet(spec: JsonObject): Set<String>? {
        val answer = spec["answer"] as? JsonArray ?: return null
        return answer.mapTo(mutableSetOf()) { it.setKey() }.takeIf { it.isNotEmpty() }
    }

    private fun modeOf(spec: JsonObject): Mode {
        val raw = (spec["mode"] as? JsonPrimitive)?.content?.lowercase() ?: return Mode.AllOrNothing
        return when (raw) {
            "proportional", "proportion", "partial", "partial_credit", "ratio" -> Mode.Proportional
            "matched", "per_pair", "pair" -> Mode.Matched
            else -> Mode.AllOrNothing
        }
    }

    private enum class Mode { AllOrNothing, Proportional, Matched }
}
