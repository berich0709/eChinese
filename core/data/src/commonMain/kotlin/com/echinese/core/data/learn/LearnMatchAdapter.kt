package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import com.echinese.core.model.play.ScoringSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 配对组件（match）→ match 插件，按字段识别新旧两种布局（后端 version 都是 1）。
 *
 * 新版（有 candidates + rows）：payload 转成 layout=rows：
 * - candidates / rows 的 ContentItem 转成插件单元：文字 / 图片媒体 URL / 音频媒体 URL / imageAlt
 *   原样透传（CC-5 多模态渲染），纯图 / 纯音频的候选与行不再按缺字段跳过；
 * - 候选列默认打乱（后端缺省 shuffleCandidates = true），种子 = 题 id（同一题顺序稳定），
 *   并避开候选列恰与非示例行正确候选逐位对齐的排列；shuffleCandidates = false 时保持作者顺序；
 * - rows 里只有示例行保留 correctCandidateId（预填答案、不计分、不编号）；非示例行的正确答案写进判分 spec，
 *   不出现在插件 payload 里；
 * - 判分：per_row 规则，每个非示例行一个计分点（pointId = 行 id），示例行不计；
 *   partialCredit：proportional（默认）→ 按行比例；none → 全对才得分；
 * - 同一候选可以被多行选中（候选可复用），没被引用的候选是干扰项。
 *
 * 旧版（left / right / pairs）：保持 1 对 1 配对，转成 pairs 布局；判分仍用 set 规则
 * （proportional → matched，none → all_or_nothing）。
 *
 * 左右项 / 候选 / 行每条都要有可呈现内容（文字 / 图片 / 音频至少一种；纯 imageAlt 不算）；
 * 配对不合法（悬空 id / 一对多 / 行缺答案）时跳过这一步，并在每节课的转换结果里记下组件 id / type / 原因（FX-5）。
 */
internal object LearnMatchAdapter : LearnComponentAdapter {
    override val type = "match"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val payload = component.payload
        // 新版按字段识别：candidates + rows 同时存在就是新布局；否则走旧 1 对 1（left / right / pairs）。
        if (payload.containsKey("candidates") && payload.containsKey("rows")) {
            return rows(payload, context)
        }
        return pairs(payload, context)
    }

    // ── 新版：candidates + rows ──

    private fun rows(payload: JsonObject, context: LearnAdapterContext): LearnAdaptation {
        val language = payload.string("optionsLanguage") ?: "source"
        val lang = context.uiLang()
        val rawCandidates = payload["candidates"] as? JsonArray
            ?: return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        val rawRows = payload["rows"] as? JsonArray
            ?: return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        if (rawCandidates.isEmpty() || rawRows.isEmpty()) {
            return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        }
        val candidateItems = mutableListOf<JsonObject>()
        val candidateIds = mutableListOf<String>()
        for (element in rawCandidates) {
            val json = element as? JsonObject
                ?: return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            val id = json.string("id") ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            val item = itemJson(json, language, lang, context.mediaUrl)
                ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            if (id in candidateIds) return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            candidateIds += id
            candidateItems += item
        }
        val candidateSet = candidateIds.toSet()
        val rows = mutableListOf<RowDef>()
        for (element in rawRows) {
            val json = element as? JsonObject
                ?: return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            val id = json.string("id") ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            val item = itemJson(json, language, lang, context.mediaUrl)
                ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            val example = (json["example"] as? JsonPrimitive)?.booleanOrNull == true
            val correct = json.string("correctCandidateId")
            if (correct != null && correct !in candidateSet) {
                return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            }
            // 示例行必须带答案（预填）；非示例行的答案可以缺省，下面还会再检查一遍计分行。
            if (example && correct == null) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            if (rows.any { it.id == id }) return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            rows += RowDef(id, example, correct, item)
        }
        val graded = rows.filter { !it.example }
        if (graded.isEmpty()) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        if (graded.any { it.correct == null }) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        // F1 / CC-1 评审：候选默认打乱，种子 = 题 id（同一题顺序稳定），避开「与非示例行正确候选逐位对齐」。
        val noShuffle = (payload["shuffleCandidates"] as? JsonPrimitive)?.booleanOrNull == false
        val shownCandidates = if (noShuffle) {
            candidateItems
        } else {
            LearnSeededShuffle.shuffle(candidateItems, context.itemId) { candidate ->
                alignedWithRows(candidate, rows)
            }
        }
        val body = buildJsonObject {
            put("layout", "rows")
            put("candidates", JsonArray(shownCandidates))
            put(
                "rows",
                buildJsonArray {
                    rows.forEach { row ->
                        add(
                            buildJsonObject {
                                row.json.forEach { (key, value) -> put(key, value) }
                                if (row.example) {
                                    put("example", true)
                                    put("correctCandidateId", row.correct)
                                }
                            },
                        )
                    }
                },
            )
        }
        val spec = buildJsonObject {
            // answers 只列计分行（与 points 同序）；同一候选可被多行共用。
            put(
                "answers",
                buildJsonObject {
                    graded.forEach { row -> put(row.id, JsonPrimitive(row.correct.orEmpty())) }
                },
            )
            put("candidates", buildJsonArray { candidateIds.forEach { add(JsonPrimitive(it)) } })
            put("partialCredit", if (payload.string("partialCredit") == "none") "none" else "proportional")
            // CT-9：每个非示例行一个计分点，pointId = 行 id。
            put("points", buildJsonArray { graded.forEach { add(JsonPrimitive(it.id)) } })
        }
        return LearnAdaptation.Adapted(
            context.item(type = "match", payload = body, scoring = ScoringSpec(rule = "per_row", spec = spec)),
        )
    }

    private data class RowDef(
        val id: String,
        val example: Boolean,
        val correct: String?,
        val json: JsonObject,
    )

    /**
     * 候选列显示顺序是否恰与非示例行的正确候选逐位对齐（非示例行 >= 2）；
     * 对齐时学习者逐行配对即全对，需要继续重排（与后端 isAlignedWithRows 一致）。
     */
    private fun alignedWithRows(candidates: List<JsonObject>, rows: List<RowDef>): Boolean {
        val graded = rows.filter { !it.example }
        if (graded.size < 2) return false
        for (index in graded.indices) {
            val row = graded[index]
            val correct = row.correct ?: return false
            val displayed = candidates.getOrNull(index) ?: return false
            if (displayed.string("id") != correct) return false
        }
        return true
    }

    // ── 旧版：left / right / pairs（1 对 1）──

    private fun pairs(payload: JsonObject, context: LearnAdapterContext): LearnAdaptation {
        val language = payload.string("optionsLanguage") ?: "source"
        val lang = context.uiLang()
        val left = column(payload["left"], language, lang, context.mediaUrl)
            ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val right = column(payload["right"], language, lang, context.mediaUrl)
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
    private fun column(
        element: JsonElement?,
        language: String,
        lang: LangCode,
        mediaUrl: (String) -> String,
    ): List<JsonObject>? {
        val array = element as? JsonArray ?: return null
        if (array.isEmpty()) return null
        return array.map { item ->
            val json = item as? JsonObject ?: return null
            val id = json.string("id") ?: return null
            itemJson(json, language, lang, mediaUrl) ?: return null
        }
    }

    /** 一个 ContentItem → 插件单元 JSON：文字 / 图片 / 音频 / imageAlt 原样透传（见 LearnContentItem.kt）。 */
    private fun itemJson(
        json: JsonObject,
        language: String,
        lang: LangCode,
        mediaUrl: (String) -> String,
    ): JsonObject? = contentItemJson(json, language, lang, mediaUrl)
}
