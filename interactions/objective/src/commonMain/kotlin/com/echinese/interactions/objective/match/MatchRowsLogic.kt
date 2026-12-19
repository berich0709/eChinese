package com.echinese.interactions.objective.match

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.PayloadException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** 一行检查后的标记；示例行不标记，始终是 [None]。 */
internal enum class RowMark { None, Right, Wrong }

/**
 * 新版配对（layout = rows）的纯逻辑：解码 candidates + rows、作答 {rows:{rowId:candidateId}} 往返、
 * 点行再点候选填入（候选可复用，同一候选可以填给多行）、点已填槽位清空、已用次数、
 * 完成判定，以及从 per_row 结果的 detail.expected 读标准答案。
 *
 * 示例行显示预填答案、不计分、不参与作答和完成判定；未被引用的候选是干扰项。
 */
internal object MatchRowsLogic {
    /** 解析 rows 布局 payload：候选与行各自 id 唯一（两个列表之间可以同名）；至少要有一个计分行。 */
    fun decodePayload(payload: JsonObject): MatchPayload {
        val candidates = decodeItems(payload["candidates"], "candidates")
        val rows = decodeRows(payload["rows"], candidates)
        if (rows.none { !it.example }) throw PayloadException("no graded rows")
        return MatchPayload(layout = MatchLayout.Rows, candidates = candidates, rows = rows)
    }

    /** 作答编码：{"rows":{"ct_r1":"ct_c1",…}}（与后端 matchResponseSchema 同构）。 */
    fun encodeResponse(response: MatchResponse): JsonObject =
        JsonObject(
            mapOf(
                "rows" to JsonObject(response.rows.mapValues { (_, candidateId) -> JsonPrimitive(candidateId) }),
            ),
        )

    /** 解码作答的 rows 对象；空 / 非字符串的项忽略，绝不崩溃。 */
    fun decodeResponse(rows: JsonObject): MatchResponse {
        val result = LinkedHashMap<String, String>()
        for ((rowId, value) in rows) {
            val candidateId = (value as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
            if (rowId.isNotBlank() && candidateId != null) result[rowId] = candidateId
        }
        return MatchResponse(rows = result)
    }

    /** 行当前显示的答案（示例行用预填答案）：rowId → candidateId，只含认识的行与候选。 */
    fun answers(payload: MatchPayload, response: MatchResponse): Map<String, String> {
        val candidateIds = payload.candidates.mapTo(mutableSetOf()) { it.id }
        val result = LinkedHashMap<String, String>()
        payload.rows.forEach { row ->
            val candidateId = if (row.example) row.correctCandidateId else response.rows[row.id]
            if (candidateId != null && candidateId in candidateIds) result[row.id] = candidateId
        }
        return result
    }

    /**
     * 每个候选的已用次数：只统计用户作答（非示例行），示例行预填不计（CC-1 评审）。
     * candidateId → 次数；没用过的不在结果里。
     */
    fun usedCounts(payload: MatchPayload, response: MatchResponse): Map<String, Int> {
        val counts = LinkedHashMap<String, Int>()
        val candidateIds = payload.candidates.mapTo(mutableSetOf()) { it.id }
        payload.rows.forEach { row ->
            if (row.example) return@forEach
            val candidateId = response.rows[row.id]?.takeIf { it in candidateIds } ?: return@forEach
            counts[candidateId] = (counts[candidateId] ?: 0) + 1
        }
        return counts
    }

    /** 把 [candidateId] 填给 [rowId]；示例行 / 不存在的行或候选原样返回，候选可复用、不影响其它行。 */
    fun assign(payload: MatchPayload, response: MatchResponse, rowId: String, candidateId: String): MatchResponse {
        val row = payload.rows.firstOrNull { it.id == rowId } ?: return response
        if (row.example) return response
        if (payload.candidates.none { it.id == candidateId }) return response
        return response.copy(rows = response.rows + (rowId to candidateId))
    }

    /** 清空一行；示例行不能被清空。 */
    fun clear(payload: MatchPayload, response: MatchResponse, rowId: String): MatchResponse {
        val row = payload.rows.firstOrNull { it.id == rowId } ?: return response
        if (row.example) return response
        return response.copy(rows = response.rows - rowId)
    }

    /** 清空所有用 [candidateId] 的计分行（网页 match.tsx：没有待配对行时点已用候选解除所有用它配的行）。 */
    fun clearByCandidate(payload: MatchPayload, response: MatchResponse, candidateId: String): MatchResponse {
        val gradedRowIds = payload.rows.filterNot { it.example }.mapTo(mutableSetOf()) { it.id }
        val rows = response.rows.filterNot { (rowId, value) -> rowId in gradedRowIds && value == candidateId }
        return response.copy(rows = rows)
    }

    /** 非示例行的配对编号（1 起，按 payload 行顺序）：rowId → 编号；示例行不编号。 */
    fun rowOrdinals(payload: MatchPayload): Map<String, Int> {
        var ordinal = 0
        val result = LinkedHashMap<String, Int>()
        payload.rows.forEach { row ->
            if (!row.example) {
                ordinal += 1
                result[row.id] = ordinal
            }
        }
        return result
    }

    /**
     * 每个候选上要显示的配对编号（candidateId → 升序编号列表）：同一候选可被多行复用，
     * 所以候选上可能并排显示多个编号徽章。示例行预填不计入（与 usedCounts 口径一致）。
     */
    fun candidateBadges(
        payload: MatchPayload,
        response: MatchResponse,
        ordinals: Map<String, Int>,
    ): Map<String, List<Int>> {
        val candidateIds = payload.candidates.mapTo(mutableSetOf()) { it.id }
        val collected = LinkedHashMap<String, MutableList<Int>>()
        payload.rows.forEach { row ->
            if (row.example) return@forEach
            val candidateId = response.rows[row.id]?.takeIf { it in candidateIds } ?: return@forEach
            val ordinal = ordinals[row.id] ?: return@forEach
            collected.getOrPut(candidateId) { mutableListOf() }.add(ordinal)
        }
        return collected.mapValues { (_, values) -> values.sorted() }
    }

    /** 只保留计分行的合法作答；作答为空时返回 null，让引擎禁用「检查」。 */
    fun reported(payload: MatchPayload, response: MatchResponse): MatchResponse? {
        val candidateIds = payload.candidates.mapTo(mutableSetOf()) { it.id }
        val rows = LinkedHashMap<String, String>()
        payload.rows.forEach { row ->
            if (row.example) return@forEach
            val candidateId = response.rows[row.id]
            if (candidateId != null && candidateId in candidateIds) rows[row.id] = candidateId
        }
        return if (rows.isEmpty()) null else MatchResponse(rows = rows)
    }

    /** 所有非示例行都填了才算完成（示例行不要求作答）。 */
    fun isComplete(payload: MatchPayload, response: MatchResponse): Boolean {
        val graded = payload.rows.filter { !it.example }
        return graded.isNotEmpty() && graded.all { response.rows[it.id] != null }
    }

    /** 从 per_row 结果读标准答案：detail.expected = {"rows": {rowId: candidateId}}（与作答同构）。 */
    fun expectedRows(result: ScoreResult?): Map<String, String> {
        val expected = (result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonObject ?: return emptyMap()
        val rows = expected["rows"] as? JsonObject ?: return emptyMap()
        val resultMap = LinkedHashMap<String, String>()
        for ((rowId, value) in rows) {
            val candidateId = (value as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
            if (rowId.isNotBlank() && candidateId != null) resultMap[rowId] = candidateId
        }
        return resultMap
    }

    /** 检查后一行的标记：没有标准答案（未判分）时保持 [RowMark.None]；没填的行按答错标。 */
    fun mark(rowId: String, answer: String?, expected: Map<String, String>): RowMark = when {
        !expected.containsKey(rowId) -> RowMark.None
        answer != null && answer == expected[rowId] -> RowMark.Right
        else -> RowMark.Wrong
    }

    /**
     * 标准答案转文字：每个计分行一行「行 — 候选」（按 payload 行顺序，示例行不列）。
     * expected 形状是 {"rows": {rowId: candidateId}}；数据不完整时返回 null。
     */
    fun answerText(payload: MatchPayload, expected: JsonElement): String? {
        val rows = (expected as? JsonObject)?.get("rows") as? JsonObject ?: return null
        val candidates = payload.candidates.associateBy { it.id }
        val lines = payload.rows.filter { !it.example }.map { row ->
            val candidateId = (rows[row.id] as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: return null
            val rowText = row.item.answerLabel() ?: return null
            val candidateText = candidates[candidateId]?.answerLabel() ?: return null
            "$rowText — $candidateText"
        }
        return lines.joinToString("\n").takeIf { it.isNotEmpty() }
    }

    private fun decodeItems(element: JsonElement?, side: String): List<MatchItem> {
        val array = element as? JsonArray ?: throw PayloadException("missing $side")
        if (array.isEmpty()) throw PayloadException("empty $side")
        val items = array.mapIndexed { index, entry ->
            val json = entry as? JsonObject ?: throw PayloadException("$side[$index] is not an object")
            val id = json.string("id") ?: throw PayloadException("$side[$index] missing id")
            MatchItem(id, json)
        }
        if (items.map { it.id }.distinct().size != items.size) throw PayloadException("duplicate $side id")
        return items
    }

    private fun decodeRows(element: JsonElement?, candidates: List<MatchItem>): List<MatchRow> {
        val array = element as? JsonArray ?: throw PayloadException("missing rows")
        if (array.isEmpty()) throw PayloadException("empty rows")
        val candidateIds = candidates.mapTo(mutableSetOf()) { it.id }
        val rows = array.mapIndexed { index, entry ->
            val json = entry as? JsonObject ?: throw PayloadException("rows[$index] is not an object")
            val id = json.string("id") ?: throw PayloadException("rows[$index] missing id")
            val example = (json["example"] as? JsonPrimitive)?.booleanOrNull == true
            // 只有示例行的答案对考生可见（预填）；非示例行的正确答案在判分 spec 里，不读。
            val answer = if (example) json.string("correctCandidateId") else null
            if (answer != null && answer !in candidateIds) {
                throw PayloadException("rows[$index] unknown candidate")
            }
            MatchRow(MatchItem(id, json), example = example, correctCandidateId = answer)
        }
        if (rows.map { it.id }.distinct().size != rows.size) throw PayloadException("duplicate row id")
        return rows
    }
}
