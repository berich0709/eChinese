package com.echinese.core.data.learn

import com.echinese.core.model.play.ScoringSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/*
 * 输入组件（input）→ 现有 fill_blank 插件的单空打字形态。
 *
 * - 题干（音频 / 文本材料）由文档层放进 step.stem；这里只转作答区；
 * - 一个 input 空（声明 input=true），作答存文本；
 * - acceptedAnswers 写进 per_blank 的 answers（每空多个可接受答案），normalization 原样带上；
 * - inputMode=number 时额外声明 numeric（"01" == "1"，与后端 input.ts 的数值比较一致）和数字键盘。
 *
 * 没有非空可接受答案 / 不认识的 inputMode 时跳过这一步，并在每节课的转换结果里记下原因（FX-5）。
 */
internal object LearnInputAdapter : LearnComponentAdapter {
    override val type = "input"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val payload = component.payload
        val mode = payload.string("inputMode") ?: "text"
        if (mode != "text" && mode != "number") {
            return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
        val accepted = (payload["acceptedAnswers"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { value -> value.isNotBlank() } }
        if (accepted.isEmpty()) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val normalization = payload.string("normalization")
            ?.takeIf { it in LearnComponentAdapters.textNormalizations }
            ?: "trim"
        val blank = buildJsonObject {
            put("blank", 0)
            put("input", true)
            if (mode == "number") put("inputMode", "number")
        }
        val body = buildJsonObject {
            put("sentence", buildJsonArray { add(blank) })
        }
        val spec = buildJsonObject {
            put(
                "answers",
                buildJsonArray { add(buildJsonArray { accepted.forEach { add(JsonPrimitive(it)) } }) },
            )
            put("normalization", buildJsonArray { add(JsonPrimitive(normalization)) })
            if (mode == "number") put("numeric", true)
            // 后端 input 的计分点是作答组件实例 id（一个点，满分 1）。
            put("points", buildJsonArray { add(JsonPrimitive(component.id)) })
        }
        return LearnAdaptation.Adapted(
            context.item(type = "fill_blank", payload = body, scoring = ScoringSpec(rule = "per_blank", spec = spec)),
        )
    }
}
