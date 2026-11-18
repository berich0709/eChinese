package com.echinese.interactions.cards.sentence

import androidx.compose.runtime.Composable
import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.MediaRef
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.text.HanziTextChar
import com.echinese.engine.step.stem.text.HanziTextData
import kotlinx.serialization.json.JsonObject

/**
 * 句子数据：逐字（含拼音、生字标记）、译文和整句发音。
 * 与 `core/model/src/commonTest/resources/steps/sentence.json` 同构。
 */
data class SentencePayload(
    val chars: List<HanziTextChar>,
    val translation: LocalizedText? = null,
    val audio: MediaRef? = null,
)

/**
 * 句子（sentence）：展示类步骤，`answerable = false`，引擎底部直接显示「继续」。
 *
 * 插件只负责一句课文：发音、逐字拼音、译文，以及把点字转发给 T-02 的查词控制器。
 * 查词面板属于页面（课时页在根部挂 `LookupPanelHost`），这里不渲染面板，也不上报作答。
 */
object SentencePlugin : StepPlugin<SentencePayload, Unit> {
    override val type = "sentence"
    override val answerable = false

    override fun decode(payload: JsonObject): SentencePayload {
        // 复用 T-01 的宽松解析：坏掉的单个字丢弃，缺拼音的字照常显示。
        val data = HanziTextData.from(payload)
            ?: throw PayloadException("missing or invalid chars")
        if (data.chars.none { !it.isPunctuation }) {
            throw PayloadException("sentence has no characters")
        }
        return SentencePayload(
            chars = data.chars,
            translation = data.translation,
            audio = decodeAudio(payload["audio"] as? JsonObject),
        )
    }

    private fun decodeAudio(raw: JsonObject?): MediaRef? {
        if (raw == null) return null
        val audio = runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), raw) }
            .getOrElse { throw PayloadException("invalid audio: ${it.message}", it) }
        if (audio.url.isBlank()) throw PayloadException("audio url is blank")
        return audio
    }

    override fun encodeResponse(response: Unit): JsonObject = JsonObject(emptyMap())

    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: SentencePayload, state: StepUiState<Unit>, host: StepHost) {
        SentenceCard(payload = payload, host = host)
    }
}
