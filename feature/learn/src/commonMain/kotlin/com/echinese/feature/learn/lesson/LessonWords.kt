package com.echinese.feature.learn.lesson

import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.MediaRef
import com.echinese.engine.lesson.ui.done.LearnedWord
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 展示类步骤：词卡。完成页从这里取「本课学到的词」。 */
internal const val WORD_CARD_STEP = "word_card"

/**
 * 本课学到的词：按课时顺序取 word_card 的 payload.word，最多 [MAX_WORDS] 个。
 * 缺 hanzi / pinyin / meaning 的词跳过（坏数据不应该让完成页崩溃）；audio 缺失时仍展示，
 * 只是没有发音可点。
 */
internal fun learnedWords(lesson: Lesson): List<LearnedWord> =
    lesson.steps.asSequence()
        .filter { it.type == WORD_CARD_STEP }
        .mapNotNull { step -> learnedWord(step.payload) }
        .take(MAX_WORDS)
        .toList()

internal fun learnedWord(payload: JsonObject): LearnedWord? {
    val word = payload["word"] as? JsonObject ?: return null
    val hanzi = word.string("hanzi") ?: return null
    val pinyin = word.string("pinyin") ?: return null
    val meaning = (word["meaning"] as? JsonObject)?.let(::decodeMeaning) ?: return null
    val audio = (word["audio"] as? JsonObject)
        ?.let { raw -> runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), raw) }.getOrNull() }
        ?.takeIf { it.url.isNotBlank() }
    return LearnedWord(hanzi = hanzi, pinyin = pinyin, meaning = meaning, audio = audio)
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
