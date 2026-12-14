package com.echinese.app.platform

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import com.echinese.core.designsystem.slot.VideoEngine
import com.echinese.core.designsystem.slot.VideoSession
import com.echinese.core.designsystem.slot.VideoSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Android 视频引擎（MD-2 ①）：创建 / 释放基于 ExoPlayer 的 session，提供 media3-ui-compose 的画面，
 * 并负责「同一时间只有一个 session 在播」与开头几秒的预取。
 *
 * [pauseAll] / [release] 不是 [VideoEngine] 契约的一部分：MainActivity.onStop 调 [pauseAll]；
 * 引擎是进程级单例，[release] 只在进程结束 / 测试时调用，Activity 重建不释放。
 */
class AndroidVideoEngine(context: Context, private val media: MediaInfra) : VideoEngine {
    private val appContext = context.applicationContext
    private val sessions = mutableSetOf<AndroidVideoSession>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var released = false

    override fun create(): VideoSession {
        val session = AndroidVideoSession(
            context = appContext,
            media = media,
            onStartedPlaying = ::pauseOthers,
            onReleased = ::forget,
        )
        synchronized(sessions) { sessions += session }
        return session
    }

    @Composable
    override fun Surface(session: VideoSession, modifier: Modifier) {
        val impl = session as? AndroidVideoSession ?: return
        // SURFACE_TYPE_SURFACE_VIEW：硬件解码的帧直接上屏，不在主线程做纹理拷贝。
        PlayerSurface(impl.player, modifier, SURFACE_TYPE_SURFACE_VIEW)
    }

    /** 提前缓存 mp4 开头几秒（HLS 的整段预取走 AndroidMediaCache 的 DownloadHelper，不在这里重复）。 */
    override fun preload(source: VideoSource) {
        if (released) return
        if (MediaCacheRules.isHls(source.url)) return
        scope.launch { preloadOpening(source.url) }
    }

    /** Activity onStop：切后台暂停所有 session。 */
    fun pauseAll() {
        val copy = synchronized(sessions) { sessions.toList() }
        copy.forEach { it.pauseIfNeeded() }
    }

    /** 进程结束 / 测试：释放所有 session 与预取协程。 */
    fun release() {
        if (released) return
        released = true
        scope.cancel()
        val copy = synchronized(sessions) { sessions.toList() }
        copy.forEach { it.release() }
        synchronized(sessions) { sessions.clear() }
    }

    private fun pauseOthers(playing: AndroidVideoSession) {
        val copy = synchronized(sessions) { sessions.toList() }
        copy.forEach { session -> if (session !== playing) session.pauseIfNeeded() }
    }

    private fun forget(session: AndroidVideoSession) {
        synchronized(sessions) { sessions -= session }
    }

    /**
     * CacheWriter 把开头 [PRELOAD_BYTES] 写进 SimpleCache（缓存键与播放时一致）。
     * 3 秒是体验目标：按约 2 Mbps 估算一个字节预算；缓存多了不影响正确性，只是占用缓存额度。
     */
    private fun preloadOpening(url: String) {
        val key = MediaCacheRules.cacheKey(url) ?: return
        if (isFullyCached(key)) return
        val dataSource = media.dataSourceFactory.createDataSourceForDownloading()
        try {
            val spec = DataSpec.Builder()
                .setUri(url)
                .setKey(key)
                .setPosition(0L)
                .setLength(PRELOAD_BYTES)
                .build()
            CacheWriter(dataSource, spec, null, null).cache()
        } catch (_: Exception) {
            // 预取失败只影响首帧速度，不影响播放。
        } finally {
            runCatching { dataSource.close() }
        }
    }

    private fun isFullyCached(key: String): Boolean {
        val length = ContentMetadata.getContentLength(media.cache.getContentMetadata(key))
        return length > 0L && media.cache.isCached(key, 0L, length)
    }

    private companion object {
        /** 约 3 秒（按 2 Mbps 估算）；mp4 的 moov 在文件开头时首帧可以立刻出。 */
        const val PRELOAD_BYTES = 768L * 1024L
    }
}
