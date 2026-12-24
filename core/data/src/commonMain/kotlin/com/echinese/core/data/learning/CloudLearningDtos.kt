package com.echinese.core.data.learning

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * 后端学习总览、偏好、三源错题本与 FSRS 复习队列契约模型（REQ-022）。
 *
 * 精确对齐 learn 仓 packages/modules/learning/contracts/src/{learning,mistakes,review,placement,shared}.ts；
 * 响应模型字段均给安全默认值并配合 EJson(ignoreUnknownKeys = true)，兼容后端未来扩展。
 */

/** 三源错题来源类型（contracts/mistakes.ts: MISTAKE_SOURCE_KINDS）。 */
object CloudMistakeSourceKind {
    const val LESSON = "lesson"
    const val EXAM = "exam"
    const val PLACEMENT = "placement"
}

/** 错题状态（contracts/mistakes.ts: MISTAKE_STATUSES）。 */
object CloudMistakeStatus {
    const val ACTIVE = "active"
    const val MASTERED = "mastered"
    const val ARCHIVED = "archived"
}

/** 复习评分档位（contracts/review.ts: REVIEW_RATING_VALUES = 1..4）。 */
object CloudReviewRating {
    const val AGAIN = 1
    const val HARD = 2
    const val GOOD = 3
    const val EASY = 4
}

/** 学习场景重心（contracts/learning.ts: LEARNER_GOALS）。 */
object CloudLearnerGoal {
    const val TEXTBOOK = "textbook"
    const val WORKPLACE = "workplace"
    const val SELF = "self"
    const val EXAM = "exam"
}

/** 每日目标计量口径（contracts/learning.ts: LEARNER_DAILY_GOAL_TYPES）。 */
object CloudDailyGoalType {
    const val LESSONS = "lessons"
    const val MINUTES = "minutes"
}

// ── 1 & 2. 学习总览与轻偏好（GET /v1/learning/overview, PUT /v1/learning/preferences） ──

@Serializable
data class CloudLearningPreferencesDto(
    val primaryGoal: String? = null,
    val pinnedCourseId: String? = null,
    val selfAssessedLevel: String? = null,
    val dailyGoalType: String = CloudDailyGoalType.LESSONS,
    val dailyGoalTarget: Int = 2,
    val explanationLocale: String? = null,
    val showTranslationByDefault: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val themeId: String? = null,
    val colorMode: String? = null,
    val targetExamDate: String? = null,
    val starredEntryIds: List<String>? = null,
    val notificationsReadAt: String? = null,
    val updatedAt: String? = null,
)

/**
 * PUT /v1/learning/preferences 请求体（后端为 strictObject，字段均可选）。
 * 所有字段默认为 null，配合 EJson(explicitNulls = false, encodeDefaults = false) 仅发送显式提供的字段。
 */
@Serializable
data class UpdateCloudPreferencesRequestDto(
    val primaryGoal: String? = null,
    val pinnedCourseId: String? = null,
    val selfAssessedLevel: String? = null,
    val dailyGoalType: String? = null,
    val dailyGoalTarget: Int? = null,
    val explanationLocale: String? = null,
    val showTranslationByDefault: Boolean? = null,
    val onboardingCompleted: Boolean? = null,
    val themeId: String? = null,
    val colorMode: String? = null,
    val targetExamDate: String? = null,
    val starredEntryIds: List<String>? = null,
    val notificationsReadAt: String? = null,
    @kotlinx.serialization.Transient val clearPinnedCourseId: Boolean = false,
    @kotlinx.serialization.Transient val clearExplanationLocale: Boolean = false,
    @kotlinx.serialization.Transient val clearTargetExamDate: Boolean = false,
)

@Serializable
data class CloudCourseOverviewDto(
    val courseId: String,
    val startedLessons: Int = 0,
    val completedLessons: Int = 0,
    val lastLessonId: String? = null,
    val lastActivityAt: String = "",
)

@Serializable
data class CloudPlacementBriefDto(
    val attemptId: String,
    val subject: String = "zh",
    val oralBand: String = "",
    val literacyBand: String = "",
    val profileKind: String = "",
    val recommendedCourseIds: List<String> = emptyList(),
    val completedAt: String = "",
)

@Serializable
data class CloudLearningOverviewDto(
    val todayCompletedLessons: Int = 0,
    val todayStudyMinutes: Int = 0,
    val totalCompletedLessons: Int = 0,
    val completedLessonIds: List<String> = emptyList(),
    val daysUntilExam: Int? = null,
    val activeDates7d: List<String> = emptyList(),
    val lastActiveAt: String? = null,
    val courses: List<CloudCourseOverviewDto> = emptyList(),
    val preferences: CloudLearningPreferencesDto = CloudLearningPreferencesDto(),
    val latestPlacement: CloudPlacementBriefDto? = null,
    val reviewSummary: CloudReviewSummaryDto? = null,
    val activeMistakeCount: Int? = null,
    val savedVocabCount: Int? = null,
)

// ── 3 & 4. 三源错题本（GET /v1/learning/mistakes, PATCH /v1/learning/mistakes/{mistakeId}） ──

@Serializable
data class CloudMistakeEntrySummaryDto(
    val entryId: String,
    val title: String,
    val subtitle: String = "",
    val category: String = "",
    val translations: Map<String, String> = emptyMap(),
)

@Serializable
data class CloudMistakeEntryDto(
    val id: String,
    val subject: String = "zh",
    val sourceKind: String = CloudMistakeSourceKind.LESSON,
    val sourceRefId: String = "",
    val contentVersion: String? = null,
    val lessonId: String? = null,
    val attemptId: String? = null,
    val questionId: String = "",
    val pointId: String = "",
    val entryIds: List<String> = emptyList(),
    val entrySummaries: List<CloudMistakeEntrySummaryDto> = emptyList(),
    val status: String = CloudMistakeStatus.ACTIVE,
    val wrongCount: Int = 0,
    val consecutiveCorrect: Int = 0,
    val lastOutcome: String = "incorrect",
    val firstWrongAt: String = "",
    val lastWrongAt: String = "",
    val masteredAt: String? = null,
    val canAiExplain: Boolean = false,
    val canReviewDetail: Boolean = false,
)

@Serializable
data class CloudMistakeListDto(
    val items: List<CloudMistakeEntryDto> = emptyList(),
    val nextCursor: String? = null,
)

@Serializable
data class PatchCloudMistakeRequestDto(
    val status: String,
)

@Serializable
data class PatchCloudMistakeResponseDto(
    val mistake: CloudMistakeEntryDto,
)

// ── 5..8. 间隔重复复习（summary / queue / submit / patch item） ──

@Serializable
data class CloudReviewSummaryDto(
    val dueCount: Int = 0,
    val newCount: Int = 0,
    val learningCount: Int = 0,
    val reviewedToday: Int = 0,
    val dailyStreak: Int = 0,
    val nextDueAt: String? = null,
)

@Serializable
data class CloudReviewKnowledgeDto(
    val title: String,
    val subtitle: String = "",
    val category: String = "",
    val translations: Map<String, String> = emptyMap(),
)

@Serializable
data class CloudRemedialLessonDto(
    val courseId: String,
    val courseTitle: Map<String, String> = emptyMap(),
    val lessonId: String,
    val lessonOrder: Int = 1,
    val lessonTitle: Map<String, String> = emptyMap(),
    val matchedEntryIds: List<String> = emptyList(),
)

@Serializable
data class CloudReviewIntervalPreviewDto(
    val scheduledDays: Double = 0.0,
    val dueAt: String = "",
)

@Serializable
data class CloudReviewPreviewsDto(
    @SerialName("1") val again: CloudReviewIntervalPreviewDto? = null,
    @SerialName("2") val hard: CloudReviewIntervalPreviewDto? = null,
    @SerialName("3") val good: CloudReviewIntervalPreviewDto? = null,
    @SerialName("4") val easy: CloudReviewIntervalPreviewDto? = null,
)

@Serializable
data class CloudReviewItemDto(
    val id: String,
    val subject: String = "zh",
    val entryId: String = "",
    val algorithm: String = "",
    val algorithmVersion: String = "",
    val state: String = "new",
    val dueAt: String = "",
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val elapsedDays: Double = 0.0,
    val scheduledDays: Double = 0.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val lastReviewedAt: String? = null,
    val sourceFlags: List<String> = emptyList(),
    val wrongCount: Int = 0,
    val suspended: Boolean = false,
)

@Serializable
data class CloudReviewQueueItemDto(
    val id: String,
    val subject: String = "zh",
    val entryId: String = "",
    val algorithm: String = "",
    val algorithmVersion: String = "",
    val state: String = "new",
    val dueAt: String = "",
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    val elapsedDays: Double = 0.0,
    val scheduledDays: Double = 0.0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val lastReviewedAt: String? = null,
    val sourceFlags: List<String> = emptyList(),
    val wrongCount: Int = 0,
    val suspended: Boolean = false,
    val knowledge: CloudReviewKnowledgeDto? = null,
    val remedialLessons: List<CloudRemedialLessonDto> = emptyList(),
    val previews: CloudReviewPreviewsDto = CloudReviewPreviewsDto(),
)

@Serializable
data class CloudReviewQueueDto(
    val items: List<CloudReviewQueueItemDto> = emptyList(),
    val summary: CloudReviewSummaryDto = CloudReviewSummaryDto(),
)

@Serializable
data class CloudReviewLogDto(
    val id: String,
    val reviewItemId: String,
    val clientReviewId: String,
    val algorithm: String = "",
    val algorithmVersion: String = "",
    val rating: Int = CloudReviewRating.GOOD,
    val stateBefore: String = "",
    val stateAfter: String = "",
    val stabilityBefore: Double = 0.0,
    val stabilityAfter: Double = 0.0,
    val difficultyBefore: Double = 0.0,
    val difficultyAfter: Double = 0.0,
    val elapsedDays: Double = 0.0,
    val scheduledDays: Double = 0.0,
    val durationMs: Long? = null,
    val reviewedAt: String = "",
    val createdAt: String = "",
)

@Serializable
data class SubmitCloudReviewRequestDto(
    val clientReviewId: String,
    val reviewItemId: String,
    val rating: Int,
    val durationMs: Long? = null,
    val reviewedAt: String? = null,
)

@Serializable
data class SubmitCloudReviewResponseDto(
    val item: CloudReviewItemDto,
    val log: CloudReviewLogDto,
    val duplicate: Boolean = false,
)

@Serializable
data class PatchCloudReviewItemRequestDto(
    val suspended: Boolean,
)

@Serializable
data class PatchCloudReviewItemResponseDto(
    val item: CloudReviewItemDto,
)
