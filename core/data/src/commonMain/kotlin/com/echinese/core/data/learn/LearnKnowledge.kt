package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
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
 *
 * 快照 v2（ADR 0023 / 第三期 §5.8）：schemaVersion = 2；条目带 translations
 * （语言 → {seq, texts: {单元 id → 译文}}），释义单元是 `<义项 id>.gloss`、例句单元是 `<例句 id>.text`。
 * v1 快照（没有 schemaVersion = 2）由 LearnPackStore 当作不支持丢弃后重拉。
 */

internal const val LEARN_KNOWLEDGE_SCHEMA_VERSION = 2

@Serializable
internal data class KnowledgeSnapshot(
    val entries: Map<String, KnowledgeEntry> = emptyMap(),
    val schemaVersion: Int = LEARN_KNOWLEDGE_SCHEMA_VERSION,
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
    val translations: Map<String, KnowledgeTranslation> = emptyMap(),
)

/** 一个语言的已审核译文：发布时的译文 seq 与 单元 id → 译文。 */
@Serializable
internal data class KnowledgeTranslation(
    val seq: Int = 0,
    val texts: Map<String, String> = emptyMap(),
)

/**
 * 把字词快照里的条目转成现有 word_card 插件的 Word。[partId] 缺失时用第一个义项。
 * [lang] 是当前界面语言：id / en 且有译文时释义换成译文；缺失（或 zh，或条目没有译文）回退中文 gloss。
 */
internal fun KnowledgeSnapshot.word(
    entryId: String,
    partId: String?,
    mediaUrl: (String) -> String,
    lang: LangCode = Langs.ZH,
): Word? {
    val entry = entries[entryId] ?: return null
    val payload = decodePayload(entry.payload) ?: return null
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
    val translationTexts = translationTexts(entry, lang)
    val glossTranslation = sense?.id?.let { id -> translationTexts?.get("$id.gloss")?.takeIf { it.isNotBlank() } }
    val meaning = if (glossTranslation != null) {
        LocalizedText.of(Langs.ZH to gloss, lang to glossTranslation)
    } else {
        LocalizedText.of(Langs.ZH to gloss)
    }
    return Word(
        id = entryId,
        hanzi = text,
        pinyin = pinyin,
        meaning = meaning,
        partOfSpeech = sense?.pos?.trim()?.takeIf { it.isNotEmpty() }?.let { LocalizedText.of("zh" to it) },
        hskLevel = null,
        audio = reading.audio?.toMediaRef(mediaUrl),
        examples = sense?.examples.orEmpty().mapNotNull { it.toPlayExample(mediaUrl, translationTexts, lang) },
        knowledge = listOfNotNull(partId?.takeIf { it.isNotBlank() } ?: entryId),
    )
}

/** 指定语言的译文表；zh、未知语言或该语言没有译文时返回 null（回退中文原文）。 */
private fun translationTexts(entry: KnowledgeEntry, lang: LangCode): Map<String, String>? {
    if (lang == Langs.ZH) return null
    return entry.translations[lang]?.texts?.takeIf { it.isNotEmpty() }
}

private fun decodePayload(payload: JsonObject): EntryPayload? =
    runCatching { EJson.decodeFromJsonElement(EntryPayload.serializer(), payload) }.getOrNull()

private fun EntryExample.toPlayExample(
    mediaUrl: (String) -> String,
    translationTexts: Map<String, String>?,
    lang: LangCode,
): Example? {
    val text = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val chars = text.map { HanziChar(c = it.toString()) }
    val translated = id?.let { key -> translationTexts?.get("$key.text")?.trim()?.takeIf { it.isNotEmpty() } }
    return Example(
        chars = chars,
        translation = translated?.let { LocalizedText.of(lang to it) },
        audio = audio?.toMediaRef(mediaUrl),
    )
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
