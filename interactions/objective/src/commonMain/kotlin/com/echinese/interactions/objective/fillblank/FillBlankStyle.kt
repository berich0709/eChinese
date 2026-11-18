package com.echinese.interactions.objective.fillblank

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.TextStyles

/** 句子汉字 36sp / 行高 1.2（原型 .rc b）。 */
internal val SentenceHanziStyle = TextStyles.HanziM.copy(fontSize = 36.sp, lineHeight = 43.sp)

/** 句子拼音 12sp / 行高 15sp（原型 .rc i 13px，按题干要求取 12sp）。 */
internal val SentencePinyinStyle = TextStyles.Pinyin.copy(fontSize = 12.sp, lineHeight = 15.sp)
internal val PinyinRowHeight = SentencePinyinStyle.lineHeight.value.dp

/** 标点只占汉字位置，不占拼音行。 */
internal val FillSentenceChar.isPunctuation: Boolean
    get() = text.isNotEmpty() && text.none { it.isLetterOrDigit() }

/** 当前拼音档位下这个字是否显示拼音（all / new_words / off）。 */
internal fun pinyinFor(char: FillSentenceChar, mode: String): String? = when {
    char.isPunctuation -> null
    mode == "off" -> null
    mode == "new_words" && !char.isNew -> null
    else -> char.pinyin
}

/** 非标点在 new_words 档也保留空拼音行，保证所有汉字的基线一致。 */
internal fun reservesPinyinLine(char: FillSentenceChar, mode: String): Boolean =
    !char.isPunctuation && mode != "off"
