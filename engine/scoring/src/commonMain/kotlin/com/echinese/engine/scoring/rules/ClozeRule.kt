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
 * cloze：后端 cloze（共享词库 bank、mode=bank、示例空 example）的逐空判分。
 *
 * 规则参数：
 * - answers：对象，空 id → 可接受答案（字符串或字符串数组，至少一个），只列非示例空。
 *   例如 {"bl_1":["是"],"bl_2":["opt_a"]}。示例空不进来，也就不产生计分点。
 * - normalization：可选。对象，空 id → 文本归一化策略（只有 input 空需要；select / bank 精确比较候选 id）。
 * - candidates：可选。对象，空 id → 该空可选的候选 id 数组（select / bank 空）。
 *   作答里出现不在其中的候选算非法作答（与后端 candidateIdsOf 一致）。
 * - points：可选。计分点 id 列表（与 answers 同键、每空一个；后端 CT-9 的 pointId = 空 id）。
 *
 * 作答结果：{"blanks": {"bl_1": "是", "bl_2": "opt_a"}}，与后端 clozeResponseSchema 同构。
 * 非法作答（多余字段 / 未知空 / 示例空作答 / select、bank 填不存在的候选）整题 0 分、逐点全部 incorrect，
 * 与后端 clozeEvaluate 的 invalid-response 一致；缺失的空按答错处理。
 *
 * detail：
 * - expected：{"blanks": {空 id → 第一个可接受答案}}，与作答同构，插件据此标出标准答案；
 * - results：{"blanks": {空 id → 是否答对}}，插件据此逐空标对错；
 * - points：逐空 {pointId, outcome, score, maxScore}（只有 spec 带 points 时输出）。
 *
 * 参数缺失 / answers 为空 / 某个空没有可接受答案时返回 Ungraded；没有任何非示例空（answers 为空）也不判分。
 */
object ClozeRule : ScoringRule {
    override val type = "cloze"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val answers = readAnswers(spec) ?: return ScoreResult.Ungraded
        if (answers.isEmpty()) return ScoreResult.Ungraded
        val candidates = readCandidates(spec)
        val normalizations = readNormalizations(spec)
        val actual = readResponse(response)
        // 与后端 clozeEvaluate 一致：未知空、示例空作答、候选空填了不存在的候选、多余字段都算非法作答。
        val valid = actual != null &&
            actual.keys.all { it in answers } &&
            actual.all { (blankId, value) ->
                val allowed = candidates?.get(blankId)
                allowed == null || value in allowed
            }
        val results = LinkedHashMap<String, Boolean>()
        for ((blankId, accepted) in answers) {
            val value = actual?.get(blankId)
            results[blankId] = valid && value != null && matches(value, accepted, normalizations[blankId])
        }
        val graded = answers.size.toDouble()
        val correct = results.values.count { it }.toDouble()
        val detail = buildJsonObject {
            put(
                "expected",
                buildJsonObject {
                    put(
                        "blanks",
                        buildJsonObject {
                            answers.forEach { (blankId, accepted) ->
                                put(blankId, JsonPrimitive(accepted.first()))
                            }
                        },
                    )
                },
            )
            put(
                "results",
                buildJsonObject {
                    put(
                        "blanks",
                        buildJsonObject {
                            results.forEach { (blankId, ok) -> put(blankId, JsonPrimitive(ok)) }
                        },
                    )
                },
            )
        }
        val pointIds = spec.pointIds()?.takeIf { ids -> ids.size == answers.size && ids.toSet() == answers.keys }
        val points = pointIds?.map { id -> booleanPoint(id, results[id] == true) }
        return ScoreResult.Graded(correct, max = graded, detail = detail.withPoints(points))
    }

    /** 规则参数 answers：空 id → 可接受答案（字符串或字符串数组，至少一个）；格式不对返回 null。 */
    private fun readAnswers(spec: JsonObject): Map<String, List<String>>? {
        val objectValue = spec["answers"] as? JsonObject ?: return null
        val result = LinkedHashMap<String, List<String>>()
        for ((blankId, value) in objectValue) {
            if (blankId.isBlank()) return null
            val accepted = acceptedOf(value) ?: return null
            if (accepted.isEmpty()) return null
            result[blankId] = accepted
        }
        return result
    }

    private fun acceptedOf(element: JsonElement): List<String>? = when (element) {
        is JsonArray -> element.map { item ->
            (item as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
        }
        is JsonPrimitive -> if (element.isString) listOf(element.content) else null
        else -> null
    }

    /** 可选参数 candidates：空 id → 该空可选的候选 id；作答里出现别的候选算非法作答。 */
    private fun readCandidates(spec: JsonObject): Map<String, Set<String>>? {
        val objectValue = spec["candidates"] as? JsonObject ?: return null
        val result = LinkedHashMap<String, Set<String>>()
        for ((blankId, value) in objectValue) {
            val array = value as? JsonArray ?: continue
            result[blankId] = array.mapNotNull { item ->
                (item as? JsonPrimitive)?.takeIf { it.isString }?.content
            }.toSet()
        }
        return result
    }

    /** 可选参数 normalization：空 id → 文本归一化策略；不认识的值按精确比较。 */
    private fun readNormalizations(spec: JsonObject): Map<String, TextNormalization> {
        val objectValue = spec["normalization"] as? JsonObject ?: return emptyMap()
        val result = LinkedHashMap<String, TextNormalization>()
        for ((blankId, value) in objectValue) {
            val name = (value as? JsonPrimitive)?.takeIf { it.isString }?.content
            TextNormalization.of(name)?.let { result[blankId] = it }
        }
        return result
    }

    /** 作答必须是 {"blanks": {空 id: 字符串}}；多余字段 / 非字符串值都算非法作答（null）。 */
    private fun readResponse(response: JsonObject): Map<String, String>? {
        if (response.keys.any { it != "blanks" }) return null
        val blanks = response["blanks"] as? JsonObject ?: return null
        val result = LinkedHashMap<String, String>()
        for ((blankId, value) in blanks) {
            if (blankId.isBlank()) return null
            val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            result[blankId] = text
        }
        return result
    }

    private fun matches(value: String, accepted: List<String>, normalization: TextNormalization?): Boolean {
        if (normalization == null) return value in accepted
        val normalized = normalizeText(value, normalization)
        return accepted.any { normalizeText(it, normalization) == normalized }
    }
}
