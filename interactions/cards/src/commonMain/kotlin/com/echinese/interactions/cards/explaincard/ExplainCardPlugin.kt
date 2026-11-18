package com.echinese.interactions.cards.explaincard

import androidx.compose.runtime.Composable
import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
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
 * 讲解卡支持的三种块。只做 p / example / em，不支持 HTML；
 * 数据里出现未知类型时 [ExplainCardPlugin.decode] 直接跳过，不影响其余内容。
 */
sealed interface ExplainBlock {
    /** 普通段落。 */
    data class Paragraph(val text: LocalizedText) : ExplainBlock

    /** 例句：逐字（含拼音）+ 讲解语言译文。 */
    data class Example(
        val chars: List<HanziTextChar>,
        val translation: LocalizedText? = null,
    ) : ExplainBlock

    /** 强调条：主色浅底，用于规则提示。 */
    data class Emphasis(val text: LocalizedText) : ExplainBlock
}

/**
 * 讲解卡（explain_card）：展示类步骤，`answerable = false`，引擎底部直接显示「继续」。
 *
 * 插件只负责标题、段落、例句和强调条；例句复用 engine:step 的 [HanziTextData] 宽松解析，
 * 点字查词交给页面提供的 `LocalLookupController`。插件不判分、不计时、不上报作答。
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
            "example" -> {
                val data = HanziTextData.from(obj) ?: return null
                ExplainBlock.Example(chars = data.chars, translation = data.translation)
            }
            else -> null
        }
    }

    /** 只接受非空的多语言对象；解析失败或全为空时视为缺失。 */
    private fun decodeLocalized(element: JsonElement?): LocalizedText? {
        val obj = element as? JsonObject ?: return null
        val text = runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), obj) }.getOrNull() ?: return null
        return text.takeIf { it.values.any { (_, value) -> value.isNotBlank() } }
    }

    override fun encodeResponse(response: Unit): JsonObject = JsonObject(emptyMap())

    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: ExplainCardPayload, state: StepUiState<Unit>, host: StepHost) {
        ExplainCard(payload = payload, host = host)
    }
}
