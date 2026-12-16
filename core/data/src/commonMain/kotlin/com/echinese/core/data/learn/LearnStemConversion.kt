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
 * 题组共享材料（shared）转成 StepGroup.shared，每题自己的 materials / stem.content 转成题目题干；
 * 引擎在 CC-4 完成题组界面前把 group.shared 拼在题干前面显示。
 * FX-5（本卡 ②b）：材料位置里不认识的组件、过高版本、缺必需字段都记进 skipped 汇总并上报，
 * 不再静默丢弃（action 组件如 match / order 放到材料位置也按不认识处理）。
 */

/** 材料位置只认这三种组件；其它类型（含已注册的作答组件）都没有材料转换器。 */
private val MATERIAL_COMPONENT_TYPES = setOf("text", "image", "audio")

internal fun materialStemBlocks(
    component: ComponentInstance,
    context: LearnAdapterContext,
    skipped: MutableList<LearnSkippedComponent>,
): List<StemBlock> {
    if (component.type !in MATERIAL_COMPONENT_TYPES) {
        skipped += LearnSkippedComponent(component.id, component.type, LearnSkipReason.UnknownType)
        return emptyList()
    }
    val lookup = LearnComponentAdapters.resolve(component.type, component.version)
    if (lookup is LearnAdapterLookup.Missing) {
        skipped += LearnSkippedComponent(component.id, component.type, lookup.reason)
        return emptyList()
    }
    val blocks = when (component.type) {
        "text" -> textStem(component.payload)
        "image" -> imageStem(component, context)
        else -> audioStem(component, context)
    }
    if (blocks.isEmpty()) {
        skipped += LearnSkippedComponent(component.id, component.type, LearnSkipReason.MissingField)
    }
    return blocks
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
