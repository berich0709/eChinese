package com.echinese.interactions.objective.fillblank

import androidx.compose.runtime.Composable
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonArray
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

    @Composable
    override fun Content(payload: FillBlankPayload, state: StepUiState<FillBlankResponse>, host: StepHost) {
        FillBlankContent(payload, state, host)
    }
}
