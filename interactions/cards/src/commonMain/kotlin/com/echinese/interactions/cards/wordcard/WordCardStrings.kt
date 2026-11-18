package com.echinese.interactions.cards.wordcard

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 词卡插件的界面文案。汉字、拼音、释义、词性、HSK 等级、例句都是内容数据，
 * 跟随讲解语言；这里只放无障碍 / 按钮说明。三种语言的键必须一致，单测用 problems() 校验。
 */
object WordCardStrings : StringTable {
    override val prefix = "wordcard."
    override val id = mapOf(
        "wordcard.play_audio" to "Putar audio",
    )
    override val en = mapOf(
        "wordcard.play_audio" to "Play audio",
    )
    override val zh = mapOf(
        "wordcard.play_audio" to "播放发音",
    )
}
