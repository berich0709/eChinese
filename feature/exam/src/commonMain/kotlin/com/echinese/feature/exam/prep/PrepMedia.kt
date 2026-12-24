package com.echinese.feature.exam.prep

import com.echinese.core.model.EJson
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.StemBlock
import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.platform.api.MediaCache
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * 考前预检的媒体解析（REQ-011，纯函数，单测直接覆盖）。
 *
 * 试卷装配（core:data PaperAssembler）把材料音频写成 `StemBlock(type = "audio", data = {"audio": MediaRef})`，
 * 与题干渲染（engine:step AudioStem）读的是同一个键；旧实现读 `ref` / `url` 字符串，永远取不到音频。
 * 这里以 `audio` 嵌套对象为准，兼容旧的 `ref` / `url` 字符串写法。
 */

private const val AUDIO_BLOCK = "audio"
private const val AUDIO_KEY = "audio"
private const val IMAGE_KEY = "image"

/** 题干块里的音频引用；不是音频块、没有地址时为 null。 */
internal fun audioRefOf(block: StemBlock): MediaRef? {
    if (block.type != AUDIO_BLOCK) return null
    return mediaRefOf(block.data[AUDIO_KEY]) ?: mediaRefOf(block.data["ref"]) ?: mediaRefOf(block.data["url"])
}

/** MediaRef 对象（{"url": …}）或地址字符串 → MediaRef；空地址、坏数据为 null。 */
internal fun mediaRefOf(element: JsonElement?): MediaRef? = when (element) {
    is JsonObject -> runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), element) }
        .getOrNull()
        ?.takeIf { it.url.isNotBlank() }
    is JsonPrimitive -> element.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.let(::MediaRef)
    else -> null
}

/** 试卷里所有题干块（题组材料、题组共享材料、每题题干），按出现顺序。 */
private fun Paper.allStemBlocks(): List<StemBlock> = buildList {
    for (section in sections) {
        for (group in section.groups) {
            addAll(group.material)
            for (step in group.items) {
                step.group?.shared?.let(::addAll)
                addAll(step.stem)
            }
        }
    }
}

/**
 * 试音用的第一条听力音频：先找音频题干块（听力材料），没有时退回试卷里出现的第一条音频
 * （课文逐句音频、选项音频）；整卷都没有音频时为 null（按钮显示「本卷无听力」）。
 */
internal fun findFirstAudio(paper: Paper): MediaRef? =
    paper.allStemBlocks().firstNotNullOfOrNull(::audioRefOf)
        ?: paperMediaAssets(paper).firstOrNull { it.kind == MediaAsset.Kind.AUDIO }?.let { MediaRef(it.url) }

/**
 * 试卷要预下载的全部媒体（音频 + 图片），按出现顺序去重：
 * 题干块 data 与插件 payload 里键名为 `audio` / `image` 的 MediaRef 对象或地址字符串都算。
 */
internal fun paperMediaAssets(paper: Paper): List<MediaAsset> {
    val found = LinkedHashMap<String, MediaAsset>()
    fun collect(element: JsonElement?) {
        when (element) {
            is JsonObject -> element.forEach { (key, value) ->
                val kind = when (key) {
                    AUDIO_KEY -> MediaAsset.Kind.AUDIO
                    IMAGE_KEY -> MediaAsset.Kind.IMAGE
                    else -> null
                }
                val ref = kind?.let { mediaRefOf(value) }
                if (kind != null && ref != null) {
                    found.getOrPut(ref.url) { MediaAsset(ref.url, kind) }
                } else {
                    collect(value)
                }
            }
            is JsonArray -> element.forEach(::collect)
            else -> Unit
        }
    }
    paper.allStemBlocks().forEach { block -> collect(block.data) }
    paper.sections.forEach { section ->
        section.groups.forEach { group -> group.items.forEach { step -> collect(step.payload) } }
    }
    return found.values.toList()
}

/** 预下载进度：[done] 包含成功与失败（已处理完的个数），[failed] 是失败项（可重试）。 */
internal data class PreloadProgress(
    val total: Int = 0,
    val done: Int = 0,
    val failed: List<MediaAsset> = emptyList(),
) {
    /** 0..1 的真实进度；没有媒体时视为完成。 */
    val fraction: Float get() = if (total <= 0) 1f else (done.toFloat() / total).coerceIn(0f, 1f)
    val finished: Boolean get() = done >= total
    val allOk: Boolean get() = finished && failed.isEmpty()
}

/**
 * 逐个预取（REQ-011）：每完成一个就回调一次进度，失败项收集起来供「重试」只重下失败的。
 * [fetch] 返回 true 表示该媒体已在本机缓存（含之前已缓存）。
 */
internal suspend fun preloadMedia(
    assets: List<MediaAsset>,
    fetch: suspend (MediaAsset) -> Boolean,
    onProgress: (PreloadProgress) -> Unit,
): PreloadProgress {
    var progress = PreloadProgress(total = assets.size)
    onProgress(progress)
    for (asset in assets) {
        val ok = try {
            fetch(asset)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        progress = progress.copy(done = progress.done + 1, failed = if (ok) progress.failed else progress.failed + asset)
        onProgress(progress)
    }
    return progress
}

/** 是否是需要联网预下载的远端地址；本地打包资源 / tts: 已在本机，直接视为就绪。 */
internal fun isRemoteMediaUrl(url: String): Boolean =
    url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

/** 单条考前媒体预取：本地资源直接就绪，远端资源交给平台 [MediaCache] 下载（考前主动预取不限 Wi-Fi）。 */
internal suspend fun prefetchExamAsset(media: MediaCache, asset: MediaAsset): Boolean {
    if (!isRemoteMediaUrl(asset.url)) return true
    return media.prefetchAssets(listOf(asset), wifiOnly = false) > 0
}
