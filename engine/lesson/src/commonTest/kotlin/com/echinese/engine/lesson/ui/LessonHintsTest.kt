package com.echinese.engine.lesson.ui

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.Langs
import com.echinese.engine.lesson.LessonStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** XLG-CC-6：题目提示的文本选择与「检查」按钮文案（还差 N 项 / 普通检查）。 */
class LessonHintsTest {
    @Test
    fun 提示文本按讲解语言取并去掉空文本() {
        val hints = listOf(
            LocalizedText.of("id" to "  Perhatikan nada kedua  ", "en" to "Watch the second tone"),
            LocalizedText.of("id" to "   "),
            LocalizedText.of("en" to "Only English"),
        )
        assertEquals(
            listOf("Perhatikan nada kedua", "Only English"),
            hintTexts(hints, Langs.ID),
        )
        assertEquals(
            listOf("Watch the second tone", "Only English"),
            hintTexts(hints, Langs.EN),
        )
        // 没有该语言的译文时按 LocalizedText 的回退链取，不丢提示。
        assertEquals(listOf("satu"), hintTexts(listOf(LocalizedText.of("id" to "satu")), Langs.ZH))
    }

    @Test
    fun 检查按钮文案_未选满显示还要选N项() {
        val id = Strings(Langs.ID, listOf(LessonStrings, DesignStrings))
        assertEquals("Pilih 2 lagi", checkButtonLabel(id, 2))
        assertEquals("Periksa", checkButtonLabel(id))
        assertEquals("Periksa", checkButtonLabel(id, 0))

        val zh = Strings(Langs.ZH, listOf(LessonStrings, DesignStrings))
        assertEquals("还要选 1 项", checkButtonLabel(zh, 1))
        assertEquals("检查", checkButtonLabel(zh))

        val en = Strings(Langs.EN, listOf(LessonStrings, DesignStrings))
        assertEquals("Select 3 more", checkButtonLabel(en, 3))
        assertEquals("Check", checkButtonLabel(en))
    }

    @Test
    fun 提示与检查文案三语齐全() {
        assertTrue(LessonStrings.problems().isEmpty(), LessonStrings.problems().joinToString())
    }
}
