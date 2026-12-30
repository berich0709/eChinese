package com.echinese.feature.learn.lesson

import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Step
import com.echinese.engine.lesson.ui.done.LearnedWord
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 展示类步骤：词卡。完成页从这里取「本课学到的词」。 */
internal const val WORD_CARD_STEP = "word_card"

/** 组合讲解卡：卡里的 entry 块与词卡的 payload.word 同构。 */
internal const val COMPOSITE_CARD_STEP = "composite_card"

/** 组合讲解卡里字词块的 kind。 */
private const val ENTRY_BLOCK_KIND = "entry"

/**
 * 本课学到的词：按课时顺序取 word_card 的 payload.word 与 composite_card 里 entry 块的字词，
 * 同一个词（汉字 + 拼音）只保留第一次出现，最多 [MAX_WORDS] 个。
 * 缺 hanzi / pinyin / meaning 的词跳过（坏数据不应该让完成页崩溃）；audio 缺失时仍展示，
 * 只是没有发音可点。
 */
internal fun learnedWords(lesson: Lesson): List<LearnedWord> =
    lesson.steps.asSequence()
        .flatMap(::stepWords)
        .distinctBy { word -> word.hanzi to word.pinyin }
        .take(MAX_WORDS)
        .toList()

/** 一步里的词：词卡一个、组合讲解卡按块顺序若干个；其它步骤没有。 */
private fun stepWords(step: Step): Sequence<LearnedWord> {
    val kpId = step.knowledge.firstOrNull()
    return when (step.type) {
        WORD_CARD_STEP -> listOfNotNull(learnedWord(step.payload, kpId)).asSequence()
        COMPOSITE_CARD_STEP -> entryWords(step.payload, kpId)
        else -> emptySequence()
    }
}

/** 组合讲解卡的 entry 块：`{kind:"entry", data:{word:{…}}}`，data 与 word_card 的 payload 同构。 */
private fun entryWords(payload: JsonObject, fallbackId: String? = null): Sequence<LearnedWord> {
    val blocks = payload["blocks"] as? JsonArray ?: return emptySequence()
    return blocks.asSequence()
        .mapNotNull { element -> element as? JsonObject }
        .filter { block -> block.string("kind") == ENTRY_BLOCK_KIND }
        .mapNotNull { block -> (block["data"] as? JsonObject)?.let { learnedWord(it, fallbackId) } }
}

internal fun learnedWord(payload: JsonObject, fallbackId: String? = null): LearnedWord? {
    val word = payload["word"] as? JsonObject ?: return null
    val hanzi = word.string("hanzi") ?: return null
    val pinyin = word.string("pinyin") ?: return null
    val meaning = (word["meaning"] as? JsonObject)?.let(::decodeMeaning) ?: return null
    val audio = (word["audio"] as? JsonObject)
        ?.let { raw -> runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), raw) }.getOrNull() }
        ?.takeIf { it.url.isNotBlank() }
    val id = word.string("entryId") ?: word.string("id") ?: payload.string("entryId") ?: fallbackId ?: hanzi
    return LearnedWord(hanzi = hanzi, pinyin = pinyin, meaning = meaning, audio = audio, id = id)
}

private fun decodeMeaning(raw: JsonObject): LocalizedText? {
    val meaning = runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), raw) }.getOrNull()
        ?: return null
    return meaning.takeIf { text -> text.values.values.any { it.isNotBlank() } }
}

private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

/** 与完成页一致的上限，避免宿主解析出超过页面上限的词。 */
private const val MAX_WORDS = 8
