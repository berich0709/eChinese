package com.echinese.engine.step.stem.component

import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * component 题干数据：部件字 + 名称拼音 + 释义。
 * data：`{"component": "氵", "name": "sān diǎn shuǐ", "meaning": {"id": "...", "en": "...", "zh": "..."}}`
 *
 * [meaning] 是内容数据，跟随讲解语言；[name] 是部件名称的拼音，始终显示。
 */
data class ComponentStemData(
    val component: String,
    val name: String? = null,
    val meaning: LocalizedText? = null,
) {
    companion object {
        /** 没有部件字时返回 null，由渲染器跳过这一块（不崩页面）；名称和释义缺失不影响部件显示。 */
        fun from(data: JsonObject): ComponentStemData? {
            val component = (data["component"] as? JsonPrimitive)
                ?.contentOrNull
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return null
            val name = (data["name"] as? JsonPrimitive)
                ?.contentOrNull
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            val meaning = (data["meaning"] as? JsonObject)?.let {
                runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), it) }.getOrNull()
            }
            return ComponentStemData(component = component, name = name, meaning = meaning)
        }
    }
}
