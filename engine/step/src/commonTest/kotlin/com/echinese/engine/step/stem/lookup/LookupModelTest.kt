package com.echinese.engine.step.stem.lookup

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.DictWord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 查词面板的数据映射：讲解语言、拼音回退、组词顺序和空数据。 */
class LookupModelTest {
    @Test
    fun 面板映射按讲解语言取释义和组词() {
        val panel = LookupFixtures.tea.toLookupPanel(Langs.EN)
        assertEquals("茶", panel.char)
        assertEquals("chá", panel.pinyin)
        assertEquals("tea", panel.meaning)
        assertEquals(listOf("喝茶", "茶馆", "红茶"), panel.words.map { it.hanzi })
        assertEquals(listOf("drink tea", "teahouse", "black tea"), panel.words.map { it.meaning })
        assertEquals("C-茶", panel.pointId)
    }

    @Test
    fun 考纲外的字没有考点id_面板据此隐藏加入生词本() {
        val panel = LookupFixtures.tea.copy(pointId = null).toLookupPanel(Langs.ID)
        assertNull(panel.pointId)
    }

    @Test
    fun 讲解语言缺失时按印尼语再英语回退() {
        val entry = LookupFixtures.tea.copy(
            meaning = LocalizedText.of(Langs.ID to "teh"),
            words = listOf(DictWord("喝茶", "hē chá", LocalizedText.of(Langs.EN to "drink tea"))),
        )
        val panel = entry.toLookupPanel(Langs.ZH)
        assertEquals("teh", panel.meaning)
        assertEquals("drink tea", panel.words.single().meaning)
    }

    @Test
    fun 拼音为空时回退到字上的拼音() {
        val entry = LookupFixtures.tea.copy(pinyin = "   ")
        val panel = entry.toLookupPanel(Langs.ID, fallbackPinyin = "chá")
        assertEquals("chá", panel.pinyin)
    }

    @Test
    fun 组词按顺序映射并过滤空词() {
        val entry = LookupFixtures.tea.copy(
            words = listOf(
                DictWord("喝茶", "hē chá", LocalizedText.of(Langs.ID to "minum teh")),
                DictWord("  ", " ", LocalizedText.Empty),
                DictWord("红茶", "", LocalizedText.of(Langs.ID to "teh hitam")),
            ),
        )
        val panel = entry.toLookupPanel(Langs.ID)
        assertEquals(listOf("喝茶", "红茶"), panel.words.map { it.hanzi })
        assertEquals(listOf("minum teh", "teh hitam"), panel.words.map { it.meaning })
    }

    @Test
    fun 没有选中或没有词条时面板为空() {
        assertNull(LookupUiState().panel(Langs.ID))
        assertNull(LookupUiState(selection = LookupSelection(10, LookupFixtures.chars[10])).panel(Langs.ID))
        assertNull(
            LookupUiState(
                selection = LookupSelection(10, LookupFixtures.chars[10]),
                entry = null,
                loading = true,
            ).panel(Langs.ID),
        )
    }

    @Test
    fun 文案表三种语言完整() {
        assertTrue(LookupStrings.problems().isEmpty(), LookupStrings.problems().joinToString())
    }
}
