package com.echinese.core.data.exam

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/*
 * 正式考试答卷编解码（REQ-006）：
 * 客户端 StepPlugin.encodeResponse / decodeResponse 的 JSON 形状与后端
 * PUT /v1/exam/attempts/{id}/answers 所需的 responseSchema（choice / match / order / cloze / input）双向互转。
 */

object ExamResponseCodec {

    /**
     * 客户端插件编码后的 JSON → 后端 response JSON；空作答 / 无法识别时返回 null（对应清空该题答案）。
     */
    fun toServerResponse(pluginJson: JsonObject?, meta: ExamQuestionMeta): JsonObject? {
        if (pluginJson == null) return null
        return when (meta.componentType) {
            "choice" -> choiceToServer(pluginJson, meta)
            "match" -> matchToServer(pluginJson)
            "order" -> orderToServer(pluginJson)
            "cloze" -> clozeToServer(pluginJson, meta)
            "input" -> inputToServer(pluginJson)
            else -> pluginJson
        }
    }

    /**
     * 后端已保存答案（GET /v1/exam/attempts/{id} 的 response）→ 客户端插件 decodeResponse 所需 JSON。
     */
    fun fromServerResponse(serverJson: JsonElement?, meta: ExamQuestionMeta): JsonObject? {
        val obj = serverJson as? JsonObject ?: return null
        return when (meta.componentType) {
            "choice" -> choiceFromServer(obj, meta)
            "match" -> matchFromServer(obj)
            "order" -> orderFromServer(obj)
            "cloze" -> clozeFromServer(obj, meta)
            "input" -> inputFromServer(obj)
            else -> obj
        }
    }

    private fun choiceToServer(json: JsonObject, meta: ExamQuestionMeta): JsonObject? {
        val answer = json["answer"] ?: return null
        val selected: List<String> = when (meta.choiceMode) {
            "binary" -> {
                val bool = (answer as? JsonPrimitive)?.booleanOrNull ?: return null
                val pair = meta.binaryOptionIds ?: return null
                listOf(binaryAnswerId(pair, bool))
            }
            "multiple" -> (answer as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
                .distinct()
            else -> listOfNotNull((answer as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() })
        }
        if (selected.isEmpty()) return null
        return buildJsonObject {
            put("selectedOptionIds", buildJsonArray { selected.forEach { add(JsonPrimitive(it)) } })
        }
    }

    private fun choiceFromServer(obj: JsonObject, meta: ExamQuestionMeta): JsonObject? {
        val ids = (obj["selectedOptionIds"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
        if (ids.isEmpty()) return null
        return when (meta.choiceMode) {
            "binary" -> {
                val pair = meta.binaryOptionIds ?: return null
                val bool = binaryValueOf(pair, ids.first()) ?: return null
                JsonObject(mapOf("answer" to JsonPrimitive(bool)))
            }
            "multiple" -> JsonObject(mapOf("answer" to JsonArray(ids.map(::JsonPrimitive))))
            else -> JsonObject(mapOf("answer" to JsonPrimitive(ids.first())))
        }
    }

    private fun matchToServer(json: JsonObject): JsonObject? {
        val rowsObj = json["rows"] as? JsonObject
        if (rowsObj != null) {
            val cleaned = rowsObj.entries.mapNotNull { (k, v) ->
                val cid = (v as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                if (k.isNotBlank() && cid != null) k to JsonPrimitive(cid) else null
            }.toMap()
            return if (cleaned.isEmpty()) null else JsonObject(mapOf("rows" to JsonObject(cleaned)))
        }
        val pairs = json["answer"] as? JsonArray ?: return null
        val mapped = LinkedHashMap<String, JsonPrimitive>()
        for (el in pairs) {
            val arr = el as? JsonArray ?: continue
            val left = (arr.getOrNull(0) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
            val right = (arr.getOrNull(1) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
            mapped[left] = JsonPrimitive(right)
        }
        return if (mapped.isEmpty()) null else JsonObject(mapOf("rows" to JsonObject(mapped)))
    }

    private fun matchFromServer(obj: JsonObject): JsonObject? {
        val rows = obj["rows"] as? JsonObject ?: return null
        return if (rows.isEmpty()) null else JsonObject(mapOf("rows" to rows))
    }

    private fun orderToServer(json: JsonObject): JsonObject? {
        val order = (json["order"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
        return if (order.isEmpty()) null else JsonObject(mapOf("order" to JsonArray(order.map(::JsonPrimitive))))
    }

    private fun orderFromServer(obj: JsonObject): JsonObject? {
        val order = obj["order"] as? JsonArray ?: return null
        return if (order.isEmpty()) null else JsonObject(mapOf("order" to order))
    }

    private fun clozeToServer(json: JsonObject, meta: ExamQuestionMeta): JsonObject? {
        return when (val raw = json["blanks"]) {
            is JsonObject -> {
                val cleaned = raw.entries.mapNotNull { (k, v) ->
                    val s = (v as? JsonPrimitive)?.contentOrNull
                    if (k.isNotBlank() && s != null) k to JsonPrimitive(s) else null
                }.toMap()
                if (cleaned.isEmpty()) null else JsonObject(mapOf("blanks" to JsonObject(cleaned)))
            }
            is JsonArray -> {
                val mapped = LinkedHashMap<String, JsonPrimitive>()
                raw.forEachIndexed { idx, el ->
                    val id = meta.pooledBlankIds.getOrNull(idx) ?: return@forEachIndexed
                    val value = (el as? JsonPrimitive)?.contentOrNull ?: return@forEachIndexed
                    mapped[id] = JsonPrimitive(value)
                }
                if (mapped.isEmpty()) null else JsonObject(mapOf("blanks" to JsonObject(mapped)))
            }
            else -> null
        }
    }

    private fun clozeFromServer(obj: JsonObject, meta: ExamQuestionMeta): JsonObject? {
        val blanks = obj["blanks"] as? JsonObject ?: return null
        if (blanks.isEmpty()) return null
        if (meta.pooledBlankIds.isNotEmpty()) {
            val arr = meta.pooledBlankIds.map { id ->
                val value = (blanks[id] as? JsonPrimitive)?.contentOrNull
                value?.let(::JsonPrimitive) ?: JsonNull
            }
            return JsonObject(mapOf("blanks" to JsonArray(arr)))
        }
        return JsonObject(mapOf("blanks" to blanks))
    }

    private fun inputToServer(json: JsonObject): JsonObject? {
        val arr = json["blanks"] as? JsonArray ?: return null
        val text = (arr.firstOrNull() as? JsonPrimitive)?.contentOrNull ?: return null
        return if (text.isEmpty()) null else JsonObject(mapOf("text" to JsonPrimitive(text)))
    }

    private fun inputFromServer(obj: JsonObject): JsonObject? {
        val text = (obj["text"] as? JsonPrimitive)?.contentOrNull ?: return null
        return if (text.isEmpty()) null else JsonObject(mapOf("blanks" to JsonArray(listOf(JsonPrimitive(text)))))
    }
}
