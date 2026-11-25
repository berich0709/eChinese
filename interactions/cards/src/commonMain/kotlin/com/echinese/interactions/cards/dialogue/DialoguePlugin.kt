package com.echinese.interactions.cards.dialogue

import androidx.compose.runtime.Composable
import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.course.Material
import com.echinese.core.model.course.MaterialLine
import com.echinese.core.model.syllabus.Sentence
import com.echinese.core.model.syllabus.SentenceChar
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 情景对话（dialogue）：课文环节的展示类步骤，`answerable = false`，引擎底部直接显示「继续」。
 *
 * payload 是契约 repos 的 `Material` JSON（`kind = dialogue`，`lines[{speaker, sentence}]`），
 * 由 V-05 的播放桥接从课文环节的 Material 原样带过来。说话人、汉字、拼音、译文、音频都是内容，
 * 跟随 [StepHost.explainLang] 和数据；插件只负责呈现、播放和本步内的三个开关。
 *
 * 解析分两层：完整合法的数据直接按 core:model 的 [Material] 解析；只要有一行坏掉就退回逐行宽松解析，
 * 丢掉坏行 / 坏字，保留其余内容。一行都不可用时抛 [PayloadException]，由引擎按降级链处理，不崩溃。
 */
object DialoguePlugin : StepPlugin<Material, Unit> {
    override val type = "dialogue"
    override val answerable = false

    override fun decode(payload: JsonObject): Material {
        val strict = runCatching { EJson.decodeFromJsonElement(Material.serializer(), payload) }.getOrNull()
        if (strict != null) {
            val usable = strict.lines.filter { line -> line.sentence.chars.any { it.isContent() } }
            if (usable.isNotEmpty()) return strict.copy(lines = usable)
        }
        val lenient = decodeLenient(payload)
        if (lenient.lines.isEmpty()) throw PayloadException("dialogue has no usable lines")
        return lenient
    }

    /** 逐行解析：坏行、坏字、坏译文 / 坏音频都跳过，未知字段由 EJson 忽略。 */
    private fun decodeLenient(payload: JsonObject): Material {
        val kind = payload.string("kind") ?: "dialogue"
        val lines = (payload["lines"] as? JsonArray)
            ?.mapNotNull { decodeLine(it) }
            .orEmpty()
        return Material(
            kind = kind,
            lines = lines,
            image = payload.decodeMedia("image"),
            audio = payload.decodeMedia("audio"),
        )
    }

    private fun decodeLine(element: JsonElement): MaterialLine? {
        val obj = element as? JsonObject ?: return null
        val rawSentence = obj["sentence"] as? JsonObject ?: return null
        val text = rawSentence.string("text") ?: return null
        val chars = (rawSentence["chars"] as? JsonArray)
            ?.mapNotNull { decodeChar(it) }
            .orEmpty()
        if (chars.none { it.isContent() }) return null
        return MaterialLine(
            speaker = obj.decodeLocalized("speaker") ?: LocalizedText.Empty,
            sentence = Sentence(
                text = text,
                chars = chars,
                translation = rawSentence.decodeLocalized("translation") ?: LocalizedText.Empty,
                audio = rawSentence.decodeMedia("audio"),
            ),
        )
    }

    private fun decodeChar(element: JsonElement): SentenceChar? {
        val obj = element as? JsonObject ?: return null
        val c = obj.string("c") ?: return null
        return SentenceChar(
            c = c,
            pinyin = obj.string("pinyin").orEmpty(),
            pointId = obj.string("pointId"),
        )
    }

    /** 至少有一个字母 / 数字才算有内容；整行只有标点时没有展示价值。 */
    private fun SentenceChar.isContent(): Boolean = c.any { it.isLetterOrDigit() }

    private fun JsonObject.decodeLocalized(key: String): LocalizedText? {
        val element = this[key] ?: return null
        return runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), element) }
            .getOrNull()
            ?.takeIf { text -> text.values.any { (_, value) -> value.isNotBlank() } }
    }

    private fun JsonObject.decodeMedia(key: String): MediaRef? {
        val element = this[key] ?: return null
        return runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), element) }
            .getOrNull()
            ?.takeIf { it.url.isNotBlank() }
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    override fun encodeResponse(response: Unit): JsonObject = JsonObject(emptyMap())

    override fun decodeResponse(json: JsonObject) = Unit

    @Composable
    override fun Content(payload: Material, state: StepUiState<Unit>, host: StepHost) {
        DialogueCard(payload = payload, host = host)
    }
}
