package com.echinese.shell

import com.echinese.core.platform.api.MediaCache
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CT-4：预取调度的单测（不联网）：打开课时只取一次本课 + 下一课；完成课时在「自动下载下一单元」打开时
 * 以 Wi-Fi 方式取下一单元；关闭时完全不下载；取地址失败后允许下次重试。
 */
class MediaPrefetchTest {

    @Test
    fun 打开课时预取本课和下一课且重复打开只触发一次() = runTest {
        val source = FakeSource(lesson = listOf("https://cdn.test/a.png", "https://cdn.test/b.wav"))
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this) { true }

        prefetch.onLessonOpened("ls_1")
        prefetch.onLessonOpened("ls_1")
        advanceUntilIdle()

        assertEquals(listOf(MediaCacheCall(listOf("https://cdn.test/a.png", "https://cdn.test/b.wav"), false)), media.calls)
        assertEquals(1, source.lessonCalls)
        assertEquals(0, source.unitCalls)
    }

    @Test
    fun 完成课时在自动下载打开时用WiFi预取下一单元() = runTest {
        val source = FakeSource(unit = listOf("https://cdn.test/u.png"))
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this) { true }

        prefetch.onLessonCompleted("ls_1")
        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()

        assertEquals(listOf(MediaCacheCall(listOf("https://cdn.test/u.png"), true)), media.calls)
        assertEquals(1, source.unitCalls)
    }

    @Test
    fun 关闭自动下载下一单元时完成课时不下载() = runTest {
        val source = FakeSource(unit = listOf("https://cdn.test/u.png"))
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this) { false }

        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()

        assertTrue(media.calls.isEmpty())
        assertEquals(0, source.unitCalls)
    }

    @Test
    fun 取地址失败后下次完成课时还能重试() = runTest {
        val source = FakeSource(unit = listOf("https://cdn.test/u.png"), failTimes = 1)
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this) { true }

        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()
        assertTrue(media.calls.isEmpty())

        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()
        assertEquals(listOf(MediaCacheCall(listOf("https://cdn.test/u.png"), true)), media.calls)
    }

    private class FakeSource(
        private val lesson: List<String> = emptyList(),
        private val unit: List<String> = emptyList(),
        private var failTimes: Int = 0,
    ) : LessonMediaSource {
        var lessonCalls = 0
        var unitCalls = 0

        override suspend fun lessonMediaUrls(lessonId: String): List<String> {
            lessonCalls++
            return lesson
        }

        override suspend fun nextUnitMediaUrls(lessonId: String): List<String> {
            unitCalls++
            if (failTimes > 0) {
                failTimes--
                error("offline")
            }
            return unit
        }
    }

    private data class MediaCacheCall(val urls: List<String>, val wifiOnly: Boolean)

    private class RecordingMedia : MediaCache {
        val calls = mutableListOf<MediaCacheCall>()

        override suspend fun prefetch(urls: List<String>, wifiOnly: Boolean): Int {
            calls += MediaCacheCall(urls, wifiOnly)
            return urls.size
        }
    }
}
