package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import com.echinese.core.model.play.ScoringSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/*
 * 填空组件（cloze）→ 现有 fill_blank 插件。
 *
 * 后端 cloze 有两种 payload（组件 version 都是 1，只能按字段识别）：
 * - 带共享词库 bank / mode=bank / 示例空 example 的：交给 [LearnClozeBank] 转成 layout=cloze 的 payload，
 *   判分用 cloze 规则（每空一个点、示例空不计分）；见 LearnClozeBank.kt；
 * - 旧的按空候选词（没有上面这些字段）：保持原来的池化转换（多个 select 空的候选进同一个候选词区，
 *   候选不可复用；判分 per_blank），现有演示题与已发布课程的填空行为不变。
 *
 * 旧版说明：题干 `stem` 用 `{{blankId}}` 标空位（与后端 splitClozeText 同一语法）：拆成逐字 + 空槽；
 * 空槽按出现顺序编号 0..n-1，与 per_blank 的空序号一致；占位符用手工扫描（`clozeStemParts`），
 * 不用正则——安卓 ICU 不接受未配对的 `}`（CT-5 真机闪退）；
 * - select 空：候选词进候选词区（多个 select 空共用一个候选词区，候选 id 全局唯一），正确答案是 correctOptionId；
 * - input 空：空槽声明 input=true，作答存文本，acceptedAnswers + normalization 进判分；
 * - 判分：per_blank，每个空一个可接受答案数组；input 空带上自己的 normalization，与后端 cloze.ts 一致。
 *
 * 空位声明与题干占位符对不上、select 空缺正确候选、候选重复或没有可呈现文字时跳过这道题，
 * 并在每节课的转换结果里记下组件 id / type / 原因（FX-5）。换行在逐字排版里没有意义，转成一个空格。
 */
internal object LearnClozeAdapter : LearnComponentAdapter {
    override val type = "cloze"
    override val maxVersion = 1

    override fun adapt(component: ComponentInstance, context: LearnAdapterContext): LearnAdaptation {
        val payload = component.payload
        if (hasBankFields(payload)) return LearnClozeBank.adapt(payload, context)
        return adaptPooled(payload, context)
    }

    /** 新版 cloze 的字段（共享词库 bank / mode=bank / 示例空 example）。 */
    private fun hasBankFields(payload: JsonObject): Boolean {
        if (payload.containsKey("bank")) return true
        val blanks = payload["blanks"] as? JsonArray ?: return false
        return blanks.any { element ->
            val json = element as? JsonObject ?: return@any false
            json.string("mode") == "bank" || (json["example"] as? JsonPrimitive)?.booleanOrNull == true
        }
    }

    // ── 旧的按空候选词（池化） ──

    private fun adaptPooled(payload: JsonObject, context: LearnAdapterContext): LearnAdaptation {
        val stem = payload.string("stem") ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        val language = payload.string("optionsLanguage") ?: "source"
        val lang = context.uiLang()
        val rawBlanks = payload["blanks"] as? JsonArray
            ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
        if (rawBlanks.isEmpty()) return LearnAdaptation.Skipped(LearnSkipReason.MissingField)

        val declared = LinkedHashMap<String, PooledBlank>()
        for (element in rawBlanks) {
            val json = element as? JsonObject
                ?: return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            val id = json.string("id") ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
            if (declared.containsKey(id)) return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
            val blank = pooledBlankOf(json, language, lang)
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
        val blanks = mutableListOf<PooledBlank>()
        val blankIds = mutableListOf<String>()
        val candidates = mutableListOf<JsonObject>()
        val used = mutableSetOf<String>()
        for (part in clozeStemParts(text)) {
            when (part) {
                is ClozeStemPart.Text -> appendClozeChars(part.value, sentence)
                is ClozeStemPart.Blank -> {
                    val blank = declared[part.id]
                        ?: return LearnAdaptation.Skipped(LearnSkipReason.MissingField)
                    if (!used.add(part.id)) return LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure)
                    sentence += pooledBlankSentencePart(blanks.size, blank)
                    blankIds += part.id
                    if (!blank.input) {
                        blank.candidates.forEach { (candidateId, candidateText) ->
                            candidates += clozeCandidateJson(candidateId, candidateText)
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

    /** 一个旧版空位声明：input（文本作答）或 select（候选词 + 正确 id）。 */
    private data class PooledBlank(
        val input: Boolean,
        val answers: List<String>,
        val normalization: String,
        val candidates: List<Pair<String, String>> = emptyList(),
    )

    private fun pooledBlankOf(json: JsonObject, language: String, lang: LangCode): PooledBlank? =
        when (json.string("mode")) {
            "input" -> {
                val accepted = acceptedOf(json)
                if (accepted.isEmpty()) null
                else PooledBlank(
                    input = true,
                    answers = accepted,
                    normalization = clozeNormalizationOf(json.string("normalization")),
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
                else PooledBlank(
                    input = false,
                    answers = listOf(correct),
                    normalization = CLOZE_DEFAULT_NORMALIZATION,
                    candidates = candidates,
                )
            }
            else -> null
        }

    private fun pooledBlankSentencePart(index: Int, blank: PooledBlank): JsonObject = buildJsonObject {
        put("blank", index)
        if (blank.input) put("input", true)
    }
}

/** 后端 input 空位的默认文本归一化（cloze.ts 的 isBlankCorrect 缺省 trim）。 */
internal const val CLOZE_DEFAULT_NORMALIZATION = "trim"

/** 后端 textNormalizationSchema 的取值；不认识或没写时按 trim（与后端默认一致）。 */
internal fun clozeNormalizationOf(raw: String?): String =
    raw?.takeIf { it in LearnComponentAdapters.textNormalizations } ?: CLOZE_DEFAULT_NORMALIZATION

/** 空位的可接受答案：字符串数组里的非空值。 */
internal fun acceptedOf(json: JsonObject): List<String> =
    (json["acceptedAnswers"] as? JsonArray).orEmpty()
        .mapNotNull { element ->
            (element as? JsonPrimitive)?.contentOrNull?.takeIf { value -> value.isNotBlank() }
        }

/** 题干文本 → 逐字单元；换行在逐字排版里没有意义，转成空格。 */
internal fun appendClozeChars(text: String, into: MutableList<JsonObject>) {
    text.forEach { char ->
        into += buildJsonObject { put("c", if (char == '\n' || char == '\r') " " else char.toString()) }
    }
}

/** 候选词 / 词库项的插件 payload 形状（{id, render, text}）。 */
internal fun clozeCandidateJson(id: String, text: String): JsonObject = buildJsonObject {
    put("id", id)
    put("render", "text")
    put("text", text)
}
