package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import com.echinese.core.model.play.ScoringSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/*
 * 排序组件（order）→ 现有 reorder 插件。
 *
 * - tokens → 插件候选词（{id, render:"text", text}）；少于 2 个 / id 重复 / 缺文字时跳过并给出原因（FX-5）；
 * - correctOrder → order 规则的 answers（一种正确顺序）；
 * - partialCredit：position（默认）→ partialCredit=position（位置正确数 / 槽位数），
 *   none → partialCredit=none（完全命中才给分），与后端 order.ts 的 orderEvaluate 一致。
 *
 * 有干扰词块（tokens 多于 correctOrder）时照插件现有行为展示；后端发布检查保证正确顺序覆盖全部词块。
 */
internal object LearnOrderAdapter : LearnComponentAdapter {
    override val type = "order"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val payload = component.payload
        val language = payload.string("optionsLanguage") ?: "source"
        val lang = context.uiLang()
        val rawTokens = payload["tokens"] as? JsonArray
            ?: return LearnAdaptation.Skipped(
                if (payload.containsKey("tokens")) LearnSkipReason.UnknownStructure else LearnSkipReason.MissingField,
            )
        if (rawTokens.size < 2) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val tokens = rawTokens.map { element ->
            val json = element as? JsonObject
                ?: return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            val id = json.string("id") ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            val text = contentItemText(json, language, lang)
                ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            id to text
        }
        if (tokens.map { it.first }.distinct().size != tokens.size) {
            return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
        val ids = tokens.map { it.first }.toSet()
        val correct = (payload["correctOrder"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        if (correct.isEmpty() || correct.size > tokens.size) {
            return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        }
        if (correct.distinct().size != correct.size) {
            return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
        if (correct.any { it !in ids }) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val body = buildJsonObject {
            put(
                "tokens",
                buildJsonArray {
                    tokens.forEach { (id, text) ->
                        add(
                            buildJsonObject {
                                put("id", id)
                                put("render", "text")
                                put("text", text)
                            },
                        )
                    }
                },
            )
        }
        val spec = buildJsonObject {
            put(
                "answers",
                buildJsonArray {
                    add(buildJsonArray { correct.forEach { add(JsonPrimitive(it)) } })
                },
            )
            put("partialCredit", if (payload.string("partialCredit") == "none") "none" else "position")
            // 后端 order 的计分点是作答组件实例 id（整题一个点，满分 = 顺序槽位数）。
            put("points", buildJsonArray { add(JsonPrimitive(component.id)) })
        }
        return LearnAdaptation.Adapted(
            context.item(type = "reorder", payload = body, scoring = ScoringSpec(rule = "order", spec = spec)),
        )
    }
}
