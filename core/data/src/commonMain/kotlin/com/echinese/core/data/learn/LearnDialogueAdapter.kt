package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.Material
import com.echinese.core.model.course.MaterialLine
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.syllabus.Sentence
import com.echinese.core.model.syllabus.SentenceChar
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/*
 * 后端情景对话组件（type = "dialogue", version = 1）→ 现有 dialogue 插件（DialoguePlugin）。
 *
 * 后端 payload 形状：
 * - title?: LocalizedText
 * - speakers?: [{id, name: LocalizedText, side?: "left" | "right"}]
 * - lines: [{id, speakerId?, text: LocalizedText, audio?: {kind:"media", id:"media_…"}}]
 * 逐字注音来自课程文档顶层 annotations["<line.id>#text"]：
 * - [{kind:"word", glyphs:[{base:"您", annotation:"nín"}, …]}, {kind:"plain", text:"，"}]
 * 缺少 annotations 时自动按中文文本逐字降级，保证所有版本课程包均可播放。
 */
internal object LearnDialogueAdapter : LearnComponentAdapter {
    override val type = "dialogue"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val rawLines = component.payload["lines"] as? JsonArray
            ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        if (rawLines.isEmpty()) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)

        val speakers = parseSpeakers(component.payload["speakers"])
        val lines = rawLines.mapNotNull { element ->
            parseLine(element as? JsonObject ?: return@mapNotNull null, speakers, context)
        }
        if (lines.isEmpty()) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)

        val material = Material(kind = "dialogue", lines = lines)
        val payload = EJson.encodeToJsonElement(Material.serializer(), material).jsonObject
        val title = localized(component.payload["title"])
        return LearnAdaptation.Adapted(
            context.item(
                type = "dialogue",
                payload = payload,
                instruction = title,
            ),
        )
    }

    private fun parseSpeakers(element: JsonElement?): Map<String, LocalizedText> {
        val array = element as? JsonArray ?: return emptyMap()
        val result = LinkedHashMap<String, LocalizedText>()
        for (item in array) {
            val obj = item as? JsonObject ?: continue
            val id = obj.string("id") ?: continue
            val name = localized(obj["name"]) ?: continue
            result[id] = name
        }
        return result
    }

    private fun parseLine(
        obj: JsonObject,
        speakers: Map<String, LocalizedText>,
        context: LearnAdapterContext,
    ): MaterialLine? {
        val text = localized(obj["text"]) ?: return null
        val zhText = text[Langs.ZH].trim()
            .ifEmpty { text.values.values.firstOrNull { it.isNotBlank() }?.trim().orEmpty() }
        if (zhText.isBlank()) return null

        val lineId = obj.string("id")
        val annotatedChars = lineId?.let { parseAnnotatedChars(context.annotations["$it#text"]) }
        val chars = annotatedChars?.takeIf { hasContent(it) }
            ?: zhText.map { ch -> SentenceChar(c = ch.toString(), pinyin = "") }
        if (!hasContent(chars)) return null

        val speaker = obj.string("speakerId")?.let { speakers[it] } ?: LocalizedText.Empty
        val audio = mediaId(obj["audio"])
            ?.let { id -> context.mediaUrl(id).trim().takeIf { it.isNotEmpty() } }
            ?.let(::MediaRef)
        return MaterialLine(
            speaker = speaker,
            sentence = Sentence(
                text = zhText,
                chars = chars,
                translation = text,
                audio = audio,
            ),
        )
    }

    private fun parseAnnotatedChars(element: JsonElement?): List<SentenceChar>? {
        val tokens = element as? JsonArray ?: return null
        if (tokens.isEmpty()) return null
        val chars = mutableListOf<SentenceChar>()
        for (token in tokens) {
            val obj = token as? JsonObject ?: continue
            when (obj.string("kind")) {
                "word" -> {
                    val glyphs = obj["glyphs"] as? JsonArray ?: continue
                    for (glyph in glyphs) {
                        val glyphObj = glyph as? JsonObject ?: continue
                        val base = (glyphObj["base"] as? JsonPrimitive)?.contentOrNull
                            ?.takeIf { it.isNotEmpty() } ?: continue
                        val pinyin = glyphObj.string("annotation").orEmpty()
                        chars += SentenceChar(c = base, pinyin = pinyin)
                    }
                }
                else -> {
                    val plain = (obj["text"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                    plain.forEach { ch -> chars += SentenceChar(c = ch.toString(), pinyin = "") }
                }
            }
        }
        return chars.takeIf { it.isNotEmpty() }
    }

    /** 与 DialoguePlugin 一致：至少含一个字母或数字，防止纯标点行触发插件丢弃。 */
    private fun hasContent(chars: List<SentenceChar>): Boolean =
        chars.any { sc -> sc.c.any { it.isLetterOrDigit() } }
}
