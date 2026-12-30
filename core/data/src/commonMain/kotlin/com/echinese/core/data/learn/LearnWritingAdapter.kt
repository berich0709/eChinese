package com.echinese.core.data.learn

import com.echinese.core.model.play.ScoringSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/*
 * 主观写作组件（writing@1，对齐 Web packages/edu/components/src/views/writing.tsx）→ writing_prompt 插件。
 *
 * - 支持 mode = sentence | essay，countUnit = char | word，可选 minCount / maxCount / referenceAnswer / rubric；
 * - 判分走内置 teacher 规则（提交后进入已提交态，不误判错题、不进课末错题重做，立即展示评分维度与参考范文供自评）。
 */
internal object LearnWritingAdapter : LearnComponentAdapter {
    override val type = "writing"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val payload = component.payload
        val mode = payload.string("mode") ?: "essay"
        if (mode != "sentence" && mode != "essay") {
            return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
        val countUnit = payload.string("countUnit") ?: "char"
        if (countUnit != "char" && countUnit != "word") {
            return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
        val minCount = (payload["minCount"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.takeIf { it > 0 }
        val maxCount = (payload["maxCount"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.takeIf { it > 0 }
        val referenceAnswer = payload.string("referenceAnswer")
        val rawRubric = (payload["rubric"] as? JsonArray).orEmpty()
        val rubricJson = buildJsonArray {
            for (el in rawRubric) {
                val obj = el as? JsonObject ?: continue
                val rid = obj.string("id") ?: continue
                val name = localized(obj["name"]) ?: continue
                val maxScore = (obj["maxScore"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0
                add(
                    buildJsonObject {
                        put("id", rid)
                        put("name", localizedJson(name))
                        if (maxScore > 0) put("maxScore", maxScore)
                    },
                )
            }
        }
        val body = buildJsonObject {
            put("mode", mode)
            put("countUnit", countUnit)
            if (minCount != null) put("minCount", minCount)
            if (maxCount != null) put("maxCount", maxCount)
            if (referenceAnswer != null) put("referenceAnswer", referenceAnswer)
            if (rubricJson.isNotEmpty()) put("rubric", rubricJson)
        }
        val spec = buildJsonObject {
            put("points", buildJsonArray { add(JsonPrimitive(component.id)) })
        }
        return LearnAdaptation.Adapted(
            context.item(
                type = "writing_prompt",
                payload = body,
                scoring = ScoringSpec(rule = "teacher", spec = spec),
            ),
        )
    }
}
