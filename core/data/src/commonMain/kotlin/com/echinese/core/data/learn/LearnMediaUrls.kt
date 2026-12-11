package com.echinese.core.data.learn

import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.Item
import com.echinese.core.platform.api.MediaAsset
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * 课时里的媒体清单（CT-4 离线预取、CT-8 分类型）：从已转换的步骤收集图片 / 音频地址和类型。
 *
 * 后端组件的媒体引用在适配后分散在两处：
 * - 题干块（engine:step 的 image / audio）：data 形状 {"image": {"url": …}} / {"audio": {"url": …}}；
 * - 插件 payload：字词卡的单词 / 例句读音（word.audio / examples[].audio）、图片选项（options[].image）。
 * 只认 image / audio / video / media 对象里的 url，payload 里其它字符串不当媒体；按 url 出现顺序去重。
 */
internal fun CourseLesson.mediaUrls(): List<MediaAsset> {
    val assets = LinkedHashMap<String, MediaAsset>()
    sections.forEach { section -> section.items.forEach { item -> item.collectMediaAssets(assets) } }
    return assets.values.toList()
}

private fun Item.collectMediaAssets(into: MutableMap<String, MediaAsset>) {
    stem.forEach { block -> block.data.collectMediaAssets(into) }
    payload.collectMediaAssets(into)
}

private fun JsonElement.collectMediaAssets(into: MutableMap<String, MediaAsset>) {
    when (this) {
        is JsonObject -> forEach { (key, value) ->
            val media = value as? JsonObject
            if (media != null) {
                val url = media.url()
                val kind = kindOf(key, url)
                if (url != null && kind != null) into.add(MediaAsset(url, kind))
            }
            value.collectMediaAssets(into)
        }
        is JsonArray -> forEach { it.collectMediaAssets(into) }
        else -> Unit
    }
}

/** 同一个地址只登记一次（图片 / 音频地址不会重合；先出现的类型为准）。 */
private fun MutableMap<String, MediaAsset>.add(asset: MediaAsset) {
    if (!containsKey(asset.url)) this[asset.url] = asset
}

/** 媒体对象里的 url：{"url": "…"}。 */
private fun JsonObject.url(): String? =
    (this[KEY_URL] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

/** 字段名 → 媒体类型；`media` 是不带类型的兜底写法，按扩展名判断。 */
private fun kindOf(key: String, url: String?): String? = when (key) {
    "image" -> MediaAsset.Kind.IMAGE
    "audio" -> MediaAsset.Kind.AUDIO
    // 讲解卡里的视频块（MD-2）；后端 video 组件的媒体地址可能没有扩展名，按字段名认类型。
    "video" -> MediaAsset.Kind.VIDEO
    "media" -> kindFromUrl(url)
    else -> null
}

private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "ogg", "oga", "opus", "flac", "amr")
private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv", "mov", "m4v", "3gp", "m3u8")

private fun kindFromUrl(url: String?): String? {
    val path = url?.substringBefore('#')?.substringBefore('?')?.substringAfterLast('/') ?: return null
    val extension = path.substringAfterLast('.', "").lowercase()
    return when {
        extension in AUDIO_EXTENSIONS -> MediaAsset.Kind.AUDIO
        extension in VIDEO_EXTENSIONS -> MediaAsset.Kind.VIDEO
        else -> MediaAsset.Kind.IMAGE
    }
}

private const val KEY_URL = "url"
