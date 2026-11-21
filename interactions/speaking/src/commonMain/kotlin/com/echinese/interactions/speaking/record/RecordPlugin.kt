package com.echinese.interactions.speaking.record

import androidx.compose.runtime.Composable
import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.MediaRef
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.stem.text.HanziTextChar
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * 跟读（record，原型 #s-l-speak）：听示范 → 录音 → 上报本地录音 → 待出分 → 逐字标注。
 *
 * 插件只负责句子、示范播放、录音按钮与录音状态；判分、上传、轮询、检查按钮、反馈浮层都由引擎负责。
 * 作答编码为 {"audioRef": "...", "durationMs": 2400}，交给 remote 规则。
 */
object RecordPlugin : StepPlugin<RecordPayload, RecordResponse> {
    override val type = "record"
    override val answerable = true
    override val capabilities = setOf("record")

    override fun decode(payload: JsonObject): RecordPayload {
        val raw = payload["sentence"] as? JsonArray ?: throw PayloadException("missing sentence")
        val sentence = raw.mapNotNull(::parseChar)
        if (sentence.isEmpty()) throw PayloadException("sentence is empty")
        return RecordPayload(
            sentence = sentence,
            translation = (payload["translation"] as? JsonObject)?.let(::parseTranslation),
            audio = (payload["audio"] as? JsonObject)?.let(::parseAudio),
            itemId = (payload["itemId"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    override fun encodeResponse(response: RecordResponse): JsonObject =
        JsonObject(
            mapOf(
                "audioRef" to JsonPrimitive(response.audioRef),
                "durationMs" to JsonPrimitive(response.durationMs),
            ),
        )

    override fun decodeResponse(json: JsonObject): RecordResponse {
        val ref = (json["audioRef"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val rawDuration = json["durationMs"] as? JsonPrimitive
        val duration = rawDuration?.longOrNull ?: rawDuration?.contentOrNull?.toLongOrNull() ?: 0L
        return RecordResponse(ref, duration.coerceAtLeast(0L))
    }

    @Composable
    override fun Content(payload: RecordPayload, state: StepUiState<RecordResponse>, host: StepHost) {
        RecordContent(payload, state, host)
    }

    private fun parseChar(element: JsonElement): HanziTextChar? {
        val obj = element as? JsonObject ?: return null
        val text = (obj["c"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() } ?: return null
        val pinyin = (obj["pinyin"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        val isNew = (obj["isNew"] as? JsonPrimitive)?.booleanOrNull ?: false
        return HanziTextChar(text = text, pinyin = pinyin, isNew = isNew)
    }

    private fun parseTranslation(json: JsonObject): LocalizedText? =
        runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), json) }.getOrNull()

    private fun parseAudio(json: JsonObject): MediaRef? =
        runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), json) }.getOrNull()
}
