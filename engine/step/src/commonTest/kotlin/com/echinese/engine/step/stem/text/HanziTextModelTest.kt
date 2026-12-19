package com.echinese.engine.step.stem.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HanziTextModelTest {
    @Test
    fun 解析示例JSON得到逐字拼音和生字标记() {
        val data = HanziTextFixtures.data()
        assertEquals(8, data.chars.size)
        assertEquals("我", data.chars.first().text)
        assertEquals("wǒ", data.chars.first().pinyin)
        assertEquals("热", data.chars[5].text)
        assertEquals("rè", data.chars[5].pinyin)
        assertTrue(data.chars[5].isNew)
        assertTrue(data.chars.last().isPunctuation)
        assertEquals("我想喝一杯热茶。", data.translation?.get("zh"))
    }

    @Test
    fun 三档拼音设置分别显示全部仅生字和不显示() {
        val chars = HanziTextFixtures.data().chars
        val newWord = chars.first { it.isNew }
        val normal = chars.first { it.text == "我" }
        val punctuation = chars.last()

        assertEquals("wǒ", pinyinFor(normal, PinyinMode.All))
        assertEquals("rè", pinyinFor(newWord, PinyinMode.All))
        assertNull(pinyinFor(normal, PinyinMode.NewWords))
        assertEquals("rè", pinyinFor(newWord, PinyinMode.NewWords))
        assertNull(pinyinFor(normal, PinyinMode.Off))
        assertNull(pinyinFor(newWord, PinyinMode.Off))
        assertNull(pinyinFor(punctuation, PinyinMode.All))
    }

    @Test
    fun 标点不占拼音行非生字在生字档仍占空行() {
        val chars = HanziTextFixtures.data().chars
        val punctuation = chars.last()
        val normal = chars.first { !it.isPunctuation && !it.isNew }
        val newWord = chars.first { it.isNew }

        assertFalse(reservesPinyinLine(punctuation, PinyinMode.All))
        assertFalse(reservesPinyinLine(punctuation, PinyinMode.NewWords))
        assertTrue(reservesPinyinLine(normal, PinyinMode.All))
        assertTrue(reservesPinyinLine(normal, PinyinMode.NewWords))
        assertTrue(reservesPinyinLine(newWord, PinyinMode.NewWords))
        assertFalse(reservesPinyinLine(normal, PinyinMode.Off))
        assertFalse(reservesPinyinLine(newWord, PinyinMode.Off))
    }

    @Test
    fun 缺拼音的汉字仍保留拼音行() {
        val char = HanziTextChar(text = "茶", pinyin = null)
        assertNull(pinyinFor(char, PinyinMode.All))
        assertTrue(reservesPinyinLine(char, PinyinMode.All))
    }

    @Test
    fun 显示拼音全小写_数据里的大写原样保留() {
        val char = HanziTextChar(text = "北", pinyin = "Běi")
        assertEquals("Běi", char.pinyin)
        assertEquals("běi", pinyinFor(char, PinyinMode.All))
    }

    @Test
    fun 未知设置回退到仅生字() {
        assertEquals(PinyinMode.NewWords, PinyinMode.from(null))
        assertEquals(PinyinMode.NewWords, PinyinMode.from("bogus"))
        assertEquals(PinyinMode.All, PinyinMode.from("all"))
        assertEquals(PinyinMode.NewWords, PinyinMode.from("new_words"))
        assertEquals(PinyinMode.Off, PinyinMode.from("off"))
    }

    @Test
    fun 未知尺寸回退普通尺寸() {
        assertEquals(HanziTextSize.Large, HanziTextSize.from("large"))
        assertEquals(HanziTextSize.Normal, HanziTextSize.from("huge"))
        assertEquals(HanziTextSize.Normal, HanziTextSize.from(null))
    }

    @Test
    fun 没有可用字时返回null不崩溃() {
        assertNull(HanziTextData.from(HanziTextFixtures.objectOf("{}")))
        assertNull(HanziTextData.from(HanziTextFixtures.objectOf("""{"chars": []}""")))
        assertNull(HanziTextData.from(HanziTextFixtures.objectOf("""{"chars": [{"pinyin": "wǒ"}, 3]}""")))
    }

    @Test
    fun 坏掉的单字丢弃其余照常解析() {
        val data = HanziTextData.from(
            HanziTextFixtures.objectOf("""{"chars": [{"c": "我", "pinyin": "wǒ"}, {"nope": 1}, "想"]}"""),
        )!!
        assertEquals(listOf("我", "想"), data.chars.map { it.text })
        assertNull(data.chars[1].pinyin)
    }
}
