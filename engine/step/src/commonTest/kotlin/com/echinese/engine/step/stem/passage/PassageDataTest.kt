package com.echinese.engine.step.stem.passage

import com.echinese.core.designsystem.i18n.problems
import com.echinese.engine.step.stem.text.PinyinMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PassageDataTest {
    @Test
    fun 解析示例短文为三句逐字拼音() {
        val data = PassageFixtures.data()
        assertEquals(3, data.sentences.size)
        assertEquals("今天是星期六。", data.sentences[0].chars.joinToString("") { it.text })
        assertEquals("jīn", data.sentences[0].chars.first().pinyin)
        assertTrue(data.sentences[0].chars.last().isPunctuation)
        assertEquals("妈妈要了一杯茶。", data.sentences[2].chars.joinToString("") { it.text })
    }

    @Test
    fun 句子音频解码为媒体引用() {
        val sentence = PassageFixtures.data(PassageFixtures.AUDIO_JSON).sentences.single()
        assertEquals("media/audio/passage-1-s1.m4a", sentence.audio?.url)
        assertEquals("abc", sentence.audio?.hash)
    }

    @Test
    fun 没有音频的句子照常显示() {
        val sentence = PassageFixtures.data(PassageFixtures.NO_AUDIO_JSON).sentences.single()
        assertNull(sentence.audio)
        assertEquals(2, sentence.chars.size)
    }

    @Test
    fun 空音频地址不计为可朗读() {
        val data = PassageFixtures.data(
            """{"sentences": [{"chars": ["今"], "audio": {"url": ""}}]}""",
        )
        assertNull(data.sentences.single().audio)
    }

    @Test
    fun 坏句子单独丢弃其余句子保留() {
        val data = PassageFixtures.data(
            """{"sentences": [{"chars": [{"c": "今", "pinyin": "jīn"}]}, 3, {}, {"chars": []}]}""",
        )
        assertEquals(1, data.sentences.size)
        assertEquals("今", data.sentences.single().chars.single().text)
    }

    @Test
    fun 没有可用句子时返回null不崩溃() {
        assertNull(PassageData.from(PassageFixtures.objectOf("{}")))
        assertNull(PassageData.from(PassageFixtures.objectOf("""{"sentences": []}""")))
        assertNull(PassageData.from(PassageFixtures.objectOf("""{"sentences": [{"chars": []}, 3]}""")))
    }

    @Test
    fun 逐字摊平后仍保留每个字所属的句子() {
        val chars = PassageFixtures.data().flatChars()
        assertEquals(28, chars.size)
        assertEquals("今天是星期六。", chars.take(7).joinToString("") { it.char.text })
        assertEquals(0, chars[0].sentenceIndex)
        assertEquals(0, chars[6].sentenceIndex)
        assertEquals(1, chars[7].sentenceIndex)
        assertEquals(2, chars.last().sentenceIndex)
    }

    @Test
    fun 默认跟随宿主拼音档位且off时收起() {
        assertFalse(initialPinyinOn("off"))
        assertTrue(initialPinyinOn("all"))
        assertTrue(initialPinyinOn("new_words"))
        assertTrue(initialPinyinOn("bogus"))
    }

    @Test
    fun 打开时沿用宿主档位宿主off时改为全部() {
        assertEquals(PinyinMode.Off, pinyinModeFor(false, "all"))
        assertEquals(PinyinMode.All, pinyinModeFor(true, "all"))
        assertEquals(PinyinMode.NewWords, pinyinModeFor(true, "new_words"))
        assertEquals(PinyinMode.All, pinyinModeFor(true, "off"))
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(PassageStrings.problems().isEmpty(), PassageStrings.problems().joinToString())
    }
}
