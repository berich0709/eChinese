package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.Example
import com.echinese.core.model.play.HanziChar
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Word
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * knowledge.json（GET …/versions/{v}/knowledge）：课程引用字词在发布时固化的快照。
 * entry-card 组件只拿 {entryId, partId}，卡片内容（汉字、拼音、释义、词性、例句、读音）从这里取。
 * 解析宽松：缺字段、坏条目只让那一张卡降级，不让整节课失败。
 */

@Serializable
internal data class KnowledgeSnapshot(
    val entries: Map<String, KnowledgeEntry> = emptyMap(),
) {
    companion object {
        val Empty = KnowledgeSnapshot()
    }
}

/** 字词条目：category = term；payload 的形状见后端 packages/edu/model 的字词库契约。 */
@Serializable
internal data class KnowledgeEntry(
    val category: String = "",
    val payload: JsonObject = JsonObject(emptyMap()),
    val payloadVersion: Int = 1,
    val seq: Int = 0,
    val subject: String = "zh",
    val translations: JsonObject = JsonObject(emptyMap()),
)

/** 把字词快照里的条目转成现有 word_card 插件的 Word。[partId] 缺失时用第一个义项。 */
internal fun KnowledgeSnapshot.word(
    entryId: String,
    partId: String?,
    mediaUrl: (String) -> String,
): Word? {
    val payload = decodePayload(entries[entryId]?.payload ?: return null) ?: return null
    val text = payload.text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val readings = payload.readings.filter { !it.pinyin.isNullOrBlank() }
    if (readings.isEmpty()) return null

    // partId 是义项 id（kp_…），义项挂在读音（kg_…）下：先按 partId 找到义项，再取它所属读音。
    val matchedReading = partId?.let { id -> readings.firstOrNull { reading -> reading.senses.any { it.id == id } } }
    val reading = matchedReading ?: readings.first()
    val sense = partId
        ?.let { id -> reading.senses.firstOrNull { it.id == id } }
        ?: reading.senses.firstOrNull()
    val pinyin = reading.pinyin?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val gloss = sense?.gloss?.trim()?.takeIf { it.isNotEmpty() } ?: text
    return Word(
        id = entryId,
        hanzi = text,
        pinyin = pinyin,
        meaning = LocalizedText.of("zh" to gloss),
        partOfSpeech = sense?.pos?.trim()?.takeIf { it.isNotEmpty() }?.let { LocalizedText.of("zh" to it) },
        hskLevel = null,
        audio = reading.audio?.toMediaRef(mediaUrl),
        examples = sense?.examples.orEmpty().mapNotNull { it.toPlayExample(mediaUrl) },
        knowledge = listOfNotNull(partId?.takeIf { it.isNotBlank() } ?: entryId),
    )
}

private fun decodePayload(payload: JsonObject): EntryPayload? =
    runCatching { EJson.decodeFromJsonElement(EntryPayload.serializer(), payload) }.getOrNull()

private fun EntryExample.toPlayExample(mediaUrl: (String) -> String): Example? {
    val text = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val chars = text.map { HanziChar(c = it.toString()) }
    return Example(chars = chars, translation = null, audio = audio?.toMediaRef(mediaUrl))
}

private fun EntryAudio.toMediaRef(mediaUrl: (String) -> String): MediaRef? {
    val id = id?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return MediaRef(url = mediaUrl(id))
}

/** 字词库条目 payload 的宽松 DTO（未知字段忽略）。 */
@Serializable
private data class EntryPayload(
    val text: String? = null,
    val readings: List<EntryReading> = emptyList(),
)

@Serializable
private data class EntryReading(
    val id: String? = null,
    val pinyin: String? = null,
    val senses: List<EntrySense> = emptyList(),
    val audio: EntryAudio? = null,
)

@Serializable
private data class EntrySense(
    val id: String? = null,
    val gloss: String? = null,
    val pos: String? = null,
    val examples: List<EntryExample> = emptyList(),
)

@Serializable
private data class EntryExample(
    val id: String? = null,
    val text: String? = null,
    val audio: EntryAudio? = null,
)

@Serializable
private data class EntryAudio(val id: String? = null, val kind: String? = null)
