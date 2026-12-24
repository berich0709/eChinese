package com.echinese.feature.practice.reviewtab

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.data.learning.CloudDictionaryItemDto
import com.echinese.core.data.learning.CloudMistakeEntryDto
import com.echinese.core.data.learning.CloudMistakeSourceKind
import com.echinese.core.data.learning.CloudMistakeStatus
import com.echinese.core.data.learning.CloudReviewQueueDto
import com.echinese.core.data.learning.CloudReviewQueueItemDto
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

internal data class CloudReviewMistakesSnapshot(
    val queue: CloudReviewQueueDto?,
    val mistakes: List<CloudMistakeEntryDto>?,
    val dictById: Map<String, CloudDictionaryItemDto>,
)

internal suspend fun loadCloudReviewAndMistakes(
    repos: Repositories,
    explainLang: LangCode,
): CloudReviewMistakesSnapshot? {
    val api = repos.cloudLearning ?: return null
    safePracticeCall { repos.cloudReviewSync?.flush() }
    val queue = safePracticeCall { api.reviewQueue(subject = "zh", locale = explainLang, limit = 20) }
    val mistakes = safePracticeCall { api.mistakes(subject = "zh", status = null, locale = explainLang, limit = 50)?.items }
    val dict = safePracticeCall { api.searchDictionary(query = null, locale = explainLang, limit = 50)?.items }
        .orEmpty()
        .associateBy { it.entryId }
    if (queue == null && mistakes == null && dict.isEmpty()) return null
    return CloudReviewMistakesSnapshot(queue = queue, mistakes = mistakes, dictById = dict)
}

internal fun mapCloudReviewCard(
    dto: CloudReviewQueueItemDto,
    pointsById: Map<String, KnowledgePoint>,
    remedialByPoint: Map<String, RemedialLessonUi>,
    dictById: Map<String, CloudDictionaryItemDto>,
): ReviewCardUi {
    val pid = dto.entryId.ifBlank { dto.id }
    val localMeta = resolvePointMeta(pid, pointsById[pid])
    val dict = dictById[pid]
    val hanzi = dto.knowledge?.title?.takeIf { it.isNotBlank() }
        ?: dict?.hanzi?.takeIf { it.isNotBlank() }
        ?: localMeta.first
    val pinyin = dto.knowledge?.subtitle?.takeIf { it.isNotBlank() }
        ?: dict?.pinyin?.takeIf { it.isNotBlank() }
        ?: localMeta.second
    val cloudMeaning = normalizedLocalizedText(dto.knowledge?.translations)
    val meaning = when {
        cloudMeaning != LocalizedText.Empty -> cloudMeaning
        dict != null && dict.gloss.isNotBlank() -> normalizedLocalizedText(null, dict.gloss)
        else -> localMeta.third
    }
    val sourceKind = when {
        CloudMistakeSourceKind.EXAM in dto.sourceFlags -> CloudMistakeSourceKind.EXAM
        CloudMistakeSourceKind.PLACEMENT in dto.sourceFlags -> CloudMistakeSourceKind.PLACEMENT
        else -> CloudMistakeSourceKind.LESSON
    }
    val rem = dto.remedialLessons.firstOrNull()?.let { r ->
        RemedialLessonUi(
            courseId = r.courseId,
            lessonId = r.lessonId,
            courseTitle = normalizedLocalizedText(r.courseTitle, r.courseId),
            lessonTitle = normalizedLocalizedText(r.lessonTitle, r.lessonId),
        )
    } ?: remedialByPoint[pid]

    val againDays = dto.previews.again?.scheduledDays ?: 0.0
    val hardDays = dto.previews.hard?.scheduledDays ?: 1.0
    val goodDays = (dto.previews.good?.scheduledDays?.roundToInt() ?: 3).coerceAtLeast(1)
    val easyDays = (dto.previews.easy?.scheduledDays?.roundToInt() ?: 7).coerceAtLeast(1)

    return ReviewCardUi(
        pointId = pid,
        hanzi = hanzi,
        pinyin = pinyin,
        meaning = meaning,
        sourceKind = sourceKind,
        wrongCount = dto.wrongCount,
        goodDays = goodDays,
        easyDays = easyDays,
        remedial = rem,
        reviewItemId = dto.id,
        againDays = againDays,
        hardDays = hardDays,
    )
}

internal fun mapCloudMistakeEntry(
    dto: CloudMistakeEntryDto,
    pointsById: Map<String, KnowledgePoint>,
    remedialByPoint: Map<String, RemedialLessonUi>,
    dictById: Map<String, CloudDictionaryItemDto>,
): MistakeEntryUi? {
    if (dto.status == CloudMistakeStatus.ARCHIVED) return null
    val summary = dto.entrySummaries.firstOrNull()
    val pid = summary?.entryId?.takeIf { it.isNotBlank() }
        ?: dto.entryIds.firstOrNull()?.takeIf { it.isNotBlank() }
        ?: dto.pointId.ifBlank { dto.questionId.ifBlank { dto.id } }
    val localMeta = resolvePointMeta(pid, pointsById[pid])
    val dict = dictById[pid]
    val hanzi = summary?.title?.takeIf { it.isNotBlank() }
        ?: dict?.hanzi?.takeIf { it.isNotBlank() }
        ?: localMeta.first
    val pinyin = summary?.subtitle?.takeIf { it.isNotBlank() }
        ?: dict?.pinyin?.takeIf { it.isNotBlank() }
        ?: localMeta.second
    val sumMeaning = normalizedLocalizedText(summary?.translations)
    val meaning = when {
        sumMeaning != LocalizedText.Empty -> sumMeaning
        dict != null && dict.gloss.isNotBlank() -> normalizedLocalizedText(null, dict.gloss)
        else -> localMeta.third
    }
    val outcomeKey = when (dto.lastOutcome) {
        "correct" -> "learner.review.outcome_correct"
        "partial" -> "learner.review.outcome_partial"
        else -> "learner.review.outcome_incorrect"
    }
    val dtoLessonId = dto.lessonId
    val rem = if (dto.sourceKind == CloudMistakeSourceKind.LESSON &&
        dto.sourceRefId.isNotBlank() &&
        !dtoLessonId.isNullOrBlank()
    ) {
        RemedialLessonUi(
            courseId = dto.sourceRefId,
            lessonId = dtoLessonId,
            courseTitle = LocalizedText.Empty,
            lessonTitle = LocalizedText.Empty,
        )
    } else {
        remedialByPoint[pid]
    }
    return MistakeEntryUi(
        id = dto.id,
        mistakeId = dto.id,
        pointId = pid,
        hanzi = hanzi,
        pinyin = pinyin,
        meaning = meaning,
        sourceKind = dto.sourceKind,
        active = dto.status == CloudMistakeStatus.ACTIVE,
        wrongCount = dto.wrongCount.coerceAtLeast(1),
        consecutiveCorrect = dto.consecutiveCorrect,
        outcomeKey = outcomeKey,
        lastWrongItemId = dto.questionId.takeIf { it.isNotBlank() },
        remedial = rem,
        questionId = dto.questionId.takeIf { it.isNotBlank() },
        attemptId = dto.attemptId,
        courseId = dto.sourceRefId.takeIf { dto.sourceKind == CloudMistakeSourceKind.LESSON && it.isNotBlank() },
        contentVersion = dto.contentVersion,
        lessonId = dto.lessonId,
    )
}

internal fun resolvePointMeta(pointId: String, point: KnowledgePoint?): Triple<String, String, LocalizedText> =
    when (point) {
        is KnowledgePoint.Word -> Triple(point.hanzi, point.pinyin, point.meaning)
        is KnowledgePoint.Char -> Triple(point.char, point.pinyin.joinToString(" / "), point.meaning)
        is KnowledgePoint.Grammar -> Triple(point.pattern, "", point.explain)
        else -> {
            val fallback = pointId.substringAfter('-', pointId).substringBefore('-')
            Triple(fallback.ifBlank { pointId }, "", LocalizedText.Empty)
        }
    }

internal suspend fun <T> safePracticeCall(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
