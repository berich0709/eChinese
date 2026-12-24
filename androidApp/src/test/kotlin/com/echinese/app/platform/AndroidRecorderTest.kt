package com.echinese.app.platform

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** REQ-015：AndroidRecorder 16kHz 单声道语音参数与旧录音自动清理（>24h 或超出最近 20 个）。 */
class AndroidRecorderTest {

    @Test
    fun 录音参数使用16000Hz单声道与低码率() {
        assertEquals(16_000, AndroidRecorder.AUDIO_SAMPLE_RATE)
        assertEquals(1, AndroidRecorder.AUDIO_CHANNELS)
        assertTrue(AndroidRecorder.AUDIO_BIT_RATE in 24_000..32_000)
        assertEquals(24L * 60 * 60 * 1_000, AndroidRecorder.MAX_RECORDING_AGE_MS)
        assertEquals(20, AndroidRecorder.MAX_RECORDINGS)
    }

    @Test
    fun 清理超过24小时的旧录音文件且保留24小时内文件() {
        val dir = Files.createTempDirectory("echinese-rec-age").toFile()
        try {
            val now = 1_700_000_000_000L
            val expired = File(dir, "expired.m4a").apply {
                writeText("old")
                setLastModified(now - AndroidRecorder.MAX_RECORDING_AGE_MS - 1_000L)
            }
            val recent = File(dir, "recent.m4a").apply {
                writeText("new")
                setLastModified(now - 60_000L)
            }

            pruneOldRecordings(dir, now)

            assertFalse(expired.exists(), "超过 24 小时的旧录音应被删除")
            assertTrue(recent.exists(), "24 小时内的录音应保留")
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun 超出最近20个录音时仅保留最新的20个() {
        val dir = Files.createTempDirectory("echinese-rec-count").toFile()
        try {
            val now = 1_700_000_000_000L
            val files = (1..25).map { idx ->
                File(dir, "rec_${idx.toString().padStart(2, '0')}.m4a").apply {
                    writeText("data-$idx")
                    setLastModified(now - (26 - idx) * 1_000L)
                }
            }

            pruneOldRecordings(dir, now)

            val remaining = dir.listFiles().orEmpty().map { it.name }.sorted()
            assertEquals(20, remaining.size)
            // 最旧的 1..5 被删，最新的 6..25 保留。
            for (i in 0 until 5) assertFalse(files[i].exists(), "旧文件 ${files[i].name} 应被清理")
            for (i in 5 until 25) assertTrue(files[i].exists(), "新文件 ${files[i].name} 应保留")
        } finally {
            dir.deleteRecursively()
        }
    }
}
