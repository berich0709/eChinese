package com.echinese.interactions.cards.compositecard

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.slot.VideoCaption
import com.echinese.core.designsystem.slot.VideoCue
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Word
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 组合讲解卡 payload：一张讲解卡的多个组件按后端顺序放进 [blocks]。 */
data class CompositeCardPayload(val blocks: List<CompositeCardBlock>)

/**
 * 组合讲解卡支持的块：text / image / audio / video / entry。
 * 数据里出现未知 kind 或坏块时 [CompositeCardPlugin.decode] 跳过该块，不影响同一张卡的其它块。
 */
sealed interface CompositeCardBlock {
    /** 文字块：可选标题 + 正文，用讲解文字样式显示。 */
    data class Text(val title: LocalizedText?, val body: LocalizedText) : CompositeCardBlock

    /** 图片块：data 与 engine:step 的 image 题干块一致（image / alt / caption）。 */
    data class Image(val data: JsonObject) : CompositeCardBlock

    /** 音频块：data 与 engine:step 的 audio 题干块一致，另带可选原文 transcript。 */
    data class Audio(val data: JsonObject, val transcript: LocalizedText?) : CompositeCardBlock

    /** 视频块：designsystem 的 VideoPlayer 播放（起止片段、字幕同 explain_card 的 video 块）。 */
    data class Video(val source: VideoSource) : CompositeCardBlock

    /** 字词卡块：复用词卡的展示（[com.echinese.interactions.cards.common.WordCardContent]）。 */
    data class Entry(val word: Word) : CompositeCardBlock
}

/**
 * 组合讲解卡（composite_card）：一张后端 Card 一步，按顺序纵向显示全部组件。
 * `answerable = false`，引擎底部显示一个「继续」，与后端网页一致。
 *
 * payload：`{"blocks": [{"kind": "text|image|audio|video|entry", "data": {…}}]}`。
 * 图片 / 音频块复用 engine:step 的题干块，视频块用 designsystem 的 VideoPlayer，字词块复用词卡展示。
 */
object CompositeCardPlugin : StepPlugin<CompositeCardPayload, Unit> {
    override val type = "composite_card"
    override val answerable = false

    override fun decode(payload: JsonObject): CompositeCardPayload {
        val rawBlocks = payload["blocks"] as? JsonArray ?: throw PayloadException("missing blocks")
        val blocks = rawBlocks.mapNotNull(::decodeBlock)
        if (blocks.isEmpty()) throw PayloadException("no renderable blocks")
        return CompositeCardPayload(blocks)
    }

    /** 未知 kind、缺字段、坏数据都返回 null，由调用方跳过；整张卡不会因此失败。 */
    private fun decodeBlock(element: JsonElement): CompositeCardBlock? {
        val obj = element as? JsonObject ?: return null
        val kind = obj.stringOrNull("kind") ?: return null
        val data = obj["data"] as? JsonObject ?: return null
        return when (kind) {
            "text" -> decodeText(data)
            "image" -> decodeImage(data)
            "audio" -> decodeAudio(data)
            "video" -> decodeVideo(data)
            "entry" -> decodeEntry(data)
            else -> null
        }
    }

    private fun decodeText(data: JsonObject): CompositeCardBlock.Text? {
        val body = decodeLocalized(data["body"]) ?: return null
        return CompositeCardBlock.Text(title = decodeLocalized(data["title"]), body = body)
    }

    /** 图片块必须带可读的图片地址；alt / caption 缺失不影响显示。 */
    private fun decodeImage(data: JsonObject): CompositeCardBlock.Image? {
        val element = data["image"] ?: data["url"] ?: data["src"] ?: return null
        val url = when (element) {
            is JsonObject -> element.stringOrNull("url") ?: element.stringOrNull("src")
            is JsonPrimitive -> element.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            else -> null
        } ?: return null
        if (url.isBlank()) return null
        return CompositeCardBlock.Image(data)
    }

    private fun decodeAudio(data: JsonObject): CompositeCardBlock.Audio? {
        val raw = data["audio"] as? JsonObject ?: return null
        val ref = runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), raw) }.getOrNull() ?: return null
        if (ref.url.isBlank()) return null
        return CompositeCardBlock.Audio(data = data, transcript = decodeLocalized(data["transcript"]))
    }

    /**
     * 视频块：`{"id": "video:ci_…", "video": {"url": …, "startMs": …, "endMs": …, "captions": […]}}`。
     * 也接受把 url / startMs 直接写在 data 上、或写在 `media` 对象里的形状（后端字段演进时不崩）。
     */
    private fun decodeVideo(data: JsonObject): CompositeCardBlock.Video? {
        val video = data["video"] as? JsonObject ?: data["media"] as? JsonObject ?: data
        val url = video.stringOrNull("url") ?: data.stringOrNull("url") ?: return null
        val startMs = longOrNull(video["startMs"])?.coerceAtLeast(0L) ?: 0L
        val endMs = longOrNull(video["endMs"])?.takeIf { it > startMs }
        val captions = (video["captions"] as? JsonArray).orEmpty().mapNotNull { decodeCaption(it) }
        val id = data.stringOrNull("id") ?: video.stringOrNull("id") ?: "video:$url#$startMs-${endMs ?: 0L}"
        return CompositeCardBlock.Video(
            VideoSource(
                id = id,
                url = url,
                posterUrl = video.stringOrNull("posterUrl"),
                clipStartMs = startMs,
                clipEndMs = endMs,
                captions = captions,
            ),
        )
    }

    private fun decodeEntry(data: JsonObject): CompositeCardBlock.Entry? {
        val raw = data["word"] as? JsonObject ?: return null
        val word = runCatching { EJson.decodeFromJsonElement(Word.serializer(), raw) }.getOrNull() ?: return null
        if (word.hanzi.isBlank() || word.pinyin.isBlank()) return null
        return CompositeCardBlock.Entry(word)
    }

    /** 字幕：`{"lang":"zh","text":"…"}` 整段一条 cue；带 cues 数组时按时间轴解码。 */
    private fun decodeCaption(element: JsonElement): VideoCaption? {
        val obj = element as? JsonObject ?: return null
        val lang = obj.stringOrNull("lang") ?: return null
        val text = obj.stringOrNull("text")
        val cues = (obj["cues"] as? JsonArray).orEmpty().mapNotNull { element ->
            val cue = element as? JsonObject ?: return@mapNotNull null
            val start = longOrNull(cue["startMs"]) ?: return@mapNotNull null
            val end = longOrNull(cue["endMs"]) ?: return@mapNotNull null
            val value = cue.stringOrNull("text") ?: return@mapNotNull null
            VideoCue(start, end, value)
        }
        val flat = if (cues.isNotEmpty()) {
            cues
        } else {
            text?.let { listOf(VideoCue(0L, Long.MAX_VALUE, it)) }.orEmpty()
        }
        val url = obj.stringOrNull("url")
        if (flat.isEmpty() && url == null) return null
        return VideoCaption(lang = lang, url = url, cues = flat)
    }

    /** 只接受非空的多语言对象；解析失败或全为空时视为缺失。 */
    private fun decodeLocalized(element: JsonElement?): LocalizedText? {
        val obj = element as? JsonObject ?: return null
        val text = runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), obj) }.getOrNull() ?: return null
        return text.takeIf { it.values.any { (_, value) -> value.isNotBlank() } }
    }

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    private fun longOrNull(element: JsonElement?): Long? =
        (element as? JsonPrimitive)?.contentOrNull?.toLongOrNull()

    override fun encodeResponse(response: Unit): JsonObject = JsonObject(emptyMap())

    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: CompositeCardPayload, state: StepUiState<Unit>, host: StepHost) {
        CompositeCard(payload = payload, host = host)
    }
}
