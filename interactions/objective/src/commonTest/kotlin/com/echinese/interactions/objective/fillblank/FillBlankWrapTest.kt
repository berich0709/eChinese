package com.echinese.interactions.objective.fillblank

import kotlin.test.Test
import kotlin.test.assertEquals

/** 填空句子避头尾：标点不落行首，和前面的字（及其拼音）一起换行。 */
class FillBlankWrapTest {
    private fun sentence(vararg parts: FillSentencePart) = parts.toList()

    private fun text(part: FillSentencePart): String = when (part) {
        is FillSentenceChar -> part.text
        is FillSentenceBlank -> "[${part.index}]"
    }

    private fun units(vararg parts: FillSentencePart) =
        fillSentenceWrapUnits(sentence(*parts)).map { unit -> unit.joinToString("") { text(it) } }

    @Test
    fun 逗号跟着前一个字同一单位_换行时不会落到行首() {
        assertEquals(
            listOf("中", "国，", "他"),
            units(
                FillSentenceChar("中", "zhōng"),
                FillSentenceChar("国", "guó"),
                FillSentenceChar("，"),
                FillSentenceChar("他", "tā"),
            ),
        )
    }

    @Test
    fun 空位后的标点跟着空位一起换行() {
        assertEquals(
            listOf("我", "[0]，", "他"),
            units(
                FillSentenceChar("我", "wǒ"),
                FillSentenceBlank(index = 0, mode = FillBlankMode.Bank, id = "b0"),
                FillSentenceChar("，"),
                FillSentenceChar("他", "tā"),
            ),
        )
    }

    @Test
    fun 连续标点合并到前一个字_开标点并入后一个字() {
        assertEquals(
            listOf("好！？", "“你", "好”"),
            units(
                FillSentenceChar("好", "hǎo"),
                FillSentenceChar("！"),
                FillSentenceChar("？"),
                FillSentenceChar("“"),
                FillSentenceChar("你", "nǐ"),
                FillSentenceChar("好", "hǎo"),
                FillSentenceChar("”"),
            ),
        )
    }

    @Test
    fun 句子开头就是标点时保留不崩() {
        assertEquals(
            listOf("。", "他"),
            units(
                FillSentenceChar("。"),
                FillSentenceChar("他", "tā"),
            ),
        )
    }
}
