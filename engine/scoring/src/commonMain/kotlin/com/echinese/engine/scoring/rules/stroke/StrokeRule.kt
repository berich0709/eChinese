package com.echinese.engine.scoring.rules.stroke

import com.echinese.core.model.algo.StrokeMatch
import com.echinese.core.model.algo.StrokeMatch.Point
import com.echinese.core.model.algo.StrokeMatch.Tolerance
import com.echinese.core.model.algo.StrokeMatch.Verdict
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * stroke：描红判分，用 core:model 的 [StrokeMatch] 复核每一笔轨迹（与描红插件共用同一套几何）。
 *
 * 规则参数：
 * - strokes：标准笔画，元素与课时 payload 的笔画同构：`{"median":[[x,y], ...]}`；
 *   也接受直接把带 strokes 的 payload 放在 `spec.payload` 下。
 * - tolerance：可选，`{"start":16,"end":18,"mean":9,"min_points":3}`（`minPoints` 也接受），缺省用 [Tolerance]。
 *
 * 作答结果：`{"strokes":[{"points":[[x,y], ...]}, ...]}`。
 * 笔画数不一致直接 0 分；笔数一致时每一笔都 [Verdict.Ok] 才得 1 分。
 * detail 里 `strokes` 逐笔给 `{index, verdict}`（[Verdict] 的枚举名），
 * 另带 `verdicts`（只剩判定名的数组）、`countMismatch`、`expectedCount`、`actualCount`
 * 和 `expected`（标准笔画，与作答同构，供解析页叠加展示）。
 * 参数缺失、标准笔画为空或格式非法时返回 Ungraded；作答缺失或格式非法按 0 分处理。
 */
object StrokeRule : ScoringRule {
    override val type = "stroke"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val expected = expectedStrokes(spec) ?: return ScoreResult.Ungraded
        val tolerance = toleranceOf(spec) ?: return ScoreResult.Ungraded
        val actual = responseStrokes(response)
        val verdicts = expected.indices.map { index ->
            StrokeMatch.judge(actual.getOrNull(index).orEmpty(), expected[index], tolerance)
        }
        val countMatch = actual.size == expected.size
        val score = if (countMatch && verdicts.all { it == Verdict.Ok }) 1.0 else 0.0
        return ScoreResult.Graded(score, detail = detailOf(expected, verdicts, countMatch, actual.size))
    }

    /** 标准笔画：优先规则参数，其次 payload；每一笔都必须有至少两个中线点。 */
    private fun expectedStrokes(spec: JsonObject): List<List<Point>>? {
        val raw = if (spec.containsKey("strokes")) {
            spec["strokes"] as? JsonArray ?: return null
        } else {
            (spec["payload"] as? JsonObject)?.get("strokes") as? JsonArray ?: return null
        }
        if (raw.isEmpty()) return null
        return raw.map { element ->
            val median = if (element is JsonObject) element["median"] else element
            points(median) ?: return null
        }.takeIf { strokes -> strokes.all { it.size >= 2 } }
    }

    /** 作答笔画；单笔格式不合法时按空轨迹处理，由 StrokeMatch 给出 TooShort。 */
    private fun responseStrokes(response: JsonObject): List<List<Point>> {
        val raw = response["strokes"] as? JsonArray ?: return emptyList()
        return raw.map { element -> points((element as? JsonObject)?.get("points")).orEmpty() }
    }

    private fun points(raw: JsonElement?): List<Point>? {
        val array = raw as? JsonArray ?: return null
        return array.map { element ->
            val pair = element as? JsonArray ?: return null
            if (pair.size != 2) return null
            val x = pair[0].floatOrNull() ?: return null
            val y = pair[1].floatOrNull() ?: return null
            Point(x, y)
        }
    }

    private fun toleranceOf(spec: JsonObject): Tolerance? {
        val raw = spec["tolerance"] ?: return Tolerance()
        val json = raw as? JsonObject ?: return null
        val defaults = Tolerance()
        val start = json.floatField("start", defaults.start) ?: return null
        val end = json.floatField("end", defaults.end) ?: return null
        val mean = json.floatField("mean", defaults.mean) ?: return null
        val minPoints = json.minPointsField(defaults.minPoints) ?: return null
        val tolerance = Tolerance(start = start, end = end, mean = mean, minPoints = minPoints)
        return tolerance.takeIf { it.start >= 0f && it.end >= 0f && it.mean >= 0f && it.minPoints > 0 }
    }

    /** 字段缺省用默认值；字段存在但不是非负有限数字时返回 null（参数非法）。 */
    private fun JsonObject.floatField(key: String, default: Float): Float? {
        if (!containsKey(key)) return default
        val value = this[key].floatOrNull() ?: return null
        return value.takeIf { it >= 0f }
    }

    private fun JsonObject.minPointsField(default: Int): Int? {
        val present = if (containsKey("min_points")) "min_points" else "minPoints"
        if (!containsKey(present)) return default
        val value = this[present].floatOrNull() ?: return null
        if (!value.isFinite() || value < 1f || value % 1f != 0f) return null
        return value.toInt()
    }

    private fun detailOf(
        expected: List<List<Point>>,
        verdicts: List<Verdict>,
        countMatch: Boolean,
        actualCount: Int,
    ): JsonObject {
        val expectedJson = JsonObject(
            mapOf("strokes" to JsonArray(expected.map { stroke -> JsonObject(mapOf("points" to stroke.json())) })),
        )
        val perStroke = verdicts.mapIndexed { index, verdict ->
            JsonObject(
                mapOf(
                    "index" to JsonPrimitive(index),
                    "verdict" to JsonPrimitive(verdict.name),
                ),
            )
        }
        return JsonObject(
            mapOf(
                "expected" to expectedJson,
                "strokes" to JsonArray(perStroke),
                "verdicts" to JsonArray(verdicts.map { JsonPrimitive(it.name) }),
                "countMismatch" to JsonPrimitive(!countMatch),
                "expectedCount" to JsonPrimitive(expected.size),
                "actualCount" to JsonPrimitive(actualCount),
            ),
        )
    }

    private fun List<Point>.json(): JsonArray = JsonArray(map { JsonArray(listOf(JsonPrimitive(it.x), JsonPrimitive(it.y))) })

    private fun JsonElement?.floatOrNull(): Float? =
        (this as? JsonPrimitive)?.content?.toFloatOrNull()?.takeIf { it.isFinite() }
}
