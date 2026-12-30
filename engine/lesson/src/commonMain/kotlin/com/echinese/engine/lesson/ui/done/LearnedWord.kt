package com.echinese.engine.lesson.ui.done

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef

/**
 * 完成页「本课学到的词」的一行。
 *
 * [meaning] 是内容数据（来自课时里的 word_card），不是界面文案，因此按内容语言展示；
 * [audio] 为空时该词不发音（宿主据此不提供发音回调）。
 */
data class LearnedWord(
    val hanzi: String,
    val pinyin: String,
    val meaning: LocalizedText,
    val audio: MediaRef? = null,
    val id: String = hanzi,
)
