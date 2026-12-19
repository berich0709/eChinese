package com.echinese.interactions.objective.fillblank

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.engine.step.kit.PinyinTextRules

/** 句子汉字 36sp / 行高 1.2（原型 .rc b）。 */
internal val SentenceHanziStyle = TextStyles.HanziM.copy(fontSize = 36.sp, lineHeight = 43.sp)

/** 句子拼音字号 0.55em、全小写、默认 muted（规范第 4 节）。 */
internal val SentencePinyinStyle = PinyinTextRules.style(SentenceHanziStyle)
internal val PinyinRowHeight = SentencePinyinStyle.lineHeight.value.dp
internal val SentenceHanziLineHeight = SentenceHanziStyle.lineHeight.value.dp

/** 空的底线式空位高度：与逐字排版的拼音槽 + 汉字行高一致，底边对齐汉字基线。 */
internal val FillBlankCellHeight = PinyinRowHeight + SentenceHanziLineHeight

/** 标点只占汉字位置，不占拼音行。 */
internal val FillSentenceChar.isPunctuation: Boolean
    get() = text.isNotEmpty() && text.none { it.isLetterOrDigit() }

/** 当前拼音档位下这个字是否显示拼音（all / new_words / off）。 */
internal fun pinyinFor(char: FillSentenceChar, mode: String): String? = when {
    char.isPunctuation -> null
    mode == "off" -> null
    mode == "new_words" && !char.isNew -> null
    else -> PinyinTextRules.display(char.pinyin)
}

/** 非标点在 new_words 档也保留空拼音行，保证所有汉字的基线一致。 */
internal fun reservesPinyinLine(char: FillSentenceChar, mode: String): Boolean =
    !char.isPunctuation && mode != "off"
