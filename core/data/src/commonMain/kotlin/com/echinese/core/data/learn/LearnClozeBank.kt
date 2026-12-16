package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import com.echinese.core.model.play.ScoringSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/*
 * 新版 cloze（后端 cloze.ts，字段 bank / mode=bank / example）→ fill_blank 的 layout=cloze。
 *
 * - bank 是题级共享词库（最多 12 个；没被任何空引用的候选是干扰项）；bank 空从词库选，候选可复用
 *   （多个空可以选同一个词），答案字段是 correctOptionId（候选 id）；候选是 ContentItem（CC-5）：
 *   文字 / 图片媒体 URL / 音频媒体 URL / imageAlt 原样转进插件词库（纯图 / 纯音频不再跳过）；
 * - select 空保留各自的 candidates，不与词库混在一起；答案字段也是 correctOptionId；
 * - input 空保留打字作答，acceptedAnswers + normalization 进判分；
 * - 示例空（example: true）不计分、不编号，答案按 content 可见：预填文字写进插件 payload 的 prefill，
 *   只有示例空的答案会进 payload；非示例空的答案只进判分 spec；
 * - 判分：cloze 规则，每空一个点（pointId = 空 id），示例空不进 answers / points；
 * - 空位声明与题干占位符对不上、候选 id 整题重复、答案不在候选 / 词库里、没有非示例空时跳过这一步，
 *   并记下组件 id / type / 原因（FX-5）。
 */
internal object LearnClozeBank {
    /** 后端 bank 最多 12 个候选。 */
    private const val MAX_BANK = 12

    private const val MODE_INPUT = "input"
    private const val MODE_SELECT = "select"
    private const val MODE_BANK = "bank"

    fun adapt(payload: JsonObject, context: LearnAdapterContext): LearnAdaptation = try {
        val converted = converted(payload, context)
        LearnAdaptation.Adapted(
            context.item(
                type = "fill_blank",
                payload = converted.body,
                scoring = ScoringSpec(rule = "cloze", spec = converted.spec),
            ),
        )
    } catch (skip: ClozeSkip) {
        LearnAdaptation.Skipped(skip.reason)
    }

    /** 一条新版 cloze 的解析结果：插件 payload 与判分 spec 一起产出。 */
    private data class Converted(
        val body: JsonObject,
        val spec: JsonObject,
    )

    private fun converted(payload: JsonObject, context: LearnAdapterContext): Converted {
        val stem = payload.string("stem") ?: skip(LearnSkipReason.MissingField)
        val language = payload.string("optionsLanguage") ?: "source"
        val lang = context.uiLang()
        val globalCandidateIds = mutableSetOf<String>()
        val mediaUrl = context.mediaUrl
        val bank = readBank(payload, language, lang, mediaUrl, globalCandidateIds)

        val rawBlanks = payload["blanks"] as? JsonArray ?: skip(LearnSkipReason.MissingField)
        if (rawBlanks.isEmpty()) skip(LearnSkipReason.MissingField)
        val declared = LinkedHashMap<String, Blank>()
        for (element in rawBlanks) {
            val json = element as? JsonObject ?: skip(LearnSkipReason.UnknownStructure)
            val id = json.string("id") ?: skip(LearnSkipReason.MissingField)
            if (declared.containsKey(id)) skip(LearnSkipReason.UnknownStructure)
            declared[id] = readBlank(json, language, lang, mediaUrl, bank, globalCandidateIds)
        }

        val text = stem.replace("\r\n", "\n")
        val sentence = mutableListOf<JsonObject>()
        val blanks = mutableListOf<Blank>()
        val used = mutableSetOf<String>()
        for (part in clozeStemParts(text)) {
            when (part) {
                is ClozeStemPart.Text -> appendClozeChars(part.value, sentence)
                is ClozeStemPart.Blank -> {
                    val blank = declared[part.id] ?: skip(LearnSkipReason.MissingField)
                    if (!used.add(part.id)) skip(LearnSkipReason.UnknownStructure)
                    sentence += blankSentencePart(blanks.size, blank)
                    blanks += blank
                }
            }
        }
        if (blanks.isEmpty()) skip(LearnSkipReason.MissingField)
        if (used.size != declared.size) skip(LearnSkipReason.UnknownStructure)
        // 判分 spec 按后端 scoringPoints 的顺序：blanks 声明顺序（不是题干占位符顺序）。
        val graded = declared.values.filter { !it.example }
        if (graded.isEmpty()) skip(LearnSkipReason.MissingField)

        val body = buildJsonObject {
            put("layout", "cloze")
            put("sentence", JsonArray(sentence))
            // 词库只给需要从它选的空用；只有示例空引用词库时，示例空已经带预填文字，不必展示词库。
            if (graded.any { it.mode == MODE_BANK }) {
                put("bank", buildJsonArray { bank.forEach { add(it.json) } })
            }
        }
        val spec = buildJsonObject {
            put(
                "answers",
                buildJsonObject {
                    graded.forEach { blank ->
                        put(
                            blank.id,
                            buildJsonArray { blank.answers.forEach { add(JsonPrimitive(it)) } },
                        )
                    }
                },
            )
            if (graded.any { it.mode == MODE_INPUT }) {
                put(
                    "normalization",
                    buildJsonObject {
                        graded.filter { it.mode == MODE_INPUT }.forEach { blank ->
                            put(blank.id, JsonPrimitive(blank.normalization ?: CLOZE_DEFAULT_NORMALIZATION))
                        }
                    },
                )
            }
            val choiceBlanks = graded.filter { it.mode != MODE_INPUT }
            if (choiceBlanks.isNotEmpty()) {
                put(
                    "candidates",
                    buildJsonObject {
                        choiceBlanks.forEach { blank ->
                            val ids = if (blank.mode == MODE_BANK) {
                                bank.map { it.id }
                            } else {
                                blank.candidates.map { it.id }
                            }
                            put(blank.id, buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } })
                        }
                    },
                )
            }
            // CT-9：每个非示例空一个计分点，pointId = 空 id（bl_…），示例空不计。
            put("points", buildJsonArray { graded.forEach { add(JsonPrimitive(it.id)) } })
        }
        return Converted(body, spec)
    }

    // ── 词库与空位解析 ──

    private data class BankCandidate(val id: String, val label: String, val json: JsonObject)

    /** 一个空位声明：mode = input / select / bank；[answers] 只给非示例空，[prefill] 只给示例空。 */
    private data class Blank(
        val id: String,
        val mode: String,
        val example: Boolean,
        val answers: List<String>,
        val normalization: String?,
        val prefill: String?,
        val candidates: List<BankCandidate> = emptyList(),
    )

    /** 题级共享词库：最多 12 个、id 唯一、每项都要有可呈现内容；候选 id 记进整题唯一集合。 */
    private fun readBank(
        payload: JsonObject,
        language: String,
        lang: LangCode,
        mediaUrl: (String) -> String,
        globalCandidateIds: MutableSet<String>,
    ): List<BankCandidate> {
        val element = payload["bank"] ?: return emptyList()
        val array = element as? JsonArray ?: skip(LearnSkipReason.UnknownStructure)
        if (array.size > MAX_BANK) skip(LearnSkipReason.UnknownStructure)
        return array.map { item ->
            val json = item as? JsonObject ?: skip(LearnSkipReason.UnknownStructure)
            val id = json.string("id") ?: skip(LearnSkipReason.MissingField)
            if (!globalCandidateIds.add(id)) skip(LearnSkipReason.UnknownStructure)
            bankCandidate(id, json, language, lang, mediaUrl)
        }
    }

    private fun readBlank(
        json: JsonObject,
        language: String,
        lang: LangCode,
        mediaUrl: (String) -> String,
        bank: List<BankCandidate>,
        globalCandidateIds: MutableSet<String>,
    ): Blank {
        val id = json.string("id") ?: skip(LearnSkipReason.MissingField)
        val mode = json.string("mode") ?: skip(LearnSkipReason.MissingField)
        val example = (json["example"] as? JsonPrimitive)?.booleanOrNull == true
        return when (mode) {
            MODE_INPUT -> {
                val accepted = acceptedOf(json)
                if (accepted.isEmpty()) skip(LearnSkipReason.MissingField)
                if (example) {
                    Blank(
                        id = id,
                        mode = mode,
                        example = true,
                        answers = emptyList(),
                        normalization = null,
                        prefill = accepted.first().trim(),
                    )
                } else {
                    Blank(
                        id = id,
                        mode = mode,
                        example = false,
                        answers = accepted,
                        normalization = clozeNormalizationOf(json.string("normalization")),
                        prefill = null,
                    )
                }
            }
            MODE_SELECT -> {
                val candidates = readSelectCandidates(json["candidates"], language, lang, mediaUrl, globalCandidateIds)
                val correct = json.string("correctOptionId") ?: skip(LearnSkipReason.MissingField)
                val answer = candidates.firstOrNull { it.id == correct } ?: skip(LearnSkipReason.UnknownStructure)
                if (example) {
                    Blank(id, mode, true, emptyList(), null, answer.label, candidates)
                } else {
                    Blank(id, mode, false, listOf(correct), null, null, candidates)
                }
            }
            MODE_BANK -> {
                if (bank.isEmpty()) skip(LearnSkipReason.MissingField)
                val correct = json.string("correctOptionId") ?: skip(LearnSkipReason.MissingField)
                val answer = bank.firstOrNull { it.id == correct } ?: skip(LearnSkipReason.UnknownStructure)
                if (example) {
                    Blank(id, mode, true, emptyList(), null, answer.label)
                } else {
                    Blank(id, mode, false, listOf(correct), null, null)
                }
            }
            else -> skip(LearnSkipReason.UnknownStructure)
        }
    }

    /** select 空自己的候选：至少 2 个、id 在整题内唯一、每项都要有可呈现内容。 */
    private fun readSelectCandidates(
        element: kotlinx.serialization.json.JsonElement?,
        language: String,
        lang: LangCode,
        mediaUrl: (String) -> String,
        globalCandidateIds: MutableSet<String>,
    ): List<BankCandidate> {
        val array = element as? JsonArray ?: skip(LearnSkipReason.MissingField)
        if (array.size < 2) skip(LearnSkipReason.MissingField)
        return array.map { item ->
            val json = item as? JsonObject ?: skip(LearnSkipReason.UnknownStructure)
            val id = json.string("id") ?: skip(LearnSkipReason.MissingField)
            if (!globalCandidateIds.add(id)) skip(LearnSkipReason.UnknownStructure)
            bankCandidate(id, json, language, lang, mediaUrl)
        }
    }

    /** 一个 ContentItem 候选 → 插件内容项 JSON + 示例空预填用的文字标签。 */
    private fun bankCandidate(
        id: String,
        json: JsonObject,
        language: String,
        lang: LangCode,
        mediaUrl: (String) -> String,
    ): BankCandidate {
        val item = contentItemJson(json, language, lang, mediaUrl) ?: skip(LearnSkipReason.MissingField)
        val label = item.string("text") ?: item.string("imageAlt") ?: id
        return BankCandidate(id, label, item)
    }

    private fun blankSentencePart(index: Int, blank: Blank): JsonObject = buildJsonObject {
        put("blank", index)
        put("id", blank.id)
        put("mode", blank.mode)
        if (blank.example) {
            put("example", true)
            blank.prefill?.let { put("prefill", it) }
        }
        if (blank.candidates.isNotEmpty()) {
            put(
                "candidates",
                buildJsonArray { blank.candidates.forEach { add(it.json) } },
            )
        }
    }

    private class ClozeSkip(val reason: LearnSkipReason) : Exception()

    private fun skip(reason: LearnSkipReason): Nothing = throw ClozeSkip(reason)
}
