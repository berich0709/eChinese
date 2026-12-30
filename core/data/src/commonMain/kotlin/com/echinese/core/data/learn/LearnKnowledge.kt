package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.Example
import com.echinese.core.model.play.HanziChar
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Word
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.PosLevel
import com.echinese.core.model.syllabus.Sentence
import com.echinese.core.model.syllabus.SentenceChar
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
    val meaningMap = LinkedHashMap<LangCode, String>()
    meaningMap[Langs.ZH] = gloss
    entry.translations.forEach { (loc, tr) ->
        val trGloss = sense?.id?.let { id -> tr.texts["$id.gloss"]?.trim()?.takeIf { it.isNotBlank() } }
        if (trGloss != null) {
            meaningMap[loc] = trGloss
            if (loc.lowercase().startsWith("zh")) meaningMap[Langs.ZH] = trGloss
        }
    }
    val meaning = LocalizedText(meaningMap)
    return Word(
        id = entryId,
        hanzi = text,
        pinyin = pinyin,
        meaning = meaning,
        partOfSpeech = sense?.pos?.trim()?.takeIf { it.isNotEmpty() }?.let { LocalizedText.of("zh" to it) },
        hskLevel = null,
        audio = reading.audio?.toMediaRef(mediaUrl),
        examples = sense?.examples.orEmpty().mapNotNull { it.toPlayExample(mediaUrl, entry.translations) },
        knowledge = listOfNotNull(partId?.takeIf { it.isNotBlank() } ?: entryId),
    )
}

/** 字词快照里一个考点 id 指向的条目 / 义项；partId 为空表示直接用条目（entryId）。 */
internal data class KnowledgePointRef(val entryId: String, val partId: String?)

/**
 * 字词快照里可以作为课时 newPointIds 的 id → 条目 / 义项：义项 id（partId）与条目 id（entryId）
 * 都能查到，同一个 id 两边都命中时义项优先（大纲的 newPointIds 优先用 partId）。
 */
internal fun KnowledgeSnapshot.pointRefs(): Map<String, KnowledgePointRef> {
    val refs = LinkedHashMap<String, KnowledgePointRef>()
    for ((entryId, entry) in entries) {
        refs[entryId] = KnowledgePointRef(entryId, null)
        val payload = decodePayload(entry.payload) ?: continue
        for (reading in payload.readings) {
            for (sense in reading.senses) {
                val id = sense.id?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                refs[id] = KnowledgePointRef(entryId, id)
            }
        }
    }
    return refs
}

/**
 * 按大纲 newPointIds 的 id 从字词快照组成本课考点（词）：[ref] 是 [pointRefs] 查到的条目 / 义项，
 * 返回的 id 用大纲传入的 [id]（entryId 或 partId），掌握状态才能对得上。
 */
internal fun KnowledgeSnapshot.knowledgePoint(
    id: String,
    ref: KnowledgePointRef,
    mediaUrl: (String) -> String,
    lang: LangCode = Langs.ZH,
    level: Int = 0,
): KnowledgePoint.Word? {
    val word = word(ref.entryId, ref.partId, mediaUrl, lang) ?: return null
    return KnowledgePoint.Word(
        id = id,
        level = level,
        hanzi = word.hanzi,
        pinyin = word.pinyin,
        meaning = word.meaning,
        pos = word.partOfSpeech
            ?.get(Langs.ZH)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { listOf(PosLevel(pos = it, level = level)) }
            .orEmpty(),
        audio = word.audio,
        examples = word.examples.map { example ->
            Sentence(
                text = example.chars.joinToString("") { it.c },
                chars = example.chars.map { SentenceChar(c = it.c, pinyin = it.pinyin.orEmpty()) },
                translation = example.translation ?: LocalizedText.Empty,
                audio = example.audio,
            )
        },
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
    allTranslations: Map<String, KnowledgeTranslation>,
): Example? {
    val text = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val chars = text.map { HanziChar(c = it.toString()) }
    val trMap = LinkedHashMap<LangCode, String>()
    id?.let { key ->
        allTranslations.forEach { (loc, tr) ->
            tr.texts["$key.text"]?.trim()?.takeIf { it.isNotEmpty() }?.let { trMap[loc] = it }
        }
    }
    return Example(
        chars = chars,
        translation = trMap.takeIf { it.isNotEmpty() }?.let(::LocalizedText),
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
