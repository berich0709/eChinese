package com.echinese.interactions.objective.fillblank

import androidx.compose.runtime.Composable
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 选词填空（fill_blank，原型 #s-l-fill）：句子里有一个或多个空，点候选词填进当前选中的空，
 * 点已填的词取回；填完自动跳到下一个空。
 *
 * 插件只维护每个空填的词；判分、计时、按钮、反馈浮层都由引擎负责。
 * 作答编码为 {"blanks": [...]}，交给 per_blank 规则逐空判分。
 */
object FillBlankPlugin : StepPlugin<FillBlankPayload, FillBlankResponse> {
    override val type = "fill_blank"
    override val answerable = true

    override fun decode(payload: JsonObject): FillBlankPayload = decodeFillBlank(payload)

    override fun encodeResponse(response: FillBlankResponse): JsonObject =
        JsonObject(
            mapOf(
                "blanks" to JsonArray(
                    response.blanks.map { id -> id?.let(::JsonPrimitive) ?: JsonNull },
                ),
            ),
        )

    override fun decodeResponse(json: JsonObject): FillBlankResponse =
        FillBlankResponse(
            (json["blanks"] as? JsonArray).orEmpty().map { element ->
                (element as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            },
        )

    /**
     * 标准答案转文字：点选空按候选词 id 换成词，打字空直接用可接受文本，按空序号填回句子后返回整句；
     * 拼不出句子时退回各空答案「、」连接。缺字段、类型不对或候选词找不到时返回 null。
     */
    override fun answerText(payload: FillBlankPayload, expected: JsonElement): String? {
        val raw = expected as? JsonArray ?: return null
        val byId = payload.candidates.associateBy { it.id }
        val answers = List(payload.blankCount) { index ->
            val answer = raw.getOrNull(index)?.firstAcceptedText() ?: return null
            if (payload.isInput(index)) answer else byId[answer]?.text ?: return null
        }
        val fallback = answers.takeIf { it.isNotEmpty() }?.joinToString("、") ?: return null
        var filled = 0
        val sentence = buildString {
            payload.sentence.forEach { part ->
                when (part) {
                    is FillSentenceChar -> append(part.text)
                    is FillSentenceBlank -> {
                        append(answers.getOrNull(part.index) ?: return fallback)
                        filled++
                    }
                }
            }
        }
        return sentence.takeIf { it.isNotEmpty() && filled == payload.blankCount } ?: fallback
    }

    @Composable
    override fun Content(payload: FillBlankPayload, state: StepUiState<FillBlankResponse>, host: StepHost) {
        FillBlankContent(payload, state, host)
    }
}

/** per_blank 的每个空可以是字符串，也可以是可接受答案数组；标准答案取第一个。 */
private fun JsonElement.firstAcceptedText(): String? = when (this) {
    is JsonArray -> firstOrNull()?.primitiveText()
    else -> primitiveText()
}

private fun JsonElement?.primitiveText(): String? =
    (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
