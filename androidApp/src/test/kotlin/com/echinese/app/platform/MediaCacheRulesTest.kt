package com.echinese.app.platform

import com.echinese.core.platform.api.MediaAsset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * MD-1 ④ / CT-8：媒体缓存的纯逻辑（不碰 Android / Media3、不联网）：
 * 缓存键（播放和预取共用）、扩展名猜类型、wifiOnly 判断、预取地址去重。
 */
class MediaCacheRulesTest {

    @Test
    fun 缓存键去掉首尾空白并统一方案大小写() {
        assertEquals("https://cdn.test/a.mp3", MediaCacheRules.cacheKey("  https://cdn.test/a.mp3  "))
        assertEquals("https://cdn.test/a.mp3", MediaCacheRules.cacheKey("HTTPS://cdn.test/a.mp3"))
        assertEquals("http://cdn.test/a.mp3", MediaCacheRules.cacheKey("HTTP://cdn.test/a.mp3"))
    }

    @Test
    fun 缓存键保留查询串且不同地址不同键() {
        assertEquals("https://cdn.test/a.mp3?token=abc", MediaCacheRules.cacheKey("https://cdn.test/a.mp3?token=abc"))
        assertTrue(
            MediaCacheRules.cacheKey("https://cdn.test/a.mp3?token=abc") !=
                MediaCacheRules.cacheKey("https://cdn.test/a.mp3?token=def"),
        )
    }

    @Test
    fun 非网络地址不进媒体缓存() {
        assertNull(MediaCacheRules.cacheKey("tts:你好，欢迎学习中文"))
        assertNull(MediaCacheRules.cacheKey("media/pinyin/ma3.m4a"))
        assertNull(MediaCacheRules.cacheKey("file:///data/user/0/app/cache/a.m4a"))
        assertNull(MediaCacheRules.cacheKey("   "))
    }

    @Test
    fun 按扩展名猜类型() {
        assertEquals(MediaAsset.Kind.IMAGE, MediaCacheRules.kindForUrl("https://cdn.test/a.jpeg"))
        assertEquals(MediaAsset.Kind.AUDIO, MediaCacheRules.kindForUrl("https://cdn.test/a.mp3"))
        assertEquals(MediaAsset.Kind.VIDEO, MediaCacheRules.kindForUrl("https://cdn.test/a.mp4"))
        // 后端 `…/media/media_<uuid>` 没有扩展名：旧 prefetch 走图片兜底。
        assertEquals(MediaAsset.Kind.IMAGE, MediaCacheRules.kindForUrl("https://cdn.test/media/media_06c99b23"))
    }

    @Test
    fun 扩展名忽略大小写和查询串() {
        assertEquals("png", MediaCacheRules.extensionOf("https://cdn.test/a.PNG?token=1"))
        assertEquals("webp", MediaCacheRules.extensionOf("https://cdn.test/a.webp#x"))
        assertNull(MediaCacheRules.extensionOf("https://cdn.test/a.html"))
        assertNull(MediaCacheRules.extensionOf("https://cdn.test/media/media_06c99b23"))
    }

    @Test
    fun wifiOnly时计费网络不预取() {
        val assets = listOf(MediaAsset("https://cdn.test/a.mp3", MediaAsset.Kind.AUDIO))

        assertTrue(MediaCacheRules.prefetchPlan(assets, wifiOnly = true, unmetered = false).isEmpty())
        assertEquals(1, MediaCacheRules.prefetchPlan(assets, wifiOnly = true, unmetered = true).size)
        // 不限制 Wi-Fi 时（打开课时预取本课）移动网络也预取。
        assertEquals(1, MediaCacheRules.prefetchPlan(assets, wifiOnly = false, unmetered = false).size)
    }

    @Test
    fun 预取计划去重过滤非网络地址并统一类型() {
        val assets = listOf(
            MediaAsset(" https://cdn.test/a.mp3 ", MediaAsset.Kind.AUDIO),
            MediaAsset("HTTPS://cdn.test/a.mp3", MediaAsset.Kind.AUDIO),
            MediaAsset("tts:你好", MediaAsset.Kind.AUDIO),
            MediaAsset("media/local.m4a", MediaAsset.Kind.AUDIO),
            MediaAsset("https://cdn.test/media/media_06c99b23", MediaAsset.Kind.VIDEO),
            MediaAsset("https://cdn.test/cover", MediaAsset.Kind.IMAGE),
        )

        val plan = MediaCacheRules.prefetchPlan(assets, wifiOnly = false, unmetered = false)

        assertEquals(
            listOf(
                "https://cdn.test/a.mp3",
                "https://cdn.test/media/media_06c99b23",
                "https://cdn.test/cover",
            ),
            plan.map { it.url },
        )
        assertEquals(
            listOf(MediaAsset.Kind.AUDIO, MediaAsset.Kind.VIDEO, MediaAsset.Kind.IMAGE),
            plan.map { it.kind },
        )
    }

    @Test
    fun HLS清单按视频类型并识别为HLS() {
        assertEquals(MediaAsset.Kind.VIDEO, MediaCacheRules.kindForUrl("https://cdn.test/hls/lesson.m3u8"))
        assertEquals("m3u8", MediaCacheRules.extensionOf("https://cdn.test/hls/lesson.m3u8?token=1"))
        assertTrue(MediaCacheRules.isHls("https://cdn.test/hls/lesson.m3u8"))
        assertTrue(MediaCacheRules.isHls("HTTPS://CDN.TEST/HLS/LESSON.M3U8"))
        assertTrue(!MediaCacheRules.isHls("https://cdn.test/lesson.mp4"))
        assertTrue(MediaCacheRules.isLocal("asset:///video-demo/video.mp4"))
        assertTrue(MediaCacheRules.isLocal("file:///data/user/0/x.mp4"))
        assertTrue(!MediaCacheRules.isLocal("https://cdn.test/lesson.mp4"))
    }

    @Test
    fun 不认识的媒体类型按图片处理() {
        assertEquals(MediaAsset.Kind.IMAGE, MediaCacheRules.normalizedKind("hologram"))
        assertEquals(MediaAsset.Kind.AUDIO, MediaCacheRules.normalizedKind(MediaAsset.Kind.AUDIO))
        assertEquals(MediaAsset.Kind.VIDEO, MediaCacheRules.normalizedKind(MediaAsset.Kind.VIDEO))
    }
}
