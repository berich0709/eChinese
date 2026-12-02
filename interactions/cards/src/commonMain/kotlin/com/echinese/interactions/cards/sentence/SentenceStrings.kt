package com.echinese.interactions.cards.sentence

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 句子插件的界面文案。汉字、拼音、译文、发音都是内容数据，跟随讲解语言；
 * 这里只放按钮说明和点字提示。三种语言的键必须一致，单测用 problems() 校验。
 */
object SentenceStrings : StringTable {
    override val prefix = "sentence."
    override val id = mapOf(
        "sentence.play_audio" to "Putar kalimat",
        "sentence.lookup" to "Lihat arti karakter",
        "sentence.tap_hint" to "Coba ketuk {0}",
        "sentence.explain" to "Jelaskan kalimat ini",
    )
    override val en = mapOf(
        "sentence.play_audio" to "Play sentence",
        "sentence.lookup" to "Look up character",
        "sentence.tap_hint" to "Try tapping {0}",
        "sentence.explain" to "Explain this sentence",
    )
    override val zh = mapOf(
        "sentence.play_audio" to "播放句子",
        "sentence.lookup" to "查这个字",
        "sentence.tap_hint" to "试试点一下 {0}",
        "sentence.explain" to "解释这句",
    )
}
