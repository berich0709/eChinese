package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 后端 ContentItem → 插件内容项 JSON（CC-5）：文字、图片媒体地址、音频媒体地址、imageAlt 原样透传。
 *
 * ContentItem 可同时带 text / imageId / audioId（document.ts）；至少要有一种可呈现内容
 * （纯 imageAlt 不算，与后端 contentItemHasPresentableContent 一致），否则返回 null 由调用方按 FX-5 跳过。
 * - `text`：optionsLanguage = translatable 时按界面语言取，source 时取源字符串；
 * - `image` / `audio`：`{"url": 媒体地址}`（assetId 经 mediaUrl 解析成完整地址）；
 * - `imageAlt`：原样保留，可能缺失（考试考生包会剥离，不能当必有字段）；
 * - `render`：文字优先 → text，否则有图 → image，否则 text（纯音频）；插件按字段渲染多模态内容。
 */
internal fun contentItemJson(
    item: JsonObject,
    optionsLanguage: String,
    lang: LangCode,
    mediaUrl: (String) -> String,
): JsonObject? {
    val id = item.string("id") ?: return null
    val text = optionText(item, optionsLanguage, lang)
    val imageId = item.string("imageId")
    val audioId = item.string("audioId")
    if (text == null && imageId == null && audioId == null) return null
    return buildJsonObject {
        put("id", id)
        put("render", if (text != null) "text" else if (imageId != null) "image" else "text")
        text?.let { put("text", it) }
        imageId?.let { put("image", JsonObject(mapOf("url" to JsonPrimitive(mediaUrl(it))))) }
        audioId?.let { put("audio", JsonObject(mapOf("url" to JsonPrimitive(mediaUrl(it))))) }
        item.string("imageAlt")?.let { put("imageAlt", it) }
    }
}
