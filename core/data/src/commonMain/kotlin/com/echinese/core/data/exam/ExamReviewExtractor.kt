package com.echinese.core.data.exam

import com.echinese.core.data.learn.ComponentInstance
import com.echinese.core.data.learn.GroupDocument
import com.echinese.core.data.learn.InstructionDocument
import com.echinese.core.data.learn.LearnLabels
import com.echinese.core.data.learn.QuestionDocument
import com.echinese.core.data.learn.StemDocument
import com.echinese.core.data.learn.optionText
import com.echinese.core.data.learn.string
import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/*
 * 回看卷（review.json）解析器：提取每道题的题干摘要、正确答案文案、解析与整部录音原文。
 */

/** 回看卷（review.json）里提取出的单题解析详情。 */
data class ExamReviewQuestionDetail(
    val questionId: String,
    val promptText: String,
    val answerSummary: String,
    val explanation: LocalizedText,
    val transcript: String? = null,
    val rubricTitles: Map<String, LocalizedText> = emptyMap(),
)

/** 从回看卷（review.json）提取每道题的题干摘要、正确答案文本、解析与录音原文。 */
fun extractExamReviewDetails(
    reviewJson: JsonObject,
    lang: LangCode,
): Map<String, ExamReviewQuestionDetail> {
    val doc = runCatching {
        EJson.decodeFromJsonElement(ExamPaperDocument.serializer(), reviewJson)
    }.getOrNull() ?: return emptyMap()
    val result = LinkedHashMap<String, ExamReviewQuestionDetail>()
    for (part in doc.parts) {
        val transcripts = part.recording?.transcripts.orEmpty()
        for (sec in part.sections) {
            for (item in sec.items) {
                val questions = when (item) {
                    is QuestionDocument -> listOf(item)
                    is GroupDocument -> item.questions
                    else -> emptyList()
                }
                for (q in questions) {
                    result[q.id] = ExamReviewQuestionDetail(
                        questionId = q.id,
                        promptText = promptSummaryOf(q, lang),
                        answerSummary = answerSummaryOf(q.answer, lang),
                        explanation = normalizeLocalizedText(q.explanation),
                        transcript = transcripts[q.id] ?: transcripts[sec.id],
                        rubricTitles = extractRubricTitles(q.answer.payload),
                    )
                }
            }
        }
    }
    return result
}

internal fun examInstructionOf(stem: StemDocument?): LocalizedText? = when (val inst = stem?.instruction) {
    is InstructionDocument.Key -> LearnLabels.instruction(inst.key)
    is InstructionDocument.Text -> normalizeLocalizedText(inst.text).takeIf { it.values.isNotEmpty() }
    null -> null
}

private fun promptSummaryOf(q: QuestionDocument, lang: LangCode): String {
    val contentBody = (q.stem?.content?.payload?.get("body") as? JsonObject)
        ?.let { runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), it) }.getOrNull() }
        ?.let(::normalizeLocalizedText)
        ?.get(lang)
        ?.trim()
        .orEmpty()
    if (contentBody.isNotEmpty()) return contentBody
    val matText = q.materials.firstNotNullOfOrNull { m ->
        (m.payload["body"] as? JsonObject)
            ?.let { runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), it) }.getOrNull() }
            ?.let(::normalizeLocalizedText)
            ?.get(lang)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }
    return matText ?: examInstructionOf(q.stem)?.get(lang).orEmpty()
}

private fun answerSummaryOf(answer: ComponentInstance, lang: LangCode): String {
    val payload = answer.payload
    val optLang = payload.string("optionsLanguage") ?: "source"
    return when (answer.type) {
        "choice" -> {
            val options = (payload["options"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            val byId = options.associateBy { it.string("id").orEmpty() }
            val ids = (payload["correctOptionIds"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ids.mapNotNull { id -> byId[id]?.let { optionText(it, optLang, lang) } ?: id }.joinToString(" / ")
        }
        "input" -> (payload["acceptedAnswers"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.joinToString(" / ")
        "order" -> {
            val tokens = (payload["tokens"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
                .associateBy { it.string("id").orEmpty() }
            (payload["correctOrder"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                .mapNotNull { id -> tokens[id]?.let { optionText(it, optLang, lang) } ?: id }
                .joinToString("")
        }
        "cloze" -> clozeAnswerSummary(payload, optLang, lang)
        "match" -> matchAnswerSummary(payload, optLang, lang)
        else -> ""
    }
}

private fun clozeAnswerSummary(payload: JsonObject, optLang: String, lang: LangCode): String {
    val bank = (payload["bank"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        .associateBy { it.string("id").orEmpty() }
    return (payload["blanks"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        .filter { (it["example"] as? JsonPrimitive)?.booleanOrNull != true }
        .mapNotNull { b ->
            when (b.string("mode")) {
                "input" -> (b["acceptedAnswers"] as? JsonArray)?.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }
                "bank" -> b.string("correctOptionId")?.let { id -> bank[id]?.let { optionText(it, optLang, lang) } ?: id }
                "select" -> {
                    val cands = (b["candidates"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
                        .associateBy { it.string("id").orEmpty() }
                    b.string("correctOptionId")?.let { id -> cands[id]?.let { optionText(it, optLang, lang) } ?: id }
                }
                else -> null
            }
        }.joinToString(" · ")
}

private fun matchAnswerSummary(payload: JsonObject, optLang: String, lang: LangCode): String {
    val cands = (payload["candidates"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        .associateBy { it.string("id").orEmpty() }
    return (payload["rows"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        .filter { (it["example"] as? JsonPrimitive)?.booleanOrNull != true }
        .mapNotNull { r ->
            val left = optionText(r, optLang, lang) ?: r.string("id") ?: return@mapNotNull null
            val cid = r.string("correctCandidateId") ?: return@mapNotNull null
            val right = cands[cid]?.let { optionText(it, optLang, lang) } ?: cid
            "$left → $right"
        }.joinToString("; ")
}

private fun extractRubricTitles(payload: JsonObject): Map<String, LocalizedText> {
    val rubricObj = payload["rubric"] as? JsonObject
    val items = ((rubricObj?.get("items") ?: payload["rubricItems"] ?: payload["rubric"]) as? JsonArray).orEmpty()
    if (items.isEmpty()) return emptyMap()
    val out = LinkedHashMap<String, LocalizedText>()
    for (el in items) {
        val obj = el as? JsonObject ?: continue
        val id = obj.string("id")?.takeIf { it.isNotBlank() } ?: continue
        val titleObj = (obj["title"] ?: obj["label"]) as? JsonObject
        val text = titleObj?.let {
            runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), it) }.getOrNull()
        }?.let(::normalizeLocalizedText) ?: LocalizedText.Empty
        if (text.values.isNotEmpty()) out[id] = text
    }
    return out
}
