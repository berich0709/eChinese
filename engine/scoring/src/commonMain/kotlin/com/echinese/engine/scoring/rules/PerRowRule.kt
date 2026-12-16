package com.echinese.engine.scoring.rules

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * per_row：按行判分，新版配对（后端 match 的 candidates + rows）使用。
 *
 * 规则参数：
 * - answers：对象，行 id → 正确候选 id；只列计分行（示例行不列）。
 *   例如 {"ct_r1":"ct_c1","ct_r2":"ct_c1"}。同一候选可以同时是多行的正确答案（候选可复用）。
 * - candidates：可选。全部候选 id 数组；作答里出现不在其中的候选算非法作答（与后端 candidateIds 一致）。
 * - partialCredit：可选。proportional（默认，得分 = 答对行数，满分 = 行数）或 none（全部行答对才得满分，否则 0）；
 *   与后端 matchEvaluate 的 partialCredit 一致。
 * - points：可选。计分点 id 列表（与 answers 同序、每行一个，后端 CT-9 的 pointId = 行 id）。
 *
 * 作答结果：{"rows": {"rowId": "candidateId"}}，与后端 matchResponseSchema 同构；可以缺行（按答错处理）。
 * 未知行 / 未知候选 / 示例行作答（不在 answers 里）或多余字段属于非法作答：整题 0 分、逐点全部 incorrect，
 * 与后端 matchEvaluate 的 invalid-response 一致。
 *
 * detail：
 * - expected：标准答案（{"rows": answers}，与作答同构），插件据此标出每行对错；
 * - points：逐行 {pointId, outcome, score, maxScore}（只有 spec 带 points 时输出）。
 *
 * 参数缺失 / answers 为空 / 答案不是字符串时返回 Ungraded；作答缺失按非法作答处理（0 分）。
 */
object PerRowRule : ScoringRule {
    override val type = "per_row"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val answerObject = spec["answers"] as? JsonObject ?: return ScoreResult.Ungraded
        if (answerObject.isEmpty()) return ScoreResult.Ungraded
        val expected = LinkedHashMap<String, String>()
        for ((rowId, value) in answerObject) {
            if (rowId.isBlank()) return ScoreResult.Ungraded
            expected[rowId] = value.stringIdOrNull() ?: return ScoreResult.Ungraded
        }
        val candidates = (spec["candidates"] as? JsonArray)?.mapNotNull { it.stringIdOrNull() }?.toSet()
        val actual = readRows(response)
        val valid = actual != null &&
            actual.keys.all { it in expected } &&
            (candidates == null || actual.values.all { it in candidates })
        val correctById = expected.keys.associateWith { rowId ->
            valid && actual?.get(rowId) == expected[rowId]
        }
        val pointCount = expected.size.toDouble()
        val correct = correctById.values.count { it }
        val allCorrect = correct == expected.size
        val score = if (modeOf(spec) == "none") {
            if (allCorrect) pointCount else 0.0
        } else {
            correct.toDouble()
        }
        val detail = buildJsonObject {
            put(
                "expected",
                buildJsonObject {
                    put(
                        "rows",
                        JsonObject(expected.mapValues { (_, candidateId) -> JsonPrimitive(candidateId) }),
                    )
                },
            )
        }
        val pointIds = spec.pointIds()?.takeIf { it.size == expected.size && it.toSet() == expected.keys }
        val points = pointIds?.map { id -> booleanPoint(id, correctById[id] == true) }
        return ScoreResult.Graded(score, max = pointCount, detail = detail.withPoints(points))
    }

    /** 作答的 rows 对象 → 行 id → 候选 id；缺失 / 非对象 / 非字符串 / 多余字段都算非法作答（null）。 */
    private fun readRows(response: JsonObject): Map<String, String>? {
        if (response.keys.any { it != "rows" }) return null
        val rows = response["rows"] as? JsonObject ?: return null
        val result = LinkedHashMap<String, String>()
        for ((rowId, value) in rows) {
            if (rowId.isBlank()) return null
            result[rowId] = value.stringIdOrNull() ?: return null
        }
        return result
    }

    /** 只接受非空字符串（数字 / 布尔 / 对象都不是合法 id）。 */
    private fun JsonElement.stringIdOrNull(): String? =
        (this as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotEmpty() }

    private fun modeOf(spec: JsonObject): String? =
        (spec["partialCredit"] as? JsonPrimitive)?.content?.lowercase()
}
