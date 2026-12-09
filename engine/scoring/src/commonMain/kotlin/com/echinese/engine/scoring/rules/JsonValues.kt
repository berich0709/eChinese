package com.echinese.engine.scoring.rules

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 集合判分用的规范化键：数组保序，对象按键排序，标量用字面量。
 * 这样 ["a","b"] 与 ["b","a"] 的集合比较、[[l1,r1],[l2,r2]] 的配对比较都不会受字段顺序影响。
 */
internal fun JsonElement.setKey(): String = when (this) {
    is JsonArray -> joinToString(prefix = "[", postfix = "]") { it.setKey() }
    is JsonObject -> entries.sortedBy { it.key }
        .joinToString(prefix = "{", postfix = "}", separator = ",") { "${it.key}:${it.value.setKey()}" }
    else -> toString()
}

/** 数值参数的宽松解析：数字或数字字符串；NaN、Infinity 视为非法。 */
internal fun JsonElement.numberOrNull(): Double? =
    (this as? JsonPrimitive)?.content?.toDoubleOrNull()?.takeIf { it.isFinite() }

/** 标量的文本值（字符串、数字、布尔都取字面量；JsonNull 与对象 / 数组返回 null）。 */
internal fun JsonElement.textOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull
