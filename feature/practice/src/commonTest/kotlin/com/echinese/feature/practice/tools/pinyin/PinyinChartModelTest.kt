package com.echinese.feature.practice.tools.pinyin

import com.echinese.core.platform.fake.FakeAudioPlayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PinyinChartModelTest {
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
    fun 快速连点只保留最后一格高亮() {
        val model = PinyinChartModel(FakeAudioPlayer())
        val first = PinyinData.initials[0]
        val second = PinyinData.initials[1]

        model.play(first)
        model.play(second)
        model.clearHighlight(first.id)

        assertEquals(second.id, model.state.value.activeId)
    }

    @Test
    fun 高亮回调到达时清空高亮() {
        val model = PinyinChartModel(FakeAudioPlayer())
        val cell = PinyinData.finals[0]
        model.play(cell)

        model.clearHighlight(cell.id)

        assertNull(model.state.value.activeId)
    }

    @Test
    fun 切换分段并清除上一段高亮() {
        val model = PinyinChartModel(FakeAudioPlayer())
        model.play(PinyinData.tones[0])

        model.select(PinyinSection.Final)

        assertEquals(PinyinSection.Final, model.state.value.section)
        assertNull(model.state.value.activeId)
    }
}
