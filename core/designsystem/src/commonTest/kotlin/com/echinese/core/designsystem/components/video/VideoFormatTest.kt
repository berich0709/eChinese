package com.echinese.core.designsystem.components.video

import com.echinese.core.designsystem.slot.VideoCaption
import com.echinese.core.designsystem.slot.VideoCue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * MD-2 ⑥：播放器共享层的纯逻辑（不碰 Compose / 平台）。
 * 续播的「≥ 95% 下次从头」、拖动换位置、字幕轨道选择、时间文案都在这里覆盖。
 */
class VideoFormatTest {

    @Test
    fun 已播时长按分秒与时分秒显示() {
        assertEquals("0:00", videoTimeLabel(0))
        assertEquals("0:05", videoTimeLabel(5_000))
        assertEquals("1:05", videoTimeLabel(65_000))
        assertEquals("59:59", videoTimeLabel(3_599_000))
        assertEquals("1:00:00", videoTimeLabel(3_600_000))
        assertEquals("1:01:01", videoTimeLabel(3_661_000))
        // 负数不显示成「-1:-1」。
        assertEquals("0:00", videoTimeLabel(-5_000))
    }

    @Test
    fun 拖动条位置与时间互转() {
        assertEquals(0L, videoPositionOf(0f, 60_000))
        assertEquals(30_000L, videoPositionOf(0.5f, 60_000))
        assertEquals(60_000L, videoPositionOf(1f, 60_000))
        // 越界收敛，时长未知时不动。
        assertEquals(0L, videoPositionOf(-1f, 60_000))
        assertEquals(60_000L, videoPositionOf(9f, 60_000))
        assertEquals(0L, videoPositionOf(0.5f, 0))
        assertEquals(0.5f, videoProgress(30_000, 60_000))
        assertEquals(1f, videoProgress(90_000, 60_000))
    }

    @Test
    fun 看完百分之九十五下次从头() {
        // 94% 仍然续播。
        assertEquals(56_400L, savedVideoPosition(56_400, 60_000))
        // 95% 正好从头。
        assertEquals(0L, savedVideoPosition(57_000, 60_000))
        assertEquals(0L, savedVideoPosition(60_000, 60_000))
        // 时长未知时保留位置，避免把断点抹掉。
        assertEquals(12_000L, savedVideoPosition(12_000, 0))
        assertEquals(0L, savedVideoPosition(-1, 60_000))
    }

    @Test
    fun 百分之九十算完成() {
        assertEquals(false, videoCompleted(53_999, 60_000))
        assertEquals(true, videoCompleted(54_000, 60_000))
        assertEquals(false, videoCompleted(54_000, 0))
    }

    @Test
    fun 倍速按固定档位循环() {
        assertEquals(1.25f, nextVideoSpeed(1f))
        assertEquals(0.75f, nextVideoSpeed(1.5f))
        assertEquals(1f, nextVideoSpeed(0.75f))
        // 不认识的倍速回到第一档。
        assertEquals(0.75f, nextVideoSpeed(2f))
        assertEquals("1×", videoSpeedLabel(1f))
        assertEquals("0.75×", videoSpeedLabel(0.75f))
        assertEquals("1.25×", videoSpeedLabel(1.25f))
    }

    @Test
    fun 字幕轨道按中文拼音界面语言排序并去重() {
        val captions = listOf(
            VideoCaption("id", cues = listOf(VideoCue(0, 1, "Halo"))),
            VideoCaption("zh", cues = listOf(VideoCue(0, 1, "你好"))),
            VideoCaption("zh-pinyin", cues = listOf(VideoCue(0, 1, "nǐ hǎo"))),
        )
        assertEquals(listOf("zh", "zh-pinyin", "id"), videoCaptionLangs(captions, "id"))
        // 界面语言是中文时中文轨道只出现一次。
        assertEquals(listOf("zh", "zh-pinyin"), videoCaptionLangs(captions, "zh"))
        // 界面语言没有字幕时，中文 / 拼音轨道仍然可选。
        assertEquals(listOf("zh", "zh-pinyin"), videoCaptionLangs(captions, "en"))
    }

    @Test
    fun 字幕按时间取当前一条() {
        val caption = VideoCaption(
            "id",
            cues = listOf(
                VideoCue(0, 2_000, "Halo"),
                VideoCue(2_000, 5_000, "Apa kabar?"),
            ),
        )
        assertEquals("Halo", videoCaptionText(caption, 0))
        assertEquals("Halo", videoCaptionText(caption, 1_999))
        assertEquals("Apa kabar?", videoCaptionText(caption, 2_000))
        assertNull(videoCaptionText(caption, 5_000))
        assertNull(videoCaptionText(null, 1_000))
    }

    @Test
    fun 字幕按钮文案表覆盖三种语言() {
        assertEquals("ds.video.caption.zh", videoCaptionLabelKey("zh", "id"))
        assertEquals("ds.video.caption.pinyin", videoCaptionLabelKey("zh-pinyin", "id"))
        assertEquals("ds.video.caption.ui", videoCaptionLabelKey("id", "id"))
        assertNull(videoCaptionLabelKey("en", "id"))
    }
}
