package com.echinese.core.data.learn

import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.Item
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * 课时里的媒体清单（CT-4 离线预取）：从已转换的步骤收集图片 / 音频地址。
 *
 * 后端组件的媒体引用在适配后分散在两处：
 * - 题干块（engine:step 的 image / audio）：data 形状 {"image": {"url": …}} / {"audio": {"url": …}}；
 * - 插件 payload：字词卡的单词 / 例句读音（word.audio / examples[].audio）、图片选项（options[].image）。
 * 只认 image / audio / media 对象里的 url，payload 里其它字符串不当媒体；按出现顺序去重。
 */
internal fun CourseLesson.mediaUrls(): List<String> {
    val urls = LinkedHashSet<String>()
    sections.forEach { section -> section.items.forEach { item -> item.collectMediaUrls(urls) } }
    return urls.toList()
}

private fun Item.collectMediaUrls(into: MutableSet<String>) {
    stem.forEach { block -> block.data.collectMediaUrls(into) }
    payload.collectMediaUrls(into)
}

private fun JsonElement.collectMediaUrls(into: MutableSet<String>) {
    when (this) {
        is JsonObject -> forEach { (key, value) ->
            if (key in MEDIA_KEYS) {
                val media = value as? JsonObject
                val url = (media?.get(KEY_URL) as? JsonPrimitive)?.contentOrNull?.trim()
                if (!url.isNullOrEmpty()) into += url
            }
            value.collectMediaUrls(into)
        }
        is JsonArray -> forEach { it.collectMediaUrls(into) }
        else -> Unit
    }
}

/** 后端 / 插件里承载媒体引用的字段名。 */
private val MEDIA_KEYS = setOf("image", "audio", "media")

private const val KEY_URL = "url"
