package com.echinese.app.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.platform.api.MediaCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android 媒体离线（docs/sop/24 第 3.5 节 / CT-8，sop/26 ③）：
 * - 图片：交给与界面同一个 Coil 单例 [SingletonImageLoader]，命中同一份磁盘缓存；
 * - 音频 / 视频：用 Media3 [CacheWriter] 写进 [MediaInfra] 的 SimpleCache（与播放共用的 500MB LRU 缓存），
 *   预取过的媒体断网也能播；
 * - 同时最多 [MediaCacheRules.MAX_CONCURRENT] 个下载；
 * - `wifiOnly` 时只在非计费网络（Wi-Fi / 以太网）下载；
 * - 单个媒体失败只跳过，不抛异常（预取不能影响学习）；
 * - 旧版 `cacheDir/media` 目录由 [MediaInfra] 启动时清理。
 */
class AndroidMediaCache(context: Context, private val media: MediaInfra) : MediaCache {
    private val appContext = context.applicationContext
    private val connectivity = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val prefetcher = MediaPrefetchEngine { asset -> fetch(asset) }
    private val hlsDownloader = HlsVideoDownloader(appContext, media)

    override suspend fun prefetch(urls: List<String>, wifiOnly: Boolean): Int =
        prefetchAssets(urls.map { MediaAsset(it, MediaCacheRules.kindForUrl(it)) }, wifiOnly)

    override suspend fun prefetchAssets(assets: List<MediaAsset>, wifiOnly: Boolean): Int {
        if (assets.isEmpty()) return 0
        val targets = MediaCacheRules.prefetchPlan(assets, wifiOnly, unmetered = onUnmeteredNetwork())
        return prefetcher.prefetch(targets)
    }

    /** 已缓存的音频 / 视频个数（图片在 Coil 磁盘缓存里，不按 SimpleCache 的键统计）。 */
    override suspend fun cachedCount(urls: List<String>): Int = withContext(Dispatchers.IO) {
        urls.mapNotNull { MediaCacheRules.cacheKey(it) }.distinct().count { key -> isFullyCached(key) }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            media.cache.keys.toList().forEach { key -> runCatching { media.cache.removeResource(key) } }
            runCatching { SingletonImageLoader.get(appContext).diskCache?.clear() }
        }
    }

    private suspend fun fetch(asset: MediaAsset): Boolean = when (asset.kind) {
        // mp4 用 CacheWriter 只缓存开头一段 + 播放时边播边存；整段预取用 CacheWriter 读到 EOF。
        MediaAsset.Kind.AUDIO -> cacheMedia(asset.url)
        // HLS 的分片地址在清单里，CacheWriter 只能缓存清单本身：整段预取交给 DownloadHelper（MD-2 ⑤b）。
        MediaAsset.Kind.VIDEO -> if (MediaCacheRules.isHls(asset.url)) hlsDownloader.download(asset.url) else cacheMedia(asset.url)
        else -> prefetchImage(asset.url)
    }

    /**
     * 音频 / 视频预取：CacheWriter 通过同一个 CacheDataSource 读完整段并写进 SimpleCache，
     * 缓存键与播放一致（[MediaCacheRules.cacheKey]），所以播放时能直接命中。
     */
    private fun cacheMedia(url: String): Boolean {
        val key = MediaCacheRules.cacheKey(url) ?: return false
        if (isFullyCached(key)) return true
        val dataSource = media.dataSourceFactory.createDataSourceForDownloading()
        return try {
            val dataSpec = DataSpec.Builder().setUri(url).build()
            CacheWriter(dataSource, dataSpec, null, null).cache()
            true
        } catch (_: Exception) {
            // 单个媒体失败只跳过；断网、404、超时都走这里。
            false
        } finally {
            runCatching { dataSource.close() }
        }
    }

    /** 整段都缓存了才算（缓存元数据里记了 Content-Length；还没读完的不算）。 */
    private fun isFullyCached(key: String): Boolean {
        val cache = media.cache
        val length = ContentMetadata.getContentLength(cache.getContentMetadata(key))
        return length > 0L && cache.isCached(key, 0L, length)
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

    /** 计费网络判断：拿不到网络信息时按计费处理（宁可不预取，也不偷偷用移动数据）。 */
    private fun onUnmeteredNetwork(): Boolean {
        val manager = connectivity ?: return false
        val network = runCatching { manager.activeNetwork }.getOrNull() ?: return false
        val capabilities = runCatching { manager.getNetworkCapabilities(network) }.getOrNull() ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
}
