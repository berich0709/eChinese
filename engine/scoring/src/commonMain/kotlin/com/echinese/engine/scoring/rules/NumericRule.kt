package com.echinese.engine.scoring.rules

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonObject
import kotlin.math.abs

/**
 * numeric：数值判分，允许误差（CSCA 数学题预留）。
 *
 * 规则参数：
 * - answer：期望数值，JSON 数字或数字字符串；
 * - tolerance：可选，非负的绝对误差，缺省为 0（精确相等）。
 *
 * 作答结果：{"answer": <数字或数字字符串>}。
 * 参数缺失或 tolerance 非法时返回 Ungraded；作答缺失或不是数字时得 0 分。
 */
object NumericRule : ScoringRule {
    override val type = "numeric"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val expected = spec["answer"]?.numberOrNull() ?: return ScoreResult.Ungraded
        val tolerance = toleranceOf(spec) ?: return ScoreResult.Ungraded
        val actual = response["answer"]?.numberOrNull() ?: return ScoreResult.Graded(0.0)
        return ScoreResult.Graded(if (abs(actual - expected) <= tolerance) 1.0 else 0.0)
    }

    private fun toleranceOf(spec: JsonObject): Double? {
        val raw = spec["tolerance"] ?: return 0.0
        val tolerance = raw.numberOrNull() ?: return null
        return tolerance.takeIf { it >= 0.0 }
    }
}
