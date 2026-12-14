package com.echinese.app.platform

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadHelper
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import java.io.IOException
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * HLS 整段离线（MD-2 ⑤b / MD-1 评审 C1）。
 *
 * CacheWriter 只能缓存 .m3u8 清单本身（分片是另外的地址），所以 HLS 用 Media3 的
 * [DownloadHelper] + [DownloadManager] 下载所有分片，写进播放器同一个 SimpleCache：
 * - 自定义缓存的 key 与播放时 CacheDataSource 的 key 一致（[MediaCacheRules.cacheKey]），断网直接命中；
 * - 只选最低码率轨道（`setForceLowestBitrate`），离线包体最小；
 * - 下载记录留在 DownloadIndex 里，重复预取看到 COMPLETED 直接返回；
 * - 只在 [Dispatchers.Main] 上调 DownloadManager / DownloadHelper（Media3 要求应用 looper 线程），
 *   等待期间挂起不阻塞主线程。
 */
internal class HlsVideoDownloader(context: Context, private val media: MediaInfra) {
    private val appContext = context.applicationContext

    suspend fun download(url: String): Boolean = lock.withLock {
        val key = MediaCacheRules.cacheKey(url) ?: return@withLock false
        // 多个 DownloadManager 同时写同一个 SimpleCache / DownloadIndex 会互相干扰；
        // HLS 下载在进程内串行执行（mp4 / 音频的 CacheWriter 不受影响）。
        withContext(Dispatchers.Main) {
            val id = downloadId(key)
            val executor = Executors.newSingleThreadExecutor()
            val manager = DownloadManager(
                appContext,
                media.databaseProvider,
                media.cache,
                media.dataSourceFactory,
                executor,
            )
            try {
                val existing = runCatching { manager.downloadIndex.getDownload(id) }.getOrNull()
                if (existing?.state == Download.STATE_COMPLETED) return@withContext true
                if (existing == null || existing.state == Download.STATE_FAILED) {
                    if (existing != null) manager.removeDownload(id)
                    val request = buildRequest(url, id, key) ?: return@withContext false
                    manager.addDownload(request)
                }
                awaitDownload(manager, id)
            } catch (error: Exception) {
                // P2：协程取消（离开页面 / 进程回收）必须原样抛出，不能当成普通下载失败吞掉。
                if (isDownloadCancellation(error)) throw error
                // 单个视频失败只跳过；断网、清单坏、超时都走这里。
                false
            } finally {
                runCatching { manager.release() }
                executor.shutdown()
            }
        }
    }

    private suspend fun buildRequest(url: String, id: String, key: String): DownloadRequest? {
        val helper = DownloadHelper.forMediaItem(appContext, MediaItem.fromUri(url), media.dataSourceFactory)
        try {
            suspendCancellableCoroutine { continuation ->
                helper.prepare(
                    object : DownloadHelper.Callback {
                        override fun onPrepared(helper: DownloadHelper, preferExtensionRenderer: Boolean) {
                            if (continuation.isActive) continuation.resume(Unit)
                        }

                        override fun onPrepareError(helper: DownloadHelper, e: IOException) {
                            if (continuation.isActive) continuation.resumeWithException(e)
                        }
                    },
                )
            }
            // 后端转码成多码率 HLS 后，离线包只留最低码率。
            val lowest = DefaultTrackSelector.Parameters.getDefaults(appContext)
                .buildUpon()
                .setForceLowestBitrate(true)
                .build()
            helper.getMappedTrackInfo(0)?.let { mapped ->
                for (renderer in 0 until mapped.rendererCount) {
                    helper.replaceTrackSelections(renderer, lowest)
                }
            }
            val prepared = helper.getDownloadRequest(id, null)
            return DownloadRequest.Builder(id, prepared.uri)
                .setMimeType(prepared.mimeType)
                .setStreamKeys(prepared.streamKeys)
                .setCustomCacheKey(key)
                .build()
        } finally {
            helper.release()
        }
    }

    private suspend fun awaitDownload(manager: DownloadManager, id: String): Boolean {
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
        while (true) {
            val download = runCatching { manager.downloadIndex.getDownload(id) }.getOrNull()
            when (download?.state) {
                Download.STATE_COMPLETED -> return true
                Download.STATE_FAILED, null -> return false
                Download.STATE_QUEUED, Download.STATE_DOWNLOADING, Download.STATE_RESTARTING -> Unit
                else -> return false
            }
            if (SystemClock.elapsedRealtime() >= deadline) {
                manager.removeDownload(id)
                return false
            }
            delay(POLL_MS)
        }
    }

    /** 稳定的下载 id：同一个视频重复预取不会生成两条记录。 */
    private fun downloadId(key: String): String = "hls-" + key.hashCode().toUInt().toString(16)

    private companion object {
        /** 同一时间只跑一个 HLS 下载（Media3 的 DownloadManager 按进程单例设计）。 */
        val lock = Mutex()
        const val TIMEOUT_MS = 10L * 60L * 1_000L
        const val POLL_MS = 500L
    }
}

/** 下载异常分类（P2）：协程取消重新抛出，其它异常按「这次没下载成功」处理。 */
internal fun isDownloadCancellation(error: Exception): Boolean = error is CancellationException
