package com.echinese.app.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.platform.api.MediaCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Android 媒体离线（docs/sop/24 第 3.5 节 / CT-8）：
 * - 图片：交给与界面同一个 Coil 单例 [SingletonImageLoader]，命中同一份磁盘缓存；
 * - 音频 / 视频：用 [HttpURLConnection] 下到 `cacheDir/media/<url 的 sha256>.<扩展名>`，先写 `.part` 再改名；
 * - 已存在的跳过；同时最多 [MediaCacheFiles.MAX_CONCURRENT] 个下载；
 * - `wifiOnly` 时只在非计费网络（Wi-Fi / 以太网）下载；
 * - 音频 / 视频目录总上限 300MB，超出按最后修改时间删最旧的；
 * - 单个媒体失败只跳过，不抛异常（预取不能影响学习）。
 */
class AndroidMediaCache(context: Context) : MediaCache {
    private val appContext = context.applicationContext
    private val mediaDir = File(appContext.cacheDir, MediaCacheFiles.DIRECTORY)
    private val connectivity = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val gate = Semaphore(MediaCacheFiles.MAX_CONCURRENT)
    private val trimLock = Any()

    /** 同一 URL 的下载串行化，避免两个预取任务同时写同一个 `.part`。按 URL 哈希分 16 个锁，够用且不建 Map。 */
    private val downloadLocks = Array(DOWNLOAD_LOCKS) { Any() }

    override suspend fun prefetch(urls: List<String>, wifiOnly: Boolean): Int =
        prefetchAssets(urls.map { MediaAsset(it, MediaCacheFiles.kindForUrl(it)) }, wifiOnly)

    override suspend fun prefetchAssets(assets: List<MediaAsset>, wifiOnly: Boolean): Int {
        if (assets.isEmpty()) return 0
        if (wifiOnly && !onUnmeteredNetwork()) return 0
        val wanted = assets
            .map { MediaAsset(it.url.trim(), normalizedKind(it.kind)) }
            .filter { it.url.startsWith(HTTP, ignoreCase = true) || it.url.startsWith(HTTPS, ignoreCase = true) }
            .distinctBy { it.url }
        if (wanted.isEmpty()) return 0
        return coroutineScope {
            wanted.map { asset ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        try {
                            fetch(asset)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // 单个媒体失败只跳过，不影响其它媒体和学习流程。
                            false
                        }
                    }
                }
            }.awaitAll().count { it }
        }
    }

    /** 已缓存的音频 / 视频个数（图片在 Coil 磁盘缓存里，不按文件路径统计）。 */
    override suspend fun cachedCount(urls: List<String>): Int = withContext(Dispatchers.IO) {
        urls.distinct().count { url ->
            val kind = MediaCacheFiles.kindForUrl(url)
            kind != MediaAsset.Kind.IMAGE &&
                MediaCacheFiles.isCached(MediaCacheFiles.cachedFile(mediaDir, url, kind))
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            mediaDir.listFiles()?.forEach { file -> runCatching { file.deleteRecursively() } }
            runCatching { SingletonImageLoader.get(appContext).diskCache?.clear() }
        }
    }

    private suspend fun fetch(asset: MediaAsset): Boolean = when (asset.kind) {
        MediaAsset.Kind.AUDIO, MediaAsset.Kind.VIDEO -> withContext(Dispatchers.IO) { download(asset) }
        else -> prefetchImage(asset.url)
    }

    /** 图片预热：走 Coil 的完整加载流程，成功后与界面共享同一份磁盘缓存。 */
    private suspend fun prefetchImage(url: String): Boolean {
        val request = ImageRequest.Builder(appContext)
            .data(url)
            // 预取只关心把原图写进磁盘缓存：按 1×1 解码，避免大图预取时占用内存（磁盘缓存键仍是 URL）。
            .size(1, 1)
            // 预取不占界面内存缓存，只把文件写进磁盘缓存。
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
        return try {
            SingletonImageLoader.get(appContext).execute(request) is SuccessResult
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /** 音频 / 视频落本地文件；同一个 URL 串行下载，下载完再按上限清理最旧的文件。 */
    private fun download(asset: MediaAsset): Boolean {
        val target = MediaCacheFiles.cachedFile(mediaDir, asset.url, asset.kind)
        if (MediaCacheFiles.isCached(target)) return true
        return synchronized(downloadLocks[lockIndex(asset.url)]) {
            // 等锁期间可能已被另一个任务下完。
            if (MediaCacheFiles.isCached(target)) return@synchronized true
            if (!mediaDir.isDirectory && !mediaDir.mkdirs()) return@synchronized false
            val part = MediaCacheFiles.partFile(target)
            part.delete()
            try {
                if (!copyToFile(asset.url, part)) {
                    part.delete()
                    return@synchronized false
                }
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.delete()
                    return@synchronized false
                }
                trimCache()
                true
            } catch (_: Exception) {
                part.delete()
                false
            }
        }
    }

    private fun copyToFile(url: String, part: File): Boolean {
        val connection = (URL(url).openConnection() as? HttpURLConnection) ?: return false
        return try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.requestMethod = "GET"
            if (connection.responseCode !in 200..299) return false
            connection.inputStream.use { input ->
                part.outputStream().use { output -> input.copyTo(output, BUFFER_BYTES) }
            }
            part.length() > 0L
        } finally {
            connection.disconnect()
        }
    }

    /** 总大小超过上限时删最旧的，直到回到上限内。 */
    private fun trimCache() {
        synchronized(trimLock) {
            val files = MediaCacheFiles.completedFiles(mediaDir)
            MediaCacheFiles.evictionCandidates(files).forEach { file -> runCatching { file.delete() } }
        }
    }

    /** 计费网络判断：拿不到网络信息时按计费处理（宁可不预取，也不偷偷用移动数据）。 */
    private fun onUnmeteredNetwork(): Boolean {
        val manager = connectivity ?: return false
        val network = runCatching { manager.activeNetwork }.getOrNull() ?: return false
        val capabilities = runCatching { manager.getNetworkCapabilities(network) }.getOrNull() ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun normalizedKind(kind: String): String = when (kind) {
        MediaAsset.Kind.AUDIO, MediaAsset.Kind.VIDEO -> kind
        else -> MediaAsset.Kind.IMAGE
    }

    private fun lockIndex(url: String): Int = (url.hashCode() and Int.MAX_VALUE) % downloadLocks.size

    private companion object {
        const val HTTP = "http://"
        const val HTTPS = "https://"
        const val DOWNLOAD_LOCKS = 16
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER_BYTES = 32 * 1024
    }
}
