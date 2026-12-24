package com.echinese.feature.exam.hall

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.exam.extractExamReviewDetails
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.Skill
import com.echinese.feature.exam.prep.loadOrNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal enum class ReviewOutcome { Correct, Partial, Incorrect, Unanswered }

internal data class ReviewRubricItemUi(
    val rubricItemId: String,
    val title: LocalizedText,
    val score: Double,
    val maxScore: Double,
)

internal data class ReviewQuestionUi(
    val number: Int,
    val partIndex: Int,
    val partKind: String,
    val itemId: String,
    val pointId: String,
    val instruction: LocalizedText?,
    val stemLines: List<String>,
    val options: List<String>,
    val answerSummary: String? = null,
    val transcriptLines: List<String>,
    val explanation: LocalizedText?,
    val outcome: ReviewOutcome,
    val score: Double? = null,
    val maxScore: Double? = null,
    val gradingSource: String = "auto",
    val teacherFeedback: String? = null,
    val rubricBreakdown: List<ReviewRubricItemUi> = emptyList(),
)

internal data class AttemptReviewUiState(
    val loaded: Boolean = false,
    val title: LocalizedText = LocalizedText.Empty,
    val level: Int = 1,
    val attemptId: String? = null,
    val questions: List<ReviewQuestionUi> = emptyList(),
)

internal suspend fun loadAttemptReviewState(
    repos: Repositories,
    paperId: String,
    attemptId: String? = null,
    lang: LangCode = repos.settings.settings.value.explainLang,
): AttemptReviewUiState {
    val resolvedAttemptId = attemptId?.takeIf { it.isNotBlank() } ?: findLatestCloudAttemptId(repos, paperId)
    if (resolvedAttemptId != null && repos.examApi != null) {
        val cloudState = loadCloudAttemptReview(repos, resolvedAttemptId, lang)
        if (cloudState != null) return cloudState
    }

    val content = loadOrNull { repos.courses.paper(paperId) }
        ?: return AttemptReviewUiState(loaded = true, attemptId = resolvedAttemptId)
    val states = loadOrNull { repos.study.knowledgeStates().firstOrNull() }.orEmpty()
    val summary = loadOrNull { repos.courses.papers() }?.firstOrNull { it.id == paperId }
    val weakSet = summary?.lastResult?.weakPointIds.orEmpty().toSet()
    val hasResult = summary?.lastResult != null

    var num = 0
    val questions = buildList {
        content.parts.forEachIndexed { pIdx, part ->
            part.groups.forEach { group ->
                val transcript = group.material?.lines.orEmpty().mapNotNull { line ->
                    line.sentence.text.trim().takeIf { it.isNotEmpty() }
                }
                group.items.forEach { item ->
                    num += 1
                    val ks = states[item.primaryPointId]
                    val outcome = when {
                        item.primaryPointId in weakSet -> ReviewOutcome.Incorrect
                        ks != null && ks.mastery >= 0.7 -> ReviewOutcome.Correct
                        ks != null && ks.mastery >= 0.35 -> ReviewOutcome.Partial
                        ks != null -> ReviewOutcome.Incorrect
                        hasResult -> ReviewOutcome.Correct
                        else -> ReviewOutcome.Unanswered
                    }
                    add(
                        ReviewQuestionUi(
                            number = num,
                            partIndex = pIdx + 1,
                            partKind = part.part,
                            itemId = item.id,
                            pointId = item.primaryPointId,
                            instruction = item.instruction,
                            stemLines = extractStemLines(item),
                            options = extractOptionLabels(item.payload),
                            transcriptLines = transcript,
                            explanation = item.explanation,
                            outcome = outcome,
                        ),
                    )
                }
            }
        }
    }
    return AttemptReviewUiState(
        loaded = true,
        title = content.title,
        level = content.level,
        attemptId = resolvedAttemptId,
        questions = questions,
    )
}

private suspend fun findLatestCloudAttemptId(repos: Repositories, examId: String): String? {
    val api = repos.examApi ?: return null
    val session = repos.account.session.value
    if (session == null || session.guest) return null
    return loadOrNull { api.attempts() }
        .orEmpty()
        .firstOrNull { it.examId == examId && (it.status == "finalized" || it.status == "grading" || it.status == "submitted") }
        ?.id
}

private suspend fun loadCloudAttemptReview(
    repos: Repositories,
    attemptId: String,
    lang: LangCode,
): AttemptReviewUiState? {
    val api = repos.examApi ?: return null
    val review = loadOrNull { api.review(attemptId) } ?: return null
    val points = review.points?.takeIf { it.isNotEmpty() } ?: return AttemptReviewUiState(loaded = true, attemptId = attemptId)
    val reviewContent = loadOrNull { api.reviewContent(attemptId) }
    val details = reviewContent?.let { extractExamReviewDetails(it, lang) }.orEmpty()

    val partIds = points.map { it.partId }.distinct()
    val questions = points.sortedBy { it.number }.map { pt ->
        val pIdx = (partIds.indexOf(pt.partId).takeIf { it >= 0 } ?: 0) + 1
        val detail = details[pt.questionId]
        val kind = when {
            pt.partId.contains("listen", ignoreCase = true) -> Skill.LISTENING
            pt.partId.contains("read", ignoreCase = true) -> Skill.READING
            pt.partId.contains("writ", ignoreCase = true) -> Skill.WRITING
            else -> ""
        }
        val outcome = when (pt.outcome) {
            "correct" -> ReviewOutcome.Correct
            "partial" -> ReviewOutcome.Partial
            "incorrect" -> ReviewOutcome.Incorrect
            else -> ReviewOutcome.Unanswered
        }
        val stem = listOfNotNull(detail?.promptText?.takeIf { it.isNotBlank() })
        val transcript = listOfNotNull(detail?.transcript?.trim()?.takeIf { it.isNotEmpty() })
        val rubricBreakdown = pt.breakdown.orEmpty().map { br ->
            ReviewRubricItemUi(
                rubricItemId = br.rubricItemId,
                title = detail?.rubricTitles?.get(br.rubricItemId) ?: LocalizedText.Empty,
                score = br.score,
                maxScore = br.maxScore,
            )
        }
        ReviewQuestionUi(
            number = pt.number,
            partIndex = pIdx,
            partKind = kind,
            itemId = pt.questionId,
            pointId = pt.pointId,
            instruction = null,
            stemLines = stem,
            options = emptyList(),
            answerSummary = detail?.answerSummary?.takeIf { it.isNotBlank() },
            transcriptLines = transcript,
            explanation = detail?.explanation,
            outcome = outcome,
            score = pt.score,
            maxScore = pt.maxScore,
            gradingSource = pt.source,
            teacherFeedback = pt.feedback?.trim()?.takeIf { it.isNotEmpty() },
            rubricBreakdown = rubricBreakdown,
        )
    }
    return AttemptReviewUiState(
        loaded = true,
        attemptId = attemptId,
        questions = questions,
    )
}

private fun extractStemLines(item: Item): List<String> = item.stem.mapNotNull { block ->
    val direct = (block.data["text"] as? JsonPrimitive)?.contentOrNull
        ?: ((block.data["sentence"] as? JsonObject)?.get("text") as? JsonPrimitive)?.contentOrNull
        ?: (block.data["hanzi"] as? JsonPrimitive)?.contentOrNull
    if (!direct.isNullOrBlank()) {
        direct.trim()
    } else {
        val lines = (block.data["lines"] as? JsonArray)?.mapNotNull { line ->
            val obj = line as? JsonObject ?: return@mapNotNull null
            ((obj["sentence"] as? JsonObject)?.get("text") as? JsonPrimitive)?.contentOrNull
                ?: (obj["text"] as? JsonPrimitive)?.contentOrNull
        }.orEmpty()
        lines.joinToString("\n").trim().takeIf { it.isNotEmpty() }
    }
}

private fun extractOptionLabels(payload: JsonObject): List<String> {
    val arr = (payload["options"] ?: payload["choices"]) as? JsonArray ?: return emptyList()
    return arr.mapIndexedNotNull { idx, elem ->
        val label = when (elem) {
            is JsonPrimitive -> elem.contentOrNull
            is JsonObject -> (elem["text"] as? JsonPrimitive)?.contentOrNull
                ?: ((elem["sentence"] as? JsonObject)?.get("text") as? JsonPrimitive)?.contentOrNull
                ?: (elem["hanzi"] as? JsonPrimitive)?.contentOrNull
            else -> null
        }?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
        val prefix = ('A' + (idx % 26))
        "$prefix. $label"
    }
}
