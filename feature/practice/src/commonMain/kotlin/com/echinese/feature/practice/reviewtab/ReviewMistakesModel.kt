package com.echinese.feature.practice.reviewtab

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learning.CloudDictionaryItemDto
import com.echinese.core.data.learning.CloudMistakeStatus
import com.echinese.core.data.learning.SubmitCloudReviewRequestDto
import com.echinese.core.data.learning.generateClientReviewId
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

internal const val MICRO_REVIEW_SESSION_CAP = 8

internal data class RemedialLessonUi(
    val courseId: String,
    val lessonId: String,
    val courseTitle: LocalizedText,
    val lessonTitle: LocalizedText,
)

internal data class ReviewCardUi(
    val pointId: String,
    val hanzi: String,
    val pinyin: String,
    val meaning: LocalizedText,
    val sourceKind: String,
    val wrongCount: Int,
    val goodDays: Int,
    val easyDays: Int,
    val remedial: RemedialLessonUi?,
    val reviewItemId: String? = null,
    val againDays: Double = 0.0,
    val hardDays: Double = 1.0,
)

internal data class MistakeEntryUi(
    val id: String,
    val pointId: String,
    val hanzi: String,
    val pinyin: String,
    val meaning: LocalizedText,
    val sourceKind: String,
    val active: Boolean,
    val wrongCount: Int,
    val consecutiveCorrect: Int,
    val outcomeKey: String,
    val lastWrongItemId: String?,
    val remedial: RemedialLessonUi?,
    val mistakeId: String? = null,
    val questionId: String? = null,
    val attemptId: String? = null,
    val courseId: String? = null,
    val contentVersion: String? = null,
    val lessonId: String? = null,
)

internal data class ReviewMistakesData(
    val loaded: Boolean = false,
    val signedIn: Boolean = false,
    val hasLocalData: Boolean = false,
    val totalDueCount: Int = 0,
    val reviewedTodayCount: Int = 0,
    val pendingOfflineCount: Int = 0,
    val roundCards: List<ReviewCardUi> = emptyList(),
    val mistakes: List<MistakeEntryUi> = emptyList(),
    val dictById: Map<String, CloudDictionaryItemDto> = emptyMap(),
)

internal class ReviewMistakesModel(
    private val repos: Repositories,
    private val clock: Clock,
) {
    private val reloadToken = MutableStateFlow(0)
    private val lastState = MutableStateFlow(ReviewMistakesData())
    val last: ReviewMistakesData get() = lastState.value

    fun reload() {
        reloadToken.update { it + 1 }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<ReviewMistakesData> = flow {
        emit(lastState.value)
        combine(
            repos.account.session,
            repos.settings.settings,
            repos.study.knowledgeStates(),
            reloadToken,
        ) { session, settings, states, _ ->
            Triple(session != null && !session.guest, settings.explainLang, states)
        }.flatMapLatest { (signedIn, explainLang, states) ->
            loadFlow(signedIn, explainLang, states)
        }.collect { next ->
            lastState.value = next
            emit(next)
        }
    }.distinctUntilChanged()

    suspend fun submitRating(card: ReviewCardUi, rating: Int, durationMs: Long) {
        val now = clock.nowMs()
        val clampedDuration = durationMs.coerceAtLeast(0L)
        if (card.reviewItemId != null) {
            val sync = repos.cloudReviewSync
            if (sync != null) {
                safePracticeCall {
                    sync.submitOrQueue(
                        reviewItemId = card.reviewItemId,
                        rating = rating,
                        durationMs = clampedDuration,
                    )
                }
            } else {
                safePracticeCall {
                    repos.cloudLearning?.submitReview(
                        SubmitCloudReviewRequestDto(
                            clientReviewId = generateClientReviewId(now),
                            reviewItemId = card.reviewItemId,
                            rating = rating,
                            durationMs = clampedDuration,
                        ),
                    )
                }
            }
        }
        val correct = rating >= 3
        val score = when (rating) {
            4 -> 1.0
            3 -> 0.85
            2 -> 0.5
            else -> 0.0
        }
        val attempt = Attempt(
            id = "rev-${card.pointId}-$now",
            atMs = now,
            itemId = "rev:${card.pointId}",
            pointIds = listOf(card.pointId),
            correct = correct,
            score = score,
            durationMs = clampedDuration,
            context = AttemptContext(source = AttemptSource.REVIEW, tag = "review"),
        )
        safePracticeCall { repos.study.record(listOf(attempt)) }
    }

    suspend fun suspendCard(card: ReviewCardUi) {
        if (card.reviewItemId != null) {
            safePracticeCall { repos.cloudLearning?.patchReviewItem(card.reviewItemId, suspended = true) }
        }
        safePracticeCall { repos.study.setFamiliar(card.pointId, true) }
    }

    suspend fun setMistakeMastered(entry: MistakeEntryUi, mastered: Boolean) {
        if (entry.mistakeId != null) {
            val targetStatus = if (mastered) CloudMistakeStatus.MASTERED else CloudMistakeStatus.ACTIVE
            safePracticeCall { repos.cloudLearning?.updateMistakeStatus(entry.mistakeId, targetStatus) }
        }
        safePracticeCall { repos.study.setFamiliar(entry.pointId, mastered) }
        reload()
    }

    private fun loadFlow(
        signedIn: Boolean,
        explainLang: LangCode,
        states: Map<String, KnowledgeState>,
    ): Flow<ReviewMistakesData> = flow {
        val nowMs = clock.nowMs()
        if (signedIn) {
            safePracticeCall { withTimeoutOrNull(3_000L) { repos.flushLearnEvents?.invoke() } }
        }
        val cloudSnap = if (signedIn) loadCloudReviewAndMistakes(repos, explainLang) else null
        val pendingCount = if (signedIn) safePracticeCall { repos.cloudReviewSync?.pendingCount() } ?: 0 else 0

        val papers = safePracticeCall { repos.courses.papers() }.orEmpty()
        val examWeakIds = papers.flatMap { it.lastResult?.weakPointIds.orEmpty() }.toSet()
        val cloudEntryIds = buildSet {
            cloudSnap?.queue?.items.orEmpty().forEach { if (it.entryId.isNotBlank()) add(it.entryId) }
            cloudSnap?.mistakes.orEmpty().forEach {
                if (it.pointId.isNotBlank()) add(it.pointId)
                addAll(it.entryIds)
            }
        }
        val allIds = (states.keys + examWeakIds + cloudEntryIds).distinct()

        val pointsById = if (allIds.isNotEmpty()) {
            safePracticeCall { repos.syllabus.pointsByIds(allIds) }.orEmpty().associateBy { it.id }
        } else {
            emptyMap()
        }
        val remedialByPoint = buildRemedialLookup(allIds)
        val dictById = cloudSnap?.dictById.orEmpty()

        val dueStates = states.values
            .filter { ks -> !ks.familiar && (ks.due == null || (ks.due ?: 0L) <= nowMs) }
            .sortedWith(compareByDescending<KnowledgeState> { it.lapses }.thenBy { it.due ?: 0L })

        val localRoundCards = dueStates.take(MICRO_REVIEW_SESSION_CAP).map { ks ->
            val meta = resolvePointMeta(ks.pointId, pointsById[ks.pointId])
            val baseStability = ks.stability.coerceAtLeast(1.0)
            ReviewCardUi(
                pointId = ks.pointId,
                hanzi = meta.first,
                pinyin = meta.second,
                meaning = meta.third,
                sourceKind = if (ks.pointId in examWeakIds) "exam" else "lesson",
                wrongCount = ks.lapses,
                goodDays = (baseStability * 2.2).roundToInt().coerceIn(2, 14),
                easyDays = (baseStability * 4.0).roundToInt().coerceIn(4, 30),
                remedial = remedialByPoint[ks.pointId],
            )
        }

        val cloudQueue = cloudSnap?.queue
        val roundCards = if (cloudQueue != null && (cloudQueue.items.isNotEmpty() || localRoundCards.isEmpty())) {
            cloudQueue.items.take(MICRO_REVIEW_SESSION_CAP).map {
                mapCloudReviewCard(it, pointsById, remedialByPoint, dictById)
            }
        } else {
            localRoundCards
        }
        val totalDue = cloudQueue?.summary?.dueCount?.takeIf { it > 0 || localRoundCards.isEmpty() } ?: dueStates.size
        val reviewedToday = cloudQueue?.summary?.reviewedToday ?: 0

        val localMistakes = allIds.mapNotNull { pid ->
            val ks = states[pid]
            val fromExam = pid in examWeakIds
            val isCandidate = fromExam || (ks != null && (ks.lapses > 0 || ks.lastWrongItemId != null || ks.mastery < 0.75 || ks.familiar))
            if (!isCandidate) return@mapNotNull null
            val meta = resolvePointMeta(pid, pointsById[pid])
            val active = ks?.mastered != true
            val wrongCount = maxOf(ks?.lapses ?: 0, if (fromExam || ks?.lastWrongItemId != null) 1 else 0)
            if (wrongCount == 0 && active && (ks?.mastery ?: 1.0) >= 0.75) return@mapNotNull null
            val consecutive = if ((ks?.mastery ?: 0.0) >= 0.6) (ks?.reps ?: 0).coerceAtMost(3) else 0
            val outcomeKey = when {
                (ks?.mastery ?: 0.0) >= 0.75 -> "learner.review.outcome_correct"
                (ks?.mastery ?: 0.0) >= 0.4 -> "learner.review.outcome_partial"
                else -> "learner.review.outcome_incorrect"
            }
            MistakeEntryUi(
                id = pid,
                pointId = pid,
                hanzi = meta.first,
                pinyin = meta.second,
                meaning = meta.third,
                sourceKind = if (fromExam) "exam" else "lesson",
                active = active,
                wrongCount = wrongCount.coerceAtLeast(1),
                consecutiveCorrect = consecutive,
                outcomeKey = outcomeKey,
                lastWrongItemId = ks?.lastWrongItemId,
                remedial = remedialByPoint[pid],
            )
        }

        val cloudMistakes = cloudSnap?.mistakes?.mapNotNull {
            mapCloudMistakeEntry(it, pointsById, remedialByPoint, dictById)
        }
        val finalMistakes = if (!cloudMistakes.isNullOrEmpty() || (cloudMistakes != null && localMistakes.isEmpty())) {
            cloudMistakes
        } else {
            localMistakes
        }

        emit(
            ReviewMistakesData(
                loaded = true,
                signedIn = signedIn,
                hasLocalData = states.isNotEmpty() || examWeakIds.isNotEmpty(),
                totalDueCount = totalDue,
                reviewedTodayCount = reviewedToday,
                pendingOfflineCount = pendingCount,
                roundCards = roundCards,
                mistakes = finalMistakes,
                dictById = dictById,
            ),
        )
    }

    private suspend fun buildRemedialLookup(allIds: List<String>): Map<String, RemedialLessonUi> {
        // 云端模式下复习/错题条目自带 courseId 与 lessonId，严禁全量遍历下载 12 门课程大纲包！
        if (allIds.isEmpty() || repos.catalog != null) return emptyMap()
        val map = mutableMapOf<String, RemedialLessonUi>()
        val courses = safePracticeCall { repos.courses.courses() }.orEmpty()
        for (course in courses) {
            val outline = safePracticeCall { repos.courses.outline(course.id) } ?: continue
            for (unit in outline.units) {
                for (lesson in unit.lessons) {
                    val remedial = RemedialLessonUi(course.id, lesson.id, course.title, lesson.title)
                    for (pid in lesson.newPointIds) {
                        if (pid !in map) map[pid] = remedial
                    }
                }
            }
        }
        return map
    }
}
