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
 * 填空组件（cloze）→ 现有 fill_blank 插件。
 *
 * - 题干 `stem` 用 `{{blankId}}` 标空位（与后端 splitClozeText 同一语法）：拆成逐字 + 空槽；
 *   空槽按出现顺序编号 0..n-1，与 per_blank 的空序号一致；占位符用手工扫描（`clozeStemParts`），
 *   不用正则——安卓 ICU 不接受未配对的 `}`（CT-5 真机闪退）；
 * - select 空：候选词进候选词区（多个 select 空共用一个候选词区，候选 id 全局唯一），
 *   正确答案是 correctOptionId；
 * - input 空：空槽声明 input=true，作答存文本，acceptedAnswers + normalization 进判分；
 * - 判分：per_blank，每个空一个可接受答案数组；input 空带上自己的 normalization，与后端 cloze.ts 一致。
 *
 * 空位声明与题干占位符对不上、select 空缺正确候选、候选重复或没有可呈现文字时跳过这道题，
 * 并在每节课的转换结果里记下组件 id / type / 原因（FX-5）。换行在逐字排版里没有意义，转成一个空格。
 *
 * 新版 cloze（共享词库 bank / mode=bank / example 空，version 仍是 1）认不出来：只按字段识别新旧格式
 * （FX-5 / CC-2），出现这些字段时按「结构不认识」跳过并上报，避免把示例空当普通空判分。
 */
internal object LearnClozeAdapter : LearnComponentAdapter {
    override val type = "cloze"
    override val maxVersion = 1

    private const val DEFAULT_NORMALIZATION = "trim"

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val payload = component.payload
        if (usesNewFormat(payload)) return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        val stem = payload.string("stem") ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val language = payload.string("optionsLanguage") ?: "source"
        val lang = context.uiLang()
        val rawBlanks = payload["blanks"] as? JsonArray
            ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        if (rawBlanks.isEmpty()) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)

        val declared = LinkedHashMap<String, ClozeBlank>()
        for (element in rawBlanks) {
            val json = element as? JsonObject
                ?: return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            val id = json.string("id") ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            if (declared.containsKey(id)) return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            val blank = blankOf(json, language, lang)
                ?: return LearnAdaptation.Skipped(
                    when (json.string("mode")) {
                        null, "input", "select" -> LearnSkipReason.MissingField
                        else -> LearnSkipReason.UnknownStructure
                    },
                )
            declared[id] = blank
        }

        val text = stem.replace("\r\n", "\n")
        val sentence = mutableListOf<JsonObject>()
        val blanks = mutableListOf<ClozeBlank>()
        val blankIds = mutableListOf<String>()
        val candidates = mutableListOf<JsonObject>()
        val used = mutableSetOf<String>()
        for (part in clozeStemParts(text)) {
            when (part) {
                is ClozeStemPart.Text -> appendChars(part.value, sentence)
                is ClozeStemPart.Blank -> {
                    val blank = declared[part.id]
                        ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
                    if (!used.add(part.id)) return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
                    sentence += blankSentencePart(blanks.size, blank)
                    blankIds += part.id
                    if (!blank.input) {
                        blank.candidates.forEach { (candidateId, candidateText) ->
                            candidates += candidateJson(candidateId, candidateText)
                        }
                    }
                    blanks += blank
                }
            }
        }
        if (blanks.isEmpty()) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        if (used.size != declared.size) return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        val candidateIds = candidates.mapNotNull { it.string("id") }
        if (candidateIds.distinct().size != candidateIds.size) {
            return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
        }
        if (candidates.size < blanks.count { !it.input }) {
            return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        }

        val body = buildJsonObject {
            put("sentence", JsonArray(sentence))
            if (candidates.isNotEmpty()) put("candidates", JsonArray(candidates))
        }
        val spec = buildJsonObject {
            put(
                "answers",
                buildJsonArray {
                    blanks.forEach { blank ->
                        add(buildJsonArray { blank.answers.forEach { add(JsonPrimitive(it)) } })
                    }
                },
            )
            put(
                "normalization",
                buildJsonArray { blanks.forEach { add(JsonPrimitive(it.normalization)) } },
            )
            // 后端 cloze 的计分点是每个空位 bl_…（与 answers 同序）。
            put("points", buildJsonArray { blankIds.forEach { add(JsonPrimitive(it)) } })
        }
        return LearnAdaptation.Adapted(
            context.item(type = "fill_blank", payload = body, scoring = ScoringSpec(rule = "per_blank", spec = spec)),
        )
    }

    /** 新版 cloze 的字段（共享词库 bank / mode=bank / 示例空 example）：当前适配器不认识，整题跳过。 */
    private fun usesNewFormat(payload: JsonObject): Boolean {
        if (payload.containsKey("bank")) return true
        val blanks = payload["blanks"] as? JsonArray ?: return false
        return blanks.any { element ->
            val json = element as? JsonObject ?: return@any false
            json.string("mode") == "bank" || (json["example"] as? JsonPrimitive)?.contentOrNull == "true"
        }
    }

    /** 一个空位声明：input（文本作答）或 select（候选词 + 正确 id）。 */
    private data class ClozeBlank(
        val input: Boolean,
        val answers: List<String>,
        val normalization: String,
        val candidates: List<Pair<String, String>> = emptyList(),
    )

    private fun blankOf(json: JsonObject, language: String, lang: LangCode): ClozeBlank? =
        when (json.string("mode")) {
            "input" -> {
                val accepted = (json["acceptedAnswers"] as? JsonArray).orEmpty()
                    .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { value -> value.isNotBlank() } }
                if (accepted.isEmpty()) null
                else ClozeBlank(
                    input = true,
                    answers = accepted,
                    normalization = normalizationOf(json.string("normalization")),
                )
            }
            "select" -> {
                val candidates = (json["candidates"] as? JsonArray).orEmpty().mapNotNull { element ->
                    val item = element as? JsonObject ?: return@mapNotNull null
                    val id = item.string("id") ?: return@mapNotNull null
                    val text = contentItemText(item, language, lang) ?: return@mapNotNull null
                    id to text
                }
                val correct = json.string("correctOptionId") ?: return null
                if (candidates.size < 2 || candidates.none { it.first == correct }) null
                else ClozeBlank(
                    input = false,
                    answers = listOf(correct),
                    normalization = DEFAULT_NORMALIZATION,
                    candidates = candidates,
                )
            }
            else -> null
        }

    private fun normalizationOf(raw: String?): String =
        raw?.takeIf { it in LearnComponentAdapters.textNormalizations } ?: DEFAULT_NORMALIZATION

    private fun blankSentencePart(index: Int, blank: ClozeBlank): JsonObject = buildJsonObject {
        put("blank", index)
        if (blank.input) put("input", true)
    }

    private fun candidateJson(id: String, text: String): JsonObject = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
    }

    /** 题干文本 → 逐字单元；换行在逐字排版里没有意义，转成空格。 */
    private fun appendChars(text: String, into: MutableList<JsonObject>) {
        text.forEach { char ->
            into += buildJsonObject { put("c", if (char == '\n' || char == '\r') " " else char.toString()) }
        }
    }
}
