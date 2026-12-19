package com.echinese.interactions.cards.common

/**
 * 词性全称映射（XLG-CS-5）：Word.partOfSpeech 是已知英文代码（noun、verb、pronoun…）时
 * 按 [com.echinese.interactions.cards.wordcard.WordCardStrings] 的 `wordcard.pos.<code>` 映射成三语全称；
 * 其他值（旧数据已是本地化文本，如「名词」「kata benda」）原样显示。
 */
internal object PartOfSpeechLabels {
    /** 与网页真源 posFull.* 的代码一致。 */
    private val knownCodes = setOf(
        "noun", "verb", "adjective", "adverb", "pronoun", "numeral", "measure",
        "preposition", "conjunction", "particle", "interjection", "onomatopoeia", "phrase", "idiom",
    )

    /** 已知代码对应的文案键；不是已知代码（或为空）时返回 null。 */
    fun key(raw: String?): String? {
        val code = raw?.trim()?.lowercase().orEmpty()
        return if (code in knownCodes) "wordcard.pos.$code" else null
    }

    /** 展示用词性：已知代码走 [lookup] 取本地化全称，其他值原样返回（去首尾空白）。 */
    fun label(raw: String?, lookup: (String) -> String): String {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return ""
        val key = key(value) ?: return value
        return lookup(key)
    }
}
