package com.echinese.app.platform

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/**
 * 音视频基础设施（docs/sop/26 ①）：一个 OkHttpClient + 一个 Media3 SimpleCache + CacheDataSource.Factory。
 *
 * - 播放（[AndroidAudioPlayer]）和离线预取（[AndroidMediaCache]）共用同一个 [cache]：播放时边播边存，
 *   预取写进同一份缓存，缓存过的音频 / 视频断网也能播；
 * - [dataSourceFactory] 的上游统一走 OkHttp（与 Ktor 的引擎一致，证书配置一致），
 *   缓存键用 [MediaCacheRules.cacheKey] 归一化，播放和预取算出来的键一致；
 * - 进程内只有一个实例，随 Application / MainActivity 创建一次（[com.echinese.app.EchineseApp.onCreate]）。
 */
class MediaInfra private constructor(context: Context) {
    private val appContext: Context = context.applicationContext

    /** 受保护考试媒体鉴权提供者（仅按需给匹配后端 `/v1/exam/attempts/` 的请求加 Authorization 头）。 */
    @Volatile
    var authHeaderProvider: ((String) -> String?)? = null

    /** 音视频网络统一走这一个客户端（连接 / 读超时 15 秒）。 */
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request()
            val auth = if (request.header("Authorization") == null) {
                authHeaderProvider?.invoke(request.url.toString())
            } else {
                null
            }
            val next = if (auth != null) {
                request.newBuilder().header("Authorization", auth).build()
            } else {
                request
            }
            chain.proceed(next)
        }
        .build()

    /** SimpleCache 与 HLS 下载索引共用的数据库（MD-2 ⑤b 的 DownloadManager 也要它）。 */
    val databaseProvider: StandaloneDatabaseProvider = StandaloneDatabaseProvider(appContext)

    /** 音频 / 视频共用的磁盘缓存：500MB，最近最少使用淘汰。 */
    val cache: SimpleCache = SimpleCache(
        File(appContext.cacheDir, CACHE_DIRECTORY),
        LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
        databaseProvider,
    )

    /** 播放器与预取共用的数据源：上游 OkHttp，缓存出错时忽略缓存继续播放。 */
    val dataSourceFactory: CacheDataSource.Factory = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(OkHttpDataSource.Factory(okHttpClient))
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        .setCacheKeyFactory { dataSpec ->
            dataSpec.key ?: MediaCacheRules.cacheKey(dataSpec.uri.toString()) ?: dataSpec.uri.toString()
        }

    init {
        // 旧版预取把音频 / 视频用 HttpURLConnection 下到 cacheDir/media（CT-8）：现在统一进 SimpleCache，
        // 启动时把旧目录删掉，避免缓存占两份空间。目录可能很大，放后台线程，不阻塞首帧。
        Thread(
            {
                runCatching { File(appContext.cacheDir, LEGACY_CACHE_DIRECTORY).deleteRecursively() }
            },
            LEGACY_CLEANUP_THREAD,
        ).start()
    }

    companion object {
        /** 当前进程的唯一实例；[get] 可以在 Application / Activity 里重复调用。 */
        @Volatile
        private var instance: MediaInfra? = null

        fun get(context: Context): MediaInfra {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: MediaInfra(context).also { instance = it }
            }
        }

        private const val TIMEOUT_SECONDS = 15L
        private const val MAX_CACHE_BYTES = 500L * 1024 * 1024
        private const val CACHE_DIRECTORY = "media3"
        private const val LEGACY_CACHE_DIRECTORY = "media"
        private const val LEGACY_CLEANUP_THREAD = "echinese-legacy-media-cleanup"
    }
}
