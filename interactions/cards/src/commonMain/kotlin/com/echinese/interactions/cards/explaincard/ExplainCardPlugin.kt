package com.echinese.interactions.cards.explaincard

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.slot.VideoCaption
import com.echinese.core.designsystem.slot.VideoCue
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.HanziTextData
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 讲解卡 payload：标题 + 一组按顺序渲染的富文本块。 */
data class ExplainCardPayload(
    val title: LocalizedText,
    val blocks: List<ExplainBlock>,
)

/**
 * 讲解卡支持的八种块：p / example / em / badge / pattern / contrast / pitfall / video。只认结构化数据，
 * 不支持 HTML；数据里出现未知类型时 [ExplainCardPlugin.decode] 直接跳过，不影响其余内容。
 */
sealed interface ExplainBlock {
    /** 普通段落。 */
    data class Paragraph(val text: LocalizedText) : ExplainBlock

    /** 例句：逐字（含拼音）+ 讲解语言译文；[audio] 非空时整块可点播放。 */
    data class Example(
        val chars: List<HanziTextChar>,
        val translation: LocalizedText? = null,
        val audio: MediaRef? = null,
    ) : ExplainBlock

    /** 强调条：主色浅底，用于规则提示。 */
    data class Emphasis(val text: LocalizedText) : ExplainBlock

    /** 等级 / 环节标签，如「HSK 3 · 语法」（原型 .chip.p）。 */
    data class Badge(val text: LocalizedText) : ExplainBlock

    /** 大号句型，如「一 + 量词 + 名词」；句型是学习内容，不随界面语言变化。 */
    data class Pattern(val text: String) : ExplainBlock

    /** 与学习者母语的对比卡（原型 R.explain 的白底描边卡）。 */
    data class Contrast(
        val title: LocalizedText,
        val text: LocalizedText,
    ) : ExplainBlock

    /** 学习者常错卡（原型 .pit）：浅黄底，✗ 错例 / ✓ 对例 + 讲解语言注解。 */
    data class Pitfall(
        val wrong: String,
        val right: String,
        val note: LocalizedText = LocalizedText.Empty,
    ) : ExplainBlock

    /** 视频块（MD-2，后端 video 组件）：控制条、字幕、全屏、续播由 designsystem 的 VideoPlayer 负责。 */
    data class Video(val source: VideoSource) : ExplainBlock
}

/**
 * 讲解卡（explain_card）：展示类步骤，`answerable = false`，引擎底部直接显示「继续」。
 *
 * 插件只负责标题、段落、例句、强调条和语法讲解的四种新块；例句复用 engine:step 的
 * [HanziTextData] 宽松解析，点字查词交给页面提供的 `LocalLookupController`。
 * 插件不判分、不计时、不上报作答。
 */
object ExplainCardPlugin : StepPlugin<ExplainCardPayload, Unit> {
    override val type = "explain_card"
    override val answerable = false

    override fun decode(payload: JsonObject): ExplainCardPayload {
        val title = decodeLocalized(payload["title"]) ?: throw PayloadException("missing or invalid title")
        val rawBlocks = payload["blocks"] as? JsonArray ?: return ExplainCardPayload(title, emptyList())
        val blocks = rawBlocks.mapNotNull(::decodeBlock)
        return ExplainCardPayload(title, blocks)
    }

    /** 未知类型、坏块都返回 null，由调用方跳过；整个 payload 不会因此失败。 */
    private fun decodeBlock(element: JsonElement): ExplainBlock? {
        val obj = element as? JsonObject ?: return null
        val type = (obj["type"] as? JsonPrimitive)?.contentOrNull?.trim() ?: return null
        return when (type) {
            "p" -> decodeLocalized(obj["text"])?.let { ExplainBlock.Paragraph(it) }
            "em" -> decodeLocalized(obj["text"])?.let { ExplainBlock.Emphasis(it) }
            "badge" -> decodeLocalized(obj["text"])?.let { ExplainBlock.Badge(it) }
            "pattern" -> decodePlainText(obj["text"])?.let { ExplainBlock.Pattern(it) }
            "contrast" -> {
                val text = decodeLocalized(obj["text"]) ?: return null
                ExplainBlock.Contrast(title = decodeLocalized(obj["title"]) ?: LocalizedText.Empty, text = text)
            }
            "pitfall" -> {
                val wrong = decodePlainText(obj["wrong"]) ?: return null
                val right = decodePlainText(obj["right"]) ?: return null
                ExplainBlock.Pitfall(
                    wrong = wrong,
                    right = right,
                    note = decodeLocalized(obj["note"]) ?: LocalizedText.Empty,
                )
            }
            "example" -> {
                val data = HanziTextData.from(obj) ?: return null
                ExplainBlock.Example(
                    chars = data.chars,
                    translation = data.translation,
                    audio = decodeAudio(obj["audio"]),
                )
            }
            "video" -> decodeVideo(obj)
            else -> null
        }
    }

    /** 只接受非空的多语言对象；解析失败或全为空时视为缺失。 */
    private fun decodeLocalized(element: JsonElement?): LocalizedText? {
        val obj = element as? JsonObject ?: return null
        val text = runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), obj) }.getOrNull() ?: return null
        return text.takeIf { it.values.any { (_, value) -> value.isNotBlank() } }
    }

    /** 句型、错例、对例是中文学习内容，按普通字符串解析；非字符串或空串视为缺失。 */
    private fun decodePlainText(element: JsonElement?): String? {
        val primitive = element as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return primitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }

    /**
     * 视频块：`{"type":"video","id":"…","video":{"url":"…","startMs":…,"endMs":…,"captions":[…]}}`。
     * 也接受把 url / startMs 直接写在块上、或写在 `media` 对象里的形状（后端字段演进时不崩）。
     */
    private fun decodeVideo(obj: JsonObject): ExplainBlock.Video? {
        val video = obj["video"] as? JsonObject ?: obj["media"] as? JsonObject ?: obj
        val url = video.stringOrNull("url") ?: obj.stringOrNull("url") ?: return null
        val startMs = longOrNull(video["startMs"])?.coerceAtLeast(0L) ?: 0L
        val endMs = longOrNull(video["endMs"])?.takeIf { it > startMs }
        val captions = (video["captions"] as? JsonArray).orEmpty().mapNotNull { decodeCaption(it) }
        val id = obj.stringOrNull("id") ?: "video:$url#$startMs-${endMs ?: 0L}"
        return ExplainBlock.Video(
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

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    private fun longOrNull(element: JsonElement?): Long? =
        (element as? JsonPrimitive)?.contentOrNull?.toLongOrNull()

    /** 例句音频：坏数据和空 url 都当作没有音频（只是不可点，例句仍然显示）。 */
    private fun decodeAudio(element: JsonElement?): MediaRef? {
        val obj = element as? JsonObject ?: return null
        return runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), obj) }
            .getOrNull()
            ?.takeIf { it.url.isNotBlank() }
    }

    override fun encodeResponse(response: Unit): JsonObject = JsonObject(emptyMap())

    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: ExplainCardPayload, state: StepUiState<Unit>, host: StepHost) {
        ExplainCard(payload = payload, host = host)
    }
}
