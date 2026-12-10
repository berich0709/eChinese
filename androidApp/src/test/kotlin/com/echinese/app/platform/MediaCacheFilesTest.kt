package com.echinese.app.platform

import com.echinese.core.platform.api.MediaAsset
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * CT-8 ③：AndroidMediaCache 的纯逻辑（不碰 Android API、不联网）：
 * 文件名（sha256 + 扩展名 / 默认后缀）、已存在跳过、超过 300MB 时删最旧的。
 */
class MediaCacheFilesTest {

    private val dir = File(System.getProperty("java.io.tmpdir"), "echinese-media-cache-${System.nanoTime()}")

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    @Test
    fun 文件名是url的sha256加扩展名() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            MediaCacheFiles.sha256("abc"),
        )
        val url = "https://cdn.test/v1/delivery/media/media_a.m4a"
        assertEquals("${MediaCacheFiles.sha256(url)}.m4a", MediaCacheFiles.fileName(url, MediaAsset.Kind.AUDIO))
    }

    @Test
    fun 扩展名忽略大小写和查询串() {
        assertEquals("png", MediaCacheFiles.extensionOf("https://cdn.test/a.PNG?token=1"))
        assertEquals("webp", MediaCacheFiles.extensionOf("https://cdn.test/a.webp#x"))
        assertEquals(null, MediaCacheFiles.extensionOf("https://cdn.test/a.html"))
        assertEquals(null, MediaCacheFiles.extensionOf("https://cdn.test/media/media_06c99b23"))
    }

    @Test
    fun 没有扩展名时按类型给默认后缀() {
        val url = "https://cdn.test/media/media_06c99b23"
        assertEquals("audio", MediaCacheFiles.fileName(url, MediaAsset.Kind.AUDIO).substringAfterLast('.'))
        assertEquals("video", MediaCacheFiles.fileName(url, MediaAsset.Kind.VIDEO).substringAfterLast('.'))
        assertEquals("img", MediaCacheFiles.fileName(url, MediaAsset.Kind.IMAGE).substringAfterLast('.'))
    }

    @Test
    fun 按扩展名猜类型() {
        assertEquals(MediaAsset.Kind.IMAGE, MediaCacheFiles.kindForUrl("https://cdn.test/a.jpeg"))
        assertEquals(MediaAsset.Kind.AUDIO, MediaCacheFiles.kindForUrl("https://cdn.test/a.mp3"))
        assertEquals(MediaAsset.Kind.VIDEO, MediaCacheFiles.kindForUrl("https://cdn.test/a.mp4"))
        // 后端 `…/media/media_<uuid>` 没有扩展名：旧 prefetch 走图片兜底。
        assertEquals(MediaAsset.Kind.IMAGE, MediaCacheFiles.kindForUrl("https://cdn.test/media/media_06c99b23"))
    }

    @Test
    fun 已存在且非空才跳过() {
        dir.mkdirs()
        val url = "https://cdn.test/media/a.mp3"
        val file = MediaCacheFiles.cachedFile(dir, url, MediaAsset.Kind.AUDIO)
        assertFalse(MediaCacheFiles.isCached(file))

        file.writeBytes(ByteArray(0))
        assertFalse(MediaCacheFiles.isCached(file))

        file.writeBytes(ByteArray(12))
        assertTrue(MediaCacheFiles.isCached(file))
        assertEquals(file, MediaCacheFiles.cachedFile(dir, url, MediaAsset.Kind.AUDIO))
    }

    @Test
    fun 超过上限时从最旧的开始删() {
        dir.mkdirs()
        val old = cacheFile("old.mp3", size = 60, modifiedAt = 1_000)
        val middle = cacheFile("middle.mp3", size = 60, modifiedAt = 2_000)
        val newest = cacheFile("newest.mp3", size = 60, modifiedAt = 3_000)

        assertEquals(listOf(old), MediaCacheFiles.evictionCandidates(listOf(newest, old, middle), maxBytes = 120))
        assertEquals(
            listOf(old, middle),
            MediaCacheFiles.evictionCandidates(listOf(newest, old, middle), maxBytes = 100),
        )
    }

    @Test
    fun 上限内不删且忽略下载中的part文件() {
        dir.mkdirs()
        cacheFile("a.mp3", size = 50, modifiedAt = 1_000)
        cacheFile("b.mp3", size = 50, modifiedAt = 2_000)
        File(dir, "c.mp3.part").writeBytes(ByteArray(50))

        val completed = MediaCacheFiles.completedFiles(dir)
        assertEquals(2, completed.size)
        assertTrue(MediaCacheFiles.evictionCandidates(completed, maxBytes = 100).isEmpty())
    }

    private fun cacheFile(name: String, size: Int, modifiedAt: Long): File {
        val file = File(dir, name)
        file.writeBytes(ByteArray(size))
        file.setLastModified(modifiedAt)
        return file
    }
}
