package com.echinese.interactions.cards.dialogue

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 情景对话插件的界面文案。
 *
 * 课文内容（说话人、汉字、拼音、译文、释义）都来自 Material 数据，跟随讲解语言；
 * 这里只放顶部开关、播放按钮和无障碍说明。三种语言的键必须一致，单测用 problems() 校验。
 */
object DialogueStrings : StringTable {
    override val prefix = "cards.dialogue."
    override val id = mapOf(
        "cards.dialogue.pinyin_on" to "Pinyin ON",
        "cards.dialogue.pinyin_off" to "Pinyin OFF",
        "cards.dialogue.translation_on" to "Terjemahan ON",
        "cards.dialogue.translation_off" to "Terjemahan OFF",
        "cards.dialogue.play_all" to "▶ Semua",
        "cards.dialogue.slow" to "🐢 0.6×",
        "cards.dialogue.play_sentence" to "Putar kalimat",
        "cards.dialogue.audio_missing" to "Audio tidak tersedia",
        "cards.dialogue.more" to "Selengkapnya ›",
        "cards.dialogue.explain" to "Jelaskan kalimat ini",
    )
    override val en = mapOf(
        "cards.dialogue.pinyin_on" to "Pinyin ON",
        "cards.dialogue.pinyin_off" to "Pinyin OFF",
        "cards.dialogue.translation_on" to "Translation ON",
        "cards.dialogue.translation_off" to "Translation OFF",
        "cards.dialogue.play_all" to "▶ Play all",
        "cards.dialogue.slow" to "🐢 0.6×",
        "cards.dialogue.play_sentence" to "Play sentence",
        "cards.dialogue.audio_missing" to "Audio unavailable",
        "cards.dialogue.more" to "More ›",
        "cards.dialogue.explain" to "Explain this sentence",
    )
    override val zh = mapOf(
        "cards.dialogue.pinyin_on" to "拼音 开",
        "cards.dialogue.pinyin_off" to "拼音 关",
        "cards.dialogue.translation_on" to "翻译 开",
        "cards.dialogue.translation_off" to "翻译 关",
        "cards.dialogue.play_all" to "▶ 全文",
        "cards.dialogue.slow" to "🐢 慢速 0.6×",
        "cards.dialogue.play_sentence" to "播放这句",
        "cards.dialogue.audio_missing" to "暂无音频",
        "cards.dialogue.more" to "更多 ›",
        "cards.dialogue.explain" to "解释这句",
    )
}
