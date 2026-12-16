package com.echinese.core.data.learn

import com.echinese.core.model.LocalizedText
import kotlin.math.roundToLong
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/*
 * 视频组件（video）→ 现有 explain_card 的视频块（MD-2）。
 *
 * 后端 payload：
 * - media：{kind:"media", id:"media_…"} → 通过 context.mediaUrl 换成完整地址；
 * - startSeconds / endSeconds：只播一段（可选，秒）→ VideoSource.clipStartMs / clipEndMs；
 * - captions：LocalizedText → 每种语言整段文本作为单条字幕 cue（后端还没有带时间轴的字幕）。
 *
 * 这里只写 JSON 形状；ExplainCardPlugin 解码成 designsystem 的 VideoSource 并渲染 VideoPlayer。
 * 视频地址可能没有扩展名（/media/media_<uuid>），所以生成的块用 `video` 字段标记类型，
 * 离线预取（LearnMediaUrls）看到 `video` 就知道是 MediaAsset.Kind.VIDEO。
 */
internal object LearnVideoAdapter : LearnComponentAdapter {
    override val type = "video"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val block = videoBlockData(component, context)
            ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val payload = component.payload
        val title = localized(payload["title"]) ?: localized(payload["caption"]) ?: LearnLabels.Video
        val explain = buildJsonObject {
            put("title", localizedJson(title))
            put("blocks", buildJsonArray { add(block) })
        }
        return LearnAdaptation.Adapted(context.item(type = "explain_card", payload = explain))
    }
}

/**
 * 视频组件的块数据（讲解卡的 video 块；组合讲解卡复用来做 composite_card 的 video 块）：
 * `{"type":"video","id":"video:ci_…","video":{"url":…,"startMs":…,"endMs":…,"captions":[…]}}`。
 * 缺媒体或地址为空时返回 null（该组件按缺字段跳过）。
 */
internal fun videoBlockData(component: ComponentInstance, context: LearnAdapterContext): JsonObject? {
    val mediaId = component.mediaId() ?: return null
    val payload = component.payload
    val url = context.mediaUrl(mediaId).trim()
    if (url.isEmpty()) return null
    val startMs = seconds(payload["startSeconds"])?.coerceAtLeast(0L) ?: 0L
    val endMs = seconds(payload["endSeconds"])?.takeIf { it > startMs }
    val captions = localized(payload["captions"])
    return buildJsonObject {
        put("type", "video")
        put("id", "video:${component.id}")
        put(
            "video",
            buildJsonObject {
                put("url", url)
                if (startMs > 0L) put("startMs", startMs)
                if (endMs != null) put("endMs", endMs)
                if (captions != null) put("captions", captionsJson(captions))
            },
        )
    }
}

/** 字幕：每种非空语言一条整段 cue，由播放器按当前时间显示。 */
private fun captionsJson(captions: LocalizedText) = buildJsonArray {
    captions.values
        .filterValues { it.isNotBlank() }
        .forEach { (lang, text) ->
            add(
                buildJsonObject {
                    put("lang", lang)
                    put("text", text)
                },
            )
        }
}

/** 秒（后端字段）→ 毫秒；坏数据 / 负数 / 非数字都返回 null。 */
private fun seconds(element: kotlinx.serialization.json.JsonElement?): Long? {
    val value = (element as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull() ?: return null
    if (value.isNaN() || value.isInfinite() || value < 0.0) return null
    return (value * 1_000.0).roundToLong()
}
