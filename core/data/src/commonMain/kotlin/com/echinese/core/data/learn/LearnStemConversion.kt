package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import com.echinese.core.model.play.StemBlock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 题干的材料组件（text / image / audio）→ 现有题干块。
 *
 * 共享材料（内容组的 shared）与每道题自己的 materials / stem.content 都走这里：
 * 题组展开时把共享材料复制进每道题的题干（与后端网页端一致）。
 * 不认识的组件（match / order …）不是题干材料，直接跳过（它们只可能出现在 answer）。
 */
internal fun materialStemBlocks(component: ComponentInstance, context: LearnAdapterContext): List<StemBlock> =
    when (component.type) {
        "text" -> textStem(component.payload)
        "image" -> imageStem(component, context)
        "audio" -> audioStem(component, context)
        else -> emptyList()
    }

private fun textStem(payload: JsonObject): List<StemBlock> {
    val body = localized(payload["body"]) ?: return emptyList()
    val text = body[Langs.ZH].trim().ifEmpty { body.values.values.firstOrNull().orEmpty() }
    if (text.isBlank()) return emptyList()
    val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.size <= 1) {
        return listOf(StemBlock(type = "hanzi_text", data = hanziStemData(listOf(lines.firstOrNull().orEmpty()))))
    }
    // 多行课文 / 对话：用 passage 的逐句排版，保留每一行（每句可点读）。
    return listOf(
        StemBlock(
            type = "passage",
            data = buildJsonObject {
                put(
                    "sentences",
                    buildJsonArray {
                        lines.forEach { line ->
                            add(
                                buildJsonObject {
                                    put("chars", charsJson(line))
                                },
                            )
                        }
                    },
                )
            },
        ),
    )
}

private fun hanziStemData(lines: List<String>): JsonObject = buildJsonObject {
    put("chars", charsJson(lines.joinToString(" ")))
}

private fun charsJson(text: String): JsonArray = buildJsonArray {
    text.forEach { char ->
        // 换行在逐字排版里没有意义，用空格保留停顿；其它字符（含标点）原样交给渲染器。
        val value = if (char == '\n' || char == '\r') ' ' else char
        add(buildJsonObject { put("c", value.toString()) })
    }
}

private fun imageStem(component: ComponentInstance, context: LearnAdapterContext): List<StemBlock> {
    val id = component.mediaId() ?: return emptyList()
    val alt = localized(component.payload["alt"])
    val caption = localized(component.payload["caption"])
    return listOf(StemBlock(type = "image", data = imageStemData(context.mediaUrl(id), alt, caption)))
}

private fun audioStem(component: ComponentInstance, context: LearnAdapterContext): List<StemBlock> {
    val id = component.mediaId() ?: return emptyList()
    return listOf(StemBlock(type = "audio", data = audioStemData(context.mediaUrl(id))))
}
