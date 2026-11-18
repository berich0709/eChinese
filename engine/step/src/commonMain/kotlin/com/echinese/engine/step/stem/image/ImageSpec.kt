package com.echinese.engine.step.stem.image

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.MediaRef
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 图片题干 / 图片选项的数据。
 *
 * 兼容两种写法：
 * - `{"image": {"url": "...", "hash": "..."}, "alt": {...}, "caption": {...}, "aspect": 1.6}`
 * - `{"url": "..."}`（极简写法，选项和题干都接受）
 *
 * 图片地址是内容数据，不翻译；[alt] / [caption] 跟随讲解语言。
 * [aspect] 只用于题干大图（宽 / 高），选项固定按方形显示。
 */
internal data class ImageSpec(
    val ref: MediaRef,
    val alt: LocalizedText? = null,
    val caption: LocalizedText? = null,
    val aspect: Float = DEFAULT_ASPECT,
    /** 数据显式指定离线占位插画（rice / tea / noodle / coffee），不填时按 URL 文件名猜。 */
    val art: String? = null,
) {
    companion object {
        const val DEFAULT_ASPECT = 16f / 9f

        /** 没有图片地址时返回 null；单个坏字段不影响其它字段，解析失败就退回默认值。 */
        fun from(data: JsonObject): ImageSpec? {
            val element = data["image"] ?: data["url"] ?: data["src"] ?: return null
            val ref = refOf(element) ?: return null
            if (ref.url.isBlank()) return null
            val aspect = (data["aspect"] as? JsonPrimitive)?.contentOrNull
                ?.toFloatOrNull()
                ?.takeIf { it > 0f }
                ?.coerceIn(0.5f, 3f)
                ?: DEFAULT_ASPECT
            val art = (data["art"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            return ImageSpec(
                ref = ref,
                alt = localized(data["alt"]),
                caption = localized(data["caption"]),
                aspect = aspect,
                art = art,
            )
        }

        private fun refOf(element: JsonElement): MediaRef? = when (element) {
            is JsonObject -> runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), element) }.getOrNull()
                ?: (element["url"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let(::MediaRef)
                ?: (element["src"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let(::MediaRef)

            is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }?.let(::MediaRef)
            else -> null
        }

        private fun localized(element: JsonElement?): LocalizedText? = when (element) {
            is JsonObject -> runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), element) }.getOrNull()
            is JsonPrimitive -> element.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { LocalizedText.of(Langs.ID to it) }
            else -> null
        }
    }
}
