package com.echinese.app.platform

import com.echinese.core.platform.api.MediaAsset

/**
 * 媒体缓存的纯规则（不依赖 Android / Media3，可在 `androidApp/src/test` 的 JVM 单测里直接跑）。
 *
 * 音频 / 视频的缓存键是去掉首尾空白、方案小写的 URL：播放（CacheDataSource）和离线预取（CacheWriter）
 * 用同一个函数算键，播放时边播边存的内容离线才能命中（docs/sop/26 ①③）。
 */
internal object MediaCacheRules {
    /** 同时下载的媒体数上限（沿用 CT-8）。 */
    const val MAX_CONCURRENT = 3

    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "avif", "heic")
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "ogg", "oga", "opus", "flac", "amr")
    // m3u8 是 HLS 清单：整段预取走 DownloadHelper（MD-2 ⑤b），不是 CacheWriter。
    private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv", "mov", "m4v", "3gp", "m3u8")

    /** 只接受能交给 OkHttp 的绝对 http(s) 地址；其他（tts:、相对路径、file:）不进媒体缓存。 */
    fun cacheKey(url: String): String? {
        val trimmed = url.trim()
        if (!trimmed.startsWith(HTTP, ignoreCase = true) && !trimmed.startsWith(HTTPS, ignoreCase = true)) {
            return null
        }
        val separator = trimmed.indexOf(SCHEME_SEPARATOR)
        val scheme = trimmed.substring(0, separator).lowercase()
        return scheme + trimmed.substring(separator)
    }

    /** 按扩展名猜类型（旧 [com.echinese.core.platform.api.MediaCache.prefetch] 用）；判断不了时按图片。 */
    fun kindForUrl(url: String): String {
        val extension = extensionOf(url) ?: return MediaAsset.Kind.IMAGE
        return when {
            extension in AUDIO_EXTENSIONS -> MediaAsset.Kind.AUDIO
            extension in VIDEO_EXTENSIONS -> MediaAsset.Kind.VIDEO
            else -> MediaAsset.Kind.IMAGE
        }
    }

    /** HLS（.m3u8）需要按清单下载所有分片，CacheWriter 只能缓存清单本身。 */
    fun isHls(url: String): Boolean = extensionOf(url) == "m3u8"

    /** 安装包 / 本机文件（asset:/// file:// content://）：不走 OkHttp，也不进媒体缓存（视频 Demo 用）。 */
    fun isLocal(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return LOCAL_SCHEMES.any { trimmed.startsWith(it) } || trimmed.startsWith("/")
    }

    /** 不认识的类型降级为图片（预取不能因为后端给了新类型就失败）。 */
    fun normalizedKind(kind: String): String = when (kind) {
        MediaAsset.Kind.AUDIO, MediaAsset.Kind.VIDEO -> kind
        else -> MediaAsset.Kind.IMAGE
    }

    /** URL 路径上的媒体扩展名（小写、不带点）；没有或不是已知媒体后缀时返回 null。 */
    fun extensionOf(url: String): String? {
        val path = url.substringBefore('#').substringBefore('?').substringAfterLast('/')
        val dot = path.lastIndexOf('.')
        if (dot <= 0 || dot == path.length - 1) return null
        val extension = path.substring(dot + 1).lowercase()
        return extension.takeIf { it in IMAGE_EXTENSIONS || it in AUDIO_EXTENSIONS || it in VIDEO_EXTENSIONS }
    }

    /**
     * 一次预取真正要下载的地址：去重、过滤非 http 地址、统一类型。
     * [wifiOnly] 时只在非计费网络跑；拿不到网络状态时调用方传 `unmetered = false`（按计费处理，宁可不下载）。
     */
    fun prefetchPlan(assets: List<MediaAsset>, wifiOnly: Boolean, unmetered: Boolean): List<MediaAsset> {
        if (wifiOnly && !unmetered) return emptyList()
        return assets.mapNotNull { asset ->
            val key = cacheKey(asset.url) ?: return@mapNotNull null
            MediaAsset(key, normalizedKind(asset.kind))
        }.distinctBy { it.url }
    }

    private val LOCAL_SCHEMES = listOf("asset:", "file:", "content:", "android.resource:")
    private const val HTTP = "http://"
    private const val HTTPS = "https://"
    private const val SCHEME_SEPARATOR = "://"
}
