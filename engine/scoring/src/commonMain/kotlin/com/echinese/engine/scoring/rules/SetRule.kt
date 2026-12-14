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
        val expectedAnswer = spec["answer"] as? JsonArray ?: return ScoreResult.Ungraded
        if (expectedAnswer.isEmpty()) return ScoreResult.Ungraded
        val expected = expectedAnswer.mapTo(mutableSetOf()) { it.setKey() }
        val actualAnswer = response["answer"] as? JsonArray
        val actual = actualAnswer?.mapTo(mutableSetOf()) { it.setKey() }.orEmpty()
        val matched = actual.count { it in expected }
        val wrong = actual.size - matched
        val mode = modeOf(spec)
        val ids = spec.pointIds()
        // 约定：detail.expected 放标准答案集合，插件据此标出正确项
        val detail = JsonObject(mapOf("expected" to expectedAnswer))

        // 配对（后端 match）：每个左项一个点，按行判对错；非法作答（未知项 / 一对多 / 重复右项）整题 0 分。
        val pairShape = expectedAnswer.all { it is JsonArray }
        if (pairShape && ids != null) {
            val pointCount = ids.size.toDouble()
            val expectedPairs = readPairs(expectedAnswer)
            val actualPairs = actualAnswer?.let(::readPairs)
            val valid = expectedPairs != null && expectedPairs.isNotEmpty() && actualPairs != null &&
                actualPairs.keys.all { it in expectedPairs } &&
                actualPairs.values.all { it in expectedPairs.values.toSet() } &&
                ids.all { it in expectedPairs }
            if (!valid) {
                val zero = ids.map { booleanPoint(it, false) }
                return ScoreResult.Graded(0.0, max = pointCount, detail = detail.withPoints(zero))
            }
            val rightByLeft = expectedPairs ?: return ScoreResult.Ungraded
            val responsePairs = actualPairs ?: return ScoreResult.Ungraded
            val correctRows = rightByLeft.count { (left, right) -> responsePairs[left] == right }
            val score = when (mode) {
                Mode.AllOrNothing -> if (correctRows == rightByLeft.size) pointCount else 0.0
                Mode.Proportional -> {
                    val wrongRows = responsePairs.size - correctRows
                    (correctRows - wrongRows).toDouble().coerceIn(0.0, pointCount)
                }
                Mode.Matched -> correctRows.toDouble().coerceIn(0.0, pointCount)
            }
            val points = ids.map { id -> booleanPoint(id, responsePairs[id] == rightByLeft[id]) }
            return ScoreResult.Graded(score, max = pointCount, detail = detail.withPoints(points))
        }

        // 其他集合（多选）：整题按集合比例；计分点是作答组件实例 id，满分 = 正确项数，得分 = 整题原始分。
        val score = when (mode) {
            Mode.AllOrNothing -> if (actual == expected) 1.0 else 0.0
            Mode.Proportional -> ((matched - wrong).toDouble() / expected.size).coerceIn(0.0, 1.0)
            Mode.Matched -> (matched.toDouble() / expected.size).coerceIn(0.0, 1.0)
        }
        val maxScore = expected.size.toDouble()
        val rawScore = when (mode) {
            Mode.AllOrNothing -> if (actual == expected) maxScore else 0.0
            Mode.Proportional -> (matched - wrong).toDouble().coerceIn(0.0, maxScore)
            Mode.Matched -> matched.toDouble().coerceIn(0.0, maxScore)
        }
        val points = ids?.let { listOf(scorePoint(it.first(), rawScore, maxScore)) }
        return ScoreResult.Graded(score, detail = detail.withPoints(points))
    }

    /** 作答配对数组 → 左项 → 右项；一对多 / 重复左项 / 非字符串 / 不是二元数组时返回 null（整题非法）。 */
    private fun readPairs(answer: JsonArray): Map<String, String>? {
        val result = LinkedHashMap<String, String>()
        val usedRight = mutableSetOf<String>()
        for (element in answer) {
            val pair = element as? JsonArray ?: return null
            if (pair.size != 2) return null
            val left = (pair[0] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            val right = (pair[1] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            if (result.containsKey(left)) return null
            if (!usedRight.add(right)) return null
            result[left] = right
        }
        return result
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
