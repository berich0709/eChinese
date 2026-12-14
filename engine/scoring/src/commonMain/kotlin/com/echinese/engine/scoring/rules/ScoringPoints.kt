package com.echinese.engine.scoring.rules

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 逐计分点判分（后端作答事件 v2，CT-9 ⑤）：
 *
 * - 规则参数 `points` 是这个步骤的计分点 id 列表，必须与后端组件 spec 的 scoringPoints 一致：
 *   choice / input / order = 作答组件实例 id（ci_…）；cloze = 每个空位（bl_…）；match = 每个左项（ct_…）；
 * - 规则在 Graded.detail.points 里输出 [{pointId, outcome, score, maxScore}]（与后端 PointEvaluationResult 同构），
 *   上报时由 LearnEventReporter 逐点映射成 LearnEvent.points；
 * - 本地演示内容 / 旧内容的 scoring spec 没有 `points`，规则不输出 detail.points，判分行为不变。
 */

/** 规则参数 `points`：非空字符串数组；缺失 / 格式不对时返回 null（不输出逐点结果，判分照旧）。 */
internal fun JsonObject.pointIds(): List<String>? {
    val raw = this["points"] ?: return null
    val array = raw as? JsonArray ?: return null
    if (array.isEmpty()) return null
    val ids = ArrayList<String>(array.size)
    for (element in array) {
        val id = (element as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
            ?: return null
        ids += id
    }
    return ids
}

/** 在规则 detail 上追加逐点结果；没有 points 参数时原样返回。 */
internal fun JsonObject.withPoints(points: List<JsonObject>?): JsonObject =
    if (points == null) this else JsonObject(this + ("points" to JsonArray(points)))

/** 一个计分点的结果（字段名与 core:model 的 LearnScorePoint / 后端 PointEvaluationResult 一致）。 */
internal fun pointResult(pointId: String, outcome: String, score: Double, maxScore: Double): JsonObject =
    buildJsonObject {
        put("pointId", pointId)
        put("outcome", outcome)
        put("score", score)
        put("maxScore", maxScore)
    }

/** 单点 0/1 结果：exact / choose 单点 / cloze 每个空 / match 每个左项。 */
internal fun booleanPoint(pointId: String, correct: Boolean, maxScore: Double = 1.0): JsonObject =
    pointResult(
        pointId = pointId,
        outcome = if (correct) "correct" else "incorrect",
        score = if (correct) maxScore else 0.0,
        maxScore = maxScore,
    )

/** 按得分算 outcome：满分 correct、大于 0 小于满分 partial、0 incorrect。 */
internal fun outcomeOf(score: Double, maxScore: Double): String = when {
    maxScore > 0.0 && score >= maxScore -> "correct"
    score > 0.0 -> "partial"
    else -> "incorrect"
}

/** 单点组件（choice multiple / order / input）的计分点：原始分与满分。 */
internal fun scorePoint(pointId: String, score: Double, maxScore: Double): JsonObject =
    pointResult(
        pointId = pointId,
        outcome = outcomeOf(score, maxScore),
        score = score.coerceIn(0.0, maxScore.coerceAtLeast(0.0)),
        maxScore = maxScore.coerceAtLeast(0.0),
    )
