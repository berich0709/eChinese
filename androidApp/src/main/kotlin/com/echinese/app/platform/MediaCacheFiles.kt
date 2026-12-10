package com.echinese.app.platform

import com.echinese.core.platform.api.MediaAsset
import java.io.File
import java.security.MessageDigest

/**
 * 媒体缓存的纯规则（不依赖 Android API，可在 `androidApp/src/test` 的 JVM 单测里直接跑）：
 * 文件名（url 的 sha256 + 扩展名）、按扩展名猜媒体类型、已存在判断、超出 300MB 时挑最旧的删。
 *
 * 后端媒体地址经常没有扩展名（`…/media/media_<uuid>`），这时按类型给一个稳定的默认后缀；
 * 音频 / 视频文件只按路径交给播放器，后缀不影响解码。
 */
internal object MediaCacheFiles {
    /** App 自己管理的音频 / 视频缓存目录（cacheDir 下）。 */
    const val DIRECTORY = "media"

    /** 音频 / 视频缓存总上限 300MB，超出后按最后修改时间删最旧的。 */
    const val MAX_CACHE_BYTES: Long = 300L * 1024 * 1024

    /** 同时下载的媒体数上限。 */
    const val MAX_CONCURRENT = 3

    /** 下载中的临时文件后缀：先写 .part，完整后再改名成正式文件。 */
    const val PART_SUFFIX = ".part"

    private const val DEFAULT_IMAGE_EXTENSION = "img"
    private const val DEFAULT_AUDIO_EXTENSION = "audio"
    private const val DEFAULT_VIDEO_EXTENSION = "video"

    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "avif", "heic")
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "ogg", "oga", "opus", "flac", "amr")
    private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv", "mov", "m4v", "3gp")

    /** URL 路径上的媒体扩展名（小写、不带点）；没有或不是已知媒体后缀时返回 null。 */
    fun extensionOf(url: String): String? {
        val path = url.substringBefore('#').substringBefore('?').substringAfterLast('/')
        val dot = path.lastIndexOf('.')
        if (dot <= 0 || dot == path.length - 1) return null
        val extension = path.substring(dot + 1).lowercase()
        return extension.takeIf { it in IMAGE_EXTENSIONS || it in AUDIO_EXTENSIONS || it in VIDEO_EXTENSIONS }
    }

    /** 只按扩展名猜类型（旧 [com.echinese.core.platform.api.MediaCache.prefetch] 用）；判断不了时按图片。 */
    fun kindForUrl(url: String): String {
        val extension = extensionOf(url) ?: return MediaAsset.Kind.IMAGE
        return when {
            extension in AUDIO_EXTENSIONS -> MediaAsset.Kind.AUDIO
            extension in VIDEO_EXTENSIONS -> MediaAsset.Kind.VIDEO
            else -> MediaAsset.Kind.IMAGE
        }
    }

    /** `<url 的 sha256>.<扩展名>`；URL 没有扩展名时按类型给默认后缀。 */
    fun fileName(url: String, kind: String): String {
        val extension = extensionOf(url) ?: when (kind) {
            MediaAsset.Kind.AUDIO -> DEFAULT_AUDIO_EXTENSION
            MediaAsset.Kind.VIDEO -> DEFAULT_VIDEO_EXTENSION
            else -> DEFAULT_IMAGE_EXTENSION
        }
        return "${sha256(url)}.$extension"
    }

    /** 正式缓存文件（可能是还没下载的路径）。 */
    fun cachedFile(directory: File, url: String, kind: String): File =
        File(directory, fileName(url, kind))

    /** 下载中的临时文件：与正式文件同目录，避免跨分区改名失败。 */
    fun partFile(target: File): File = File(target.parentFile, target.name + PART_SUFFIX)

    /** 已存在且不是空文件才算缓存命中（下载中断留下的 0 字节文件要重新下）。 */
    fun isCached(file: File): Boolean = file.isFile && file.length() > 0L

    /** 目录里已经下完的媒体文件（不含 .part）。 */
    fun completedFiles(directory: File): List<File> =
        directory.listFiles { file -> file.isFile && !file.name.endsWith(PART_SUFFIX) }?.toList().orEmpty()

    /** 按最后修改时间从旧到新；时间相同按文件名排序，保证清理结果稳定。 */
    fun oldestFirst(files: List<File>): List<File> =
        files.sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })

    /** 超出 [maxBytes] 时需要删除的文件：从最旧的开始删到总量回到上限内。 */
    fun evictionCandidates(files: List<File>, maxBytes: Long = MAX_CACHE_BYTES): List<File> {
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return emptyList()
        val victims = ArrayList<File>()
        for (file in oldestFirst(files)) {
            if (total <= maxBytes) break
            victims += file
            total -= file.length()
        }
        return victims
    }

    /** URL 的 SHA-256（小写十六进制）：文件名不暴露原始地址，也不受特殊字符影响。 */
    fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            digest.forEach { byte ->
                val value = byte.toInt() and 0xff
                append(HEX[value ushr 4])
                append(HEX[value and 0x0f])
            }
        }
    }

    private const val HEX = "0123456789abcdef"
}
