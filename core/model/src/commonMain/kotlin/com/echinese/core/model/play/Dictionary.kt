package com.echinese.core.model.play

import com.echinese.core.model.LocalizedText
import kotlinx.serialization.Serializable

/** 词条（词卡、生词本使用）。 */
@Serializable
data class Word(
    val id: String,
    val hanzi: String,
    val pinyin: String,
    val meaning: LocalizedText,
    /** 词性（多语言）。 */
    val partOfSpeech: LocalizedText? = null,
    val hskLevel: String? = null,
    val audio: MediaRef? = null,
    val examples: List<Example> = emptyList(),
    val knowledge: List<String> = emptyList(),
)

/** 例句：每个字带拼音，便于逐字排版和点字查词。 */
@Serializable
data class Example(
    val chars: List<HanziChar>,
    val translation: LocalizedText? = null,
    val audio: MediaRef? = null,
)

/** 一个字（或标点）及其拼音。[pinyin] 为空表示标点或不需要注音。[isNew] 表示生字（拼音显示设置为「仅生字」时用）。 */
@Serializable
data class HanziChar(
    val c: String,
    val pinyin: String? = null,
    val isNew: Boolean = false,
)

/** 点字查词的结果：一个字的读音、释义、组词。 */
@Serializable
data class DictEntry(
    val char: String,
    val pinyin: String,
    val meaning: LocalizedText,
    val audio: MediaRef? = null,
    val words: List<DictWord> = emptyList(),
    /** 对应的考纲考点 id（查词面板「加入生词本」写 setFavorite 用）；考纲外的字为 null。 */
    val pointId: String? = null,
)

@Serializable
data class DictWord(
    val hanzi: String,
    val pinyin: String,
    val meaning: LocalizedText,
)
