package com.echinese.interactions.objective.componentpick

import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.api.PayloadException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 字格中的一项：id 参与判分，char 是显示的大字，pinyin 可选。 */
data class ComponentPickOption(val id: String, val char: String, val pinyin: String? = null)

/**
 * 部件课 payload：部件卡（由插件自己画题干）+ 字格选项。
 *
 * 形如 `{"component":"日","componentPinyin":"rì","componentMeaning":{"id":"...","en":"...","zh":"..."},
 * "options":[{"id":"ming","char":"明","pinyin":"míng"}, ...]}`。
 * 演示内容里是 8 个选项（4×2 字格）；这里只要求至少 2 个，布局按每行 4 个自动换行。
 */
data class ComponentPickPayload(
    val component: String,
    val pinyin: String? = null,
    val meaning: LocalizedText? = null,
    val options: List<ComponentPickOption> = emptyList(),
) {
    companion object {
        fun from(payload: JsonObject): ComponentPickPayload {
            val component = payload.string("component") ?: throw PayloadException("missing component")
            val raw = payload["options"] as? JsonArray ?: throw PayloadException("missing options")
            val options = raw.mapIndexed { index, element ->
                val option = element as? JsonObject ?: throw PayloadException("option $index is not an object")
                ComponentPickOption(
                    id = option.string("id") ?: throw PayloadException("option $index missing id"),
                    char = option.string("char") ?: throw PayloadException("option $index missing char"),
                    pinyin = option.string("pinyin"),
                )
            }
            if (options.size < 2) throw PayloadException("need at least 2 options")
            if (options.distinctBy { it.id }.size != options.size) throw PayloadException("duplicate option id")
            return ComponentPickPayload(
                component = component,
                pinyin = payload.string("componentPinyin"),
                meaning = meaningOf(payload),
                options = options,
            )
        }

        /** 释义是内容数据，跟随讲解语言；缺失或坏数据降级为 null，不影响整题。 */
        private fun meaningOf(payload: JsonObject): LocalizedText? {
            val meaning = payload["componentMeaning"] as? JsonObject ?: return null
            return runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), meaning) }
                .getOrNull()
                ?.takeIf { it.values.isNotEmpty() }
        }
    }
}

/** 作答：勾选的字选项 id，按 `{"answer":[...]}` 编码，交给 set 规则判分。 */
data class ComponentPickResponse(val answer: List<String> = emptyList())

private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)
        ?.takeIf { it.isString }
        ?.contentOrNull
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
