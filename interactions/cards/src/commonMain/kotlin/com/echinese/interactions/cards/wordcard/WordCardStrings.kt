package com.echinese.interactions.cards.wordcard

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 词卡插件的界面文案。汉字、拼音、释义、词性、例句都是内容数据，跟随讲解语言；
 * 这里放按钮说明、例句区标题、展开 / 收起、以及已知词性代码的全称。
 * 三种语言的键必须一致，单测用 problems() 校验。
 */
object WordCardStrings : StringTable {
    override val prefix = "wordcard."
    override val id = mapOf(
        "wordcard.play_audio" to "Putar audio",
        "wordcard.play_example" to "Putar contoh kalimat",
        "wordcard.examples" to "Contoh kalimat",
        "wordcard.more" to "Tampilkan lebih banyak",
        "wordcard.less" to "Tampilkan lebih sedikit",
        "wordcard.pos.noun" to "kata benda",
        "wordcard.pos.verb" to "kata kerja",
        "wordcard.pos.adjective" to "kata sifat",
        "wordcard.pos.adverb" to "kata keterangan",
        "wordcard.pos.pronoun" to "kata ganti",
        "wordcard.pos.numeral" to "kata bilangan",
        "wordcard.pos.measure" to "kata penggolong",
        "wordcard.pos.preposition" to "kata depan",
        "wordcard.pos.conjunction" to "kata sambung",
        "wordcard.pos.particle" to "partikel",
        "wordcard.pos.interjection" to "kata seru",
        "wordcard.pos.onomatopoeia" to "kata tiruan bunyi",
        "wordcard.pos.phrase" to "frasa",
        "wordcard.pos.idiom" to "idiom",
    )
    override val en = mapOf(
        "wordcard.play_audio" to "Play audio",
        "wordcard.play_example" to "Play example sentence",
        "wordcard.examples" to "Example sentences",
        "wordcard.more" to "Show more",
        "wordcard.less" to "Show less",
        "wordcard.pos.noun" to "Noun",
        "wordcard.pos.verb" to "Verb",
        "wordcard.pos.adjective" to "Adjective",
        "wordcard.pos.adverb" to "Adverb",
        "wordcard.pos.pronoun" to "Pronoun",
        "wordcard.pos.numeral" to "Numeral",
        "wordcard.pos.measure" to "Measure word",
        "wordcard.pos.preposition" to "Preposition",
        "wordcard.pos.conjunction" to "Conjunction",
        "wordcard.pos.particle" to "Particle",
        "wordcard.pos.interjection" to "Interjection",
        "wordcard.pos.onomatopoeia" to "Onomatopoeia",
        "wordcard.pos.phrase" to "Phrase",
        "wordcard.pos.idiom" to "Idiom",
    )
    override val zh = mapOf(
        "wordcard.play_audio" to "播放发音",
        "wordcard.play_example" to "播放例句",
        "wordcard.examples" to "例句",
        "wordcard.more" to "展开更多",
        "wordcard.less" to "收起",
        "wordcard.pos.noun" to "名词",
        "wordcard.pos.verb" to "动词",
        "wordcard.pos.adjective" to "形容词",
        "wordcard.pos.adverb" to "副词",
        "wordcard.pos.pronoun" to "代词",
        "wordcard.pos.numeral" to "数词",
        "wordcard.pos.measure" to "量词",
        "wordcard.pos.preposition" to "介词",
        "wordcard.pos.conjunction" to "连词",
        "wordcard.pos.particle" to "助词",
        "wordcard.pos.interjection" to "叹词",
        "wordcard.pos.onomatopoeia" to "拟声词",
        "wordcard.pos.phrase" to "短语",
        "wordcard.pos.idiom" to "成语",
    )
}
