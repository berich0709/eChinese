package com.echinese.shell

import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.platform.api.MediaCache
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CT-4：预取调度的单测（不联网）：打开课时只取一次本课 + 下一课；完成课时在「自动下载下一单元」打开时
 * 以 Wi-Fi 方式取下一单元；关闭时完全不下载；取地址失败后允许下次重试。
 * CT-8：地址带类型（图片 / 音频），走 MediaCache.prefetchAssets。
 */
class MediaPrefetchTest {

    @Test
    fun 打开课时预取本课和下一课且重复打开只触发一次() = runTest {
        val source = FakeSource(
            lesson = listOf(
                MediaAsset("https://cdn.test/a.png", MediaAsset.Kind.IMAGE),
                MediaAsset("https://cdn.test/b.wav", MediaAsset.Kind.AUDIO),
            ),
        )
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this, autoDownloadNextUnit = { true })

        prefetch.onLessonOpened("ls_1")
        prefetch.onLessonOpened("ls_1")
        advanceUntilIdle()

        assertEquals(listOf(MediaCacheCall(source.lesson, false)), media.calls)
        assertEquals(1, source.lessonCalls)
        assertEquals(0, source.unitCalls)
    }

    @Test
    fun 完成课时在自动下载打开时用WiFi预取下一单元() = runTest {
        val source = FakeSource(unit = listOf(MediaAsset("https://cdn.test/u.mp3", MediaAsset.Kind.AUDIO)))
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this, autoDownloadNextUnit = { true })

        prefetch.onLessonCompleted("ls_1")
        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()

        assertEquals(listOf(MediaCacheCall(source.unit, true)), media.calls)
        assertEquals(1, source.unitCalls)
    }

    @Test
    fun 关闭自动下载下一单元时完成课时不下载() = runTest {
        val source = FakeSource(unit = listOf(MediaAsset("https://cdn.test/u.png", MediaAsset.Kind.IMAGE)))
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this, autoDownloadNextUnit = { false })

        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()

        assertTrue(media.calls.isEmpty())
        assertEquals(0, source.unitCalls)
    }

    @Test
    fun 打开课时不整段预取视频_只预取同批图片音频() = runTest {
        val video = MediaAsset("https://cdn.test/v.mp4", MediaAsset.Kind.VIDEO)
        val audio = MediaAsset("https://cdn.test/a.mp3", MediaAsset.Kind.AUDIO)
        val source = FakeSource(lesson = listOf(audio, video))
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this, autoDownloadNextUnit = { true })

        prefetch.onLessonOpened("ls_1")
        advanceUntilIdle()

        assertEquals(listOf(MediaCacheCall(listOf(audio), wifiOnly = false)), media.calls)
    }

    @Test
    fun 视频只在WiFi预取下一单元时整段下载() = runTest {
        val video = MediaAsset("https://cdn.test/u.mp4", MediaAsset.Kind.VIDEO)
        val audio = MediaAsset("https://cdn.test/u.mp3", MediaAsset.Kind.AUDIO)
        val source = FakeSource(unit = listOf(video, audio))
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this, autoDownloadNextUnit = { true })

        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()

        assertEquals(listOf(MediaCacheCall(listOf(video, audio), wifiOnly = true)), media.calls)
    }

    @Test
    fun 取地址失败后下次完成课时还能重试() = runTest {
        val source = FakeSource(unit = listOf(MediaAsset("https://cdn.test/u.png", MediaAsset.Kind.IMAGE)), failTimes = 1)
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(source, media, this, autoDownloadNextUnit = { true })

        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()
        assertTrue(media.calls.isEmpty())

        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()
        assertEquals(listOf(MediaCacheCall(source.unit, true)), media.calls)
    }

    @Test
    fun `P1-11 仅WiFi下载打开时打开课时的预取也要求WiFi`() = runTest {
        val lesson = listOf(
            MediaAsset("https://cdn.test/a.png", MediaAsset.Kind.IMAGE),
            MediaAsset("https://cdn.test/b.mp3", MediaAsset.Kind.AUDIO),
            MediaAsset("https://cdn.test/v.mp4", MediaAsset.Kind.VIDEO),
        )
        val source = FakeSource(lesson = lesson)
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(
            source,
            media,
            this,
            autoDownloadNextUnit = { true },
            wifiOnlyDownload = { true },
        )

        prefetch.onLessonOpened("ls_1")
        advanceUntilIdle()

        // 打开课时仍只预取图片 / 音频（视频不因设置打开而整段下载），只是网络要求变成 Wi-Fi。
        assertEquals(listOf(MediaCacheCall(lesson.filterNot { it.kind == MediaAsset.Kind.VIDEO }, true)), media.calls)
    }

    @Test
    fun `P1-11 仅WiFi下载关闭时打开课时按现状传false`() = runTest {
        val lesson = listOf(MediaAsset("https://cdn.test/a.png", MediaAsset.Kind.IMAGE))
        val source = FakeSource(lesson = lesson)
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(
            source,
            media,
            this,
            autoDownloadNextUnit = { true },
            wifiOnlyDownload = { false },
        )

        prefetch.onLessonOpened("ls_1")
        advanceUntilIdle()

        assertEquals(listOf(MediaCacheCall(lesson, false)), media.calls)
    }

    @Test
    fun `P1-11 仅WiFi下载打开时下一单元预取仍按WiFi`() = runTest {
        val unit = listOf(MediaAsset("https://cdn.test/u.mp3", MediaAsset.Kind.AUDIO))
        val source = FakeSource(unit = unit)
        val media = RecordingMedia()
        val prefetch = MediaPrefetch(
            source,
            media,
            this,
            autoDownloadNextUnit = { true },
            wifiOnlyDownload = { true },
        )

        prefetch.onLessonCompleted("ls_1")
        advanceUntilIdle()

        assertEquals(listOf(MediaCacheCall(unit, true)), media.calls)
    }

    private class FakeSource(
        val lesson: List<MediaAsset> = emptyList(),
        val unit: List<MediaAsset> = emptyList(),
        private var failTimes: Int = 0,
    ) : LessonMediaSource {
        var lessonCalls = 0
        var unitCalls = 0

        override suspend fun lessonMedia(lessonId: String): List<MediaAsset> {
            lessonCalls++
            return lesson
        }

        override suspend fun nextUnitMedia(lessonId: String): List<MediaAsset> {
            unitCalls++
            if (failTimes > 0) {
                failTimes--
                error("offline")
            }
            return unit
        }
    }

    private data class MediaCacheCall(val assets: List<MediaAsset>, val wifiOnly: Boolean)

    private class RecordingMedia : MediaCache {
        val calls = mutableListOf<MediaCacheCall>()

        override suspend fun prefetch(urls: List<String>, wifiOnly: Boolean): Int = 0

        override suspend fun prefetchAssets(assets: List<MediaAsset>, wifiOnly: Boolean): Int {
            calls += MediaCacheCall(assets, wifiOnly)
            return assets.size
        }
    }
}
