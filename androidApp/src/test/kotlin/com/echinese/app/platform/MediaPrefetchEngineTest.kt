package com.echinese.app.platform

import com.echinese.core.platform.api.MediaAsset
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/** MD-1 ④：预取并发上限（≤ 3）与单个媒体失败不影响同批其他媒体。 */
class MediaPrefetchEngineTest {

    @Test
    fun 同时最多三个预取任务() = runBlocking {
        val inFlight = AtomicInteger()
        val peak = AtomicInteger()
        val engine = MediaPrefetchEngine(maxConcurrent = MediaCacheRules.MAX_CONCURRENT) {
            val current = inFlight.incrementAndGet()
            peak.updateAndGet { it.coerceAtLeast(current) }
            delay(20)
            inFlight.decrementAndGet()
            true
        }

        val succeeded = engine.prefetch(targets(9))

        assertEquals(9, succeeded)
        assertTrue(peak.get() <= MediaCacheRules.MAX_CONCURRENT, "峰值并发 ${peak.get()} 超过 3")
        assertTrue(peak.get() > 1, "预取应该并行，峰值并发只有 ${peak.get()}")
    }

    @Test
    fun 单个媒体失败不影响其他媒体() = runBlocking {
        val engine = MediaPrefetchEngine(maxConcurrent = 3) { asset ->
            if (asset.url.endsWith("bad.mp3")) error("network failed") else true
        }

        val succeeded = engine.prefetch(
            listOf(asset("ok-1.mp3"), asset("bad.mp3"), asset("ok-2.mp3")),
        )

        assertEquals(2, succeeded)
    }

    @Test
    fun 空列表不启动下载任务() = runBlocking {
        val called = AtomicBoolean(false)
        val engine = MediaPrefetchEngine(maxConcurrent = 3) {
            called.set(true)
            true
        }

        assertEquals(0, engine.prefetch(emptyList()))
        assertTrue(!called.get())
    }

    private fun targets(count: Int): List<MediaAsset> = List(count) { asset("audio-$it.mp3") }

    private fun asset(name: String): MediaAsset = MediaAsset("https://cdn.test/$name", MediaAsset.Kind.AUDIO)
}
