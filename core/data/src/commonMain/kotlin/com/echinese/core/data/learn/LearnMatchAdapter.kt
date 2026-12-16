package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import com.echinese.core.model.play.ScoringSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 配对组件（match）→ 现有 match 插件（pairs 布局）。
 *
 * - 左右两列 ContentItem → 插件的 left / right（{id, render:"text", text}）；
 * - 正确配对（pairs 的 leftId / rightId）写成现有 set 规则的 answer：[[左,右],…]；
 * - partialCredit：proportional（默认）→ set 的 matched 模式（命中配对数 / 总对数，错配不额外扣分），
 *   none → all_or_nothing，与后端 match.ts 的 matchEvaluate 一致。
 *
 * 左右项必须每条都有可呈现文字（没有文字时用 imageAlt）；配对不合法（悬空 id / 一对多）时跳过这一步，
 * 并在每节课的转换结果里记下组件 id / type / 原因（FX-5）。
 *
 * 新版 match（candidates + rows，version 仍是 1）认不出来：只按字段识别新旧格式（FX-5 / CC-1），
 * 没有 left / right / pairs 但有 candidates / rows 时按「结构不认识」跳过并上报。
 */
internal object LearnMatchAdapter : LearnComponentAdapter {
    override val type = "match"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val payload = component.payload
        if (!payload.containsKey("left") && !payload.containsKey("right") && !payload.containsKey("pairs") &&
            (payload.containsKey("candidates") || payload.containsKey("rows"))
        ) {
            return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
        val language = payload.string("optionsLanguage") ?: "source"
        val lang = context.uiLang()
        val left = column(payload["left"], language, lang)
            ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val right = column(payload["right"], language, lang)
            ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val ids = (left + right).mapNotNull { it.string("id") }
        if (ids.size != left.size + right.size) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        if (ids.distinct().size != ids.size) return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        val leftIds = left.mapNotNull { it.string("id") }.toSet()
        val rightIds = right.mapNotNull { it.string("id") }.toSet()
        val pairs = (payload["pairs"] as? JsonArray).orEmpty().mapNotNull { element ->
            val json = element as? JsonObject ?: return@mapNotNull null
            val leftId = json.string("leftId") ?: return@mapNotNull null
            val rightId = json.string("rightId") ?: return@mapNotNull null
            if (leftId !in leftIds || rightId !in rightIds) return@mapNotNull null
            leftId to rightId
        }
        if (pairs.isEmpty()) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        // 后端 pairs 必须一对一；重复左项 / 右项会让 set 判分与网页端不一致。
        if (pairs.map { it.first }.distinct().size != pairs.size) {
            return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
        if (pairs.map { it.second }.distinct().size != pairs.size) {
            return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
        // 后端 match 新规则：每个左项都要有对应的 pair，否则视为不合法题目（降级跳过）。
        if (leftIds.any { leftId -> pairs.none { it.first == leftId } }) {
            return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        }
        val body = buildJsonObject {
            put("layout", "pairs")
            put("left", JsonArray(left))
            put("right", JsonArray(right))
        }
        val pointIds = left.mapNotNull { it.string("id") }
        val spec = buildJsonObject {
            put(
                "answer",
                buildJsonArray {
                    pairs.forEach { (leftId, rightId) ->
                        add(
                            buildJsonArray {
                                add(JsonPrimitive(leftId))
                                add(JsonPrimitive(rightId))
                            },
                        )
                    }
                },
            )
            put("mode", if (payload.string("partialCredit") == "none") "all_or_nothing" else "matched")
            // 后端 match 的计分点是每个左项 ct_…（按 left 顺序，每行 1 分）。
            put("points", buildJsonArray { pointIds.forEach { add(JsonPrimitive(it)) } })
        }
        return LearnAdaptation.Adapted(
            context.item(type = "match", payload = body, scoring = ScoringSpec(rule = "set", spec = spec)),
        )
    }

    /** 一列 ContentItem → 插件单元；缺 id / 没有可呈现文字时整题降级。 */
    private fun column(element: JsonElement?, language: String, lang: LangCode): List<JsonObject>? {
        val array = element as? JsonArray ?: return null
        if (array.isEmpty()) return null
        return array.map { item ->
            val json = item as? JsonObject ?: return null
            val id = json.string("id") ?: return null
            val text = contentItemText(json, language, lang) ?: return null
            buildJsonObject {
                put("id", id)
                put("render", "text")
                put("text", text)
            }
        }
    }
}
