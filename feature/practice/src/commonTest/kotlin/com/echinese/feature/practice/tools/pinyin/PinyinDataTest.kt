package com.echinese.feature.practice.tools.pinyin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PinyinDataTest {
    @Test
    fun 声母共21个且顺序为标准顺序() {
        val expected = listOf(
            "b", "p", "m", "f", "d", "t", "n", "l", "g", "k", "h",
            "j", "q", "x", "zh", "ch", "sh", "r", "z", "c", "s",
        )
        assertEquals(21, PinyinData.initials.size)
        assertEquals(expected, PinyinData.initials.map { it.display })
        assertEquals(21, PinyinData.initials.map { it.id }.toSet().size)
    }

    @Test
    fun 韵母按单复鼻三组且共24个() {
        assertEquals(6, PinyinData.finalsOf(FinalGroup.Simple).size)
        assertEquals(9, PinyinData.finalsOf(FinalGroup.Compound).size)
        assertEquals(9, PinyinData.finalsOf(FinalGroup.Nasal).size)
        assertEquals(24, PinyinData.finals.size)
        assertEquals(24, PinyinData.finals.map { it.id }.toSet().size)
        assertTrue(PinyinData.finals.all { it.group != null })
        assertEquals(FinalGroup.entries.toList(), PinyinData.finalGroups.keys.toList())
    }

    @Test
    fun 韵母每组都非空且组内分组一致() {
        PinyinData.finalGroups.forEach { (group, cells) ->
            assertTrue(cells.isNotEmpty(), "$group 不能为空")
            assertTrue(cells.all { it.group == group && it.section == PinyinSection.Final })
        }
    }

    @Test
    fun 四个声调以ma为例() {
        assertEquals(listOf("mā", "má", "mǎ", "mà"), PinyinData.tones.map { it.display })
        assertEquals(listOf(1, 2, 3, 4), PinyinData.tones.map { it.tone })
        assertEquals(
            listOf("media/pinyin/ma1.m4a", "media/pinyin/ma2.m4a", "media/pinyin/ma3.m4a", "media/pinyin/ma4.m4a"),
            PinyinData.tones.map { it.audioUrl },
        )
    }

    @Test
    fun 点读url按音节加声调数字生成() {
        assertEquals("media/pinyin/ma1.m4a", pinyinAudioUrl("ma", 1))
        assertEquals("media/pinyin/ma3.m4a", pinyinAudioUrl("ma", 3))
        val b = PinyinData.initials.first { it.display == "b" }
        assertEquals("media/pinyin/bo1.m4a", b.audioUrl)
        val v = PinyinData.finalsOf(FinalGroup.Simple).first { it.display == "ü" }
        assertEquals("media/pinyin/yu1.m4a", v.audioUrl)
        val nasal = PinyinData.finalsOf(FinalGroup.Nasal).first { it.display == "ing" }
        assertEquals("media/pinyin/ying1.m4a", nasal.audioUrl)
    }

    @Test
    fun 非法声调直接报错而不是生成坏路径() {
        assertFailsWith<IllegalArgumentException> { pinyinAudioUrl("ma", 0) }
        assertFailsWith<IllegalArgumentException> { pinyinAudioUrl("ma", 5) }
    }

    @Test
    fun 每个分段的格子都能取到() {
        assertEquals(PinyinData.tones, PinyinData.cells(PinyinSection.Tone))
        assertEquals(PinyinData.initials, PinyinData.cells(PinyinSection.Initial))
        assertEquals(PinyinData.finals, PinyinData.cells(PinyinSection.Final))
    }
}
