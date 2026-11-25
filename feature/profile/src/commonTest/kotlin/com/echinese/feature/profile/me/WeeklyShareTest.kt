package com.echinese.feature.profile.me

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.platform.api.ShareService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Y-03 分享卡：周报 → 卡片数据映射，以及图片 / 文字 / 复制链接的降级顺序。 */
class WeeklyShareTest {
    private val strings = Strings(Langs.ID, listOf(MeStrings))

    @Test
    fun `卡片数据映射名字等级周次与三项数字`() {
        val card = weeklyShareCardUi(testWeeklyReport(), accountName = "", strings = strings)
        assertEquals("Laporan belajar HSK 3 Rina · minggu ke-47", card.title)
        assertEquals("+9", card.delta)
        assertEquals("poin", card.unit)
        assertEquals("Perkiraan skor (estimasi) 140 → 149 · lulus ±180", card.scoreLine)
        assertEquals(listOf("Belajar", "Durasi", "Kata baru"), card.stats.map { it.label })
        assertEquals(listOf("5 hari", "68 menit", "32 kata"), card.stats.map { it.value })
        assertEquals(listOf(10, 18, 0, 12, 20, 8, 0), card.bars.map { it.minutes })
        assertEquals("eChinese", card.brand)
        assertEquals("echinese.app", card.link)
        assertTrue(card.tagline.isNotBlank())
    }

    @Test
    fun `没有周次时卡片标题省略周次`() {
        val card = weeklyShareCardUi(testWeeklyReport(week = "not-a-week"), accountName = "", strings = strings)
        assertEquals("Laporan belajar HSK 3 Rina", card.title)
    }

    @Test
    fun `负数记录按0显示`() {
        val report = testWeeklyReport().copy(studyDays = -1, minutes = -5, newWords = -2)
        val card = weeklyShareCardUi(report, accountName = "", strings = strings)
        assertEquals(listOf("0 hari", "0 menit", "0 kata"), card.stats.map { it.value })
    }

    @Test
    fun `分享图片成功时不再发文字`() {
        val share = RecordingShare(imageResult = true, textResult = true)
        val image = ShareImageData(width = 2, height = 2, argb = intArrayOf(1, 2, 3, 4))
        val outcome = shareWeeklyReport(image, "teks", "https://echinese.app/x", share) { copied += it }

        assertEquals(WeeklyShareOutcome.Image, outcome)
        assertEquals(1, share.imageCalls)
        assertEquals(0, share.textCalls)
        assertEquals(2, share.imageWidth)
        assertEquals(2, share.imageHeight)
        assertEquals(4, share.imagePixels)
        assertEquals("teks", share.imageText)
        assertTrue(copied.isEmpty())
    }

    @Test
    fun `shareImage返回false时退回shareText`() {
        val share = RecordingShare(imageResult = false, textResult = true)
        val image = ShareImageData(width = 2, height = 2, argb = intArrayOf(1, 2, 3, 4))
        val outcome = shareWeeklyReport(image, "teks", "https://echinese.app/x", share) { copied += it }

        assertEquals(WeeklyShareOutcome.Text, outcome)
        assertEquals(1, share.imageCalls)
        assertEquals(1, share.textCalls)
        assertEquals("teks", share.lastText)
        assertTrue(copied.isEmpty())
    }

    @Test
    fun `没有图片时直接发文字`() {
        val share = RecordingShare(imageResult = false, textResult = true)
        val outcome = shareWeeklyReport(null, "teks", null, share) { copied += it }

        assertEquals(WeeklyShareOutcome.Text, outcome)
        assertEquals(0, share.imageCalls)
        assertEquals(1, share.textCalls)
    }

    @Test
    fun `图片和文字都失败时复制链接`() {
        val share = RecordingShare(imageResult = false, textResult = false)
        val image = ShareImageData(width = 2, height = 2, argb = intArrayOf(1, 2, 3, 4))
        val outcome = shareWeeklyReport(image, "teks", " https://echinese.app/share/2026-W47 ", share) {
            copied += it
        }

        assertEquals(WeeklyShareOutcome.LinkCopied, outcome)
        assertEquals(listOf("https://echinese.app/share/2026-W47"), copied)
    }

    @Test
    fun `都失败且没有链接时不可用`() {
        val share = RecordingShare(imageResult = false, textResult = false)
        val outcome = shareWeeklyReport(null, "teks", null, share) { copied += it }

        assertEquals(WeeklyShareOutcome.Unavailable, outcome)
        assertTrue(copied.isEmpty())
    }

    @Test
    fun `平台抛异常时按失败降级`() {
        val share = RecordingShare(imageResult = false, textResult = true, throwOnImage = true)
        val image = ShareImageData(width = 2, height = 2, argb = intArrayOf(1, 2, 3, 4))
        val outcome = shareWeeklyReport(image, "teks", null, share) { copied += it }

        assertEquals(WeeklyShareOutcome.Text, outcome)
        assertEquals(1, share.textCalls)
        assertEquals("teks", share.lastText)
    }

    private val copied = mutableListOf<String>()

    /** 记录调用参数、可配置返回值的假分享服务。 */
    private class RecordingShare(
        private val imageResult: Boolean,
        private val textResult: Boolean,
        private val throwOnImage: Boolean = false,
    ) : ShareService {
        var imageCalls = 0
        var textCalls = 0
        var lastText: String? = null
        var imageWidth = 0
        var imageHeight = 0
        var imagePixels = 0
        var imageText: String? = null

        override fun shareImage(width: Int, height: Int, argb: IntArray, text: String?): Boolean {
            imageCalls += 1
            imageWidth = width
            imageHeight = height
            imagePixels = argb.size
            imageText = text
            if (throwOnImage) error("platform failure")
            return imageResult
        }

        override fun shareText(text: String): Boolean {
            textCalls += 1
            lastText = text
            return textResult
        }
    }
}
