package com.echinese.feature.practice.explore.pinyin

import com.echinese.core.platform.fake.FakeAudioPlayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** RV-02 拼音表搬回探索页：教学数据（4 声调 / 21 声母 / 24 韵母）与点读高亮逻辑。 */
class ExplorePinyinTest {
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
    fun 四个声调以ma为例() {
        assertEquals(listOf("mā", "má", "mǎ", "mà"), PinyinData.tones.map { it.display })
        assertEquals(listOf(1, 2, 3, 4), PinyinData.tones.map { it.tone })
        assertEquals(
            listOf("media/pinyin/ma1.m4a", "media/pinyin/ma2.m4a", "media/pinyin/ma3.m4a", "media/pinyin/ma4.m4a"),
            PinyinData.tones.map { it.audioUrl },
        )
    }

    @Test
    fun 点读url按音节加声调数字生成且非法声调报错() {
        assertEquals("media/pinyin/ma1.m4a", pinyinAudioUrl("ma", 1))
        assertEquals("media/pinyin/ma3.m4a", pinyinAudioUrl("ma", 3))
        assertEquals("media/pinyin/bo1.m4a", PinyinData.initials.first { it.display == "b" }.audioUrl)
        assertEquals(
            "media/pinyin/yu1.m4a",
            PinyinData.finalsOf(FinalGroup.Simple).first { it.display == "ü" }.audioUrl,
        )
        assertEquals(
            "media/pinyin/ying1.m4a",
            PinyinData.finalsOf(FinalGroup.Nasal).first { it.display == "ing" }.audioUrl,
        )
        assertFailsWith<IllegalArgumentException> { pinyinAudioUrl("ma", 0) }
        assertFailsWith<IllegalArgumentException> { pinyinAudioUrl("ma", 5) }
    }

    @Test
    fun 点读播放对应音轨并高亮该格() {
        val audio = FakeAudioPlayer()
        val model = PinyinChartModel(audio)
        val cell = PinyinData.tones[2]

        model.play(cell)

        assertEquals(listOf("media/pinyin/ma3.m4a" to 1f), audio.played)
        assertEquals(cell.id, model.state.value.activeId)
    }

    @Test
    fun 快速连点只保留最后一格高亮且切换分段清高亮() {
        val model = PinyinChartModel(FakeAudioPlayer())
        val first = PinyinData.initials[0]
        val second = PinyinData.initials[1]

        model.play(first)
        model.play(second)
        model.clearHighlight(first.id)
        assertEquals(second.id, model.state.value.activeId)

        model.select(PinyinSection.Final)
        assertEquals(PinyinSection.Final, model.state.value.section)
        assertNull(model.state.value.activeId)
    }

    @Test
    fun 每个分段的格子都能取到() {
        assertEquals(PinyinData.tones, PinyinData.cells(PinyinSection.Tone))
        assertEquals(PinyinData.initials, PinyinData.cells(PinyinSection.Initial))
        assertEquals(PinyinData.finals, PinyinData.cells(PinyinSection.Final))
    }
}
