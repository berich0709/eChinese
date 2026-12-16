package com.echinese.interactions.objective.multichoice

import com.echinese.engine.step.api.PayloadException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/**
 * 多选 payload：选项是原样的 JSON（由选项渲染器解释），[columns] 决定每行放几个。
 * [selectCount] 是后端 choice 的精确选择数量（CC-6）：选满后其余选项不可再选、检查前要有这么多项；
 * 缺省 / 非法值按不限选处理（保持旧行为）。
 *
 * 只支持 2 列和 3 列（原型 .opts / .opts.three）；缺省或非法值退回 2 列，
 * 让后面新增的列数不会让旧课程包直接降级。
 */
data class MultiChoicePayload(val columns: Int, val options: List<JsonObject>, val selectCount: Int? = null) {
    fun idOf(option: JsonObject): String = option["id"]?.jsonPrimitive?.content.orEmpty()

    companion object {
        const val DEFAULT_COLUMNS = 2

        fun from(payload: JsonObject): MultiChoicePayload {
            val raw = payload["options"] as? JsonArray ?: throw PayloadException("missing options")
            val options = raw.mapIndexed { index, element ->
                element as? JsonObject ?: throw PayloadException("option $index is not an object")
            }
            if (options.size < 2) throw PayloadException("need at least 2 options")
            val ids = options.map { it["id"]?.jsonPrimitive?.content.orEmpty() }
            if (ids.any { it.isBlank() }) throw PayloadException("option missing id")
            if (ids.distinct().size != ids.size) throw PayloadException("duplicate option id")
            return MultiChoicePayload(columnsOf(payload), options, selectCountOf(payload, options.size))
        }

        private fun columnsOf(payload: JsonObject): Int {
            val raw = (payload["columns"] as? JsonPrimitive)?.content?.toIntOrNull()
            return raw?.takeIf { it == 2 || it == 3 } ?: DEFAULT_COLUMNS
        }

        /** 精确选择数量：1..选项数；缺失或非法值返回 null（按不限选处理）。 */
        private fun selectCountOf(payload: JsonObject, optionCount: Int): Int? =
            (payload["selectCount"] as? JsonPrimitive)?.content?.trim()?.toIntOrNull()
                ?.takeIf { it in 1..optionCount }
    }
}
