package com.echinese.engine.step.stem.passage

import com.echinese.core.designsystem.i18n.StringTable

/** 短文题干块的界面文案：拼音开关和句子朗读的无障碍描述。 */
object PassageStrings : StringTable {
    override val prefix = "passage."
    override val id = mapOf(
        "passage.pinyin_toggle" to "拼音",
        "passage.read_sentence" to "Baca kalimat",
    )
    override val en = mapOf(
        "passage.pinyin_toggle" to "拼音",
        "passage.read_sentence" to "Read the sentence",
    )
    override val zh = mapOf(
        "passage.pinyin_toggle" to "拼音",
        "passage.read_sentence" to "朗读句子",
    )
}
