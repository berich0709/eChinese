package com.echinese.core.data.paths

import kotlinx.serialization.Serializable

/**
 * 2–4 周分阶段结构化微路径（`/v1/catalog/paths`, `/v1/learning/paths/...`）与搜索缺词上报 DTO。
 */
@Serializable
data class PublicLearningPathsResponseDto(
    val items: List<PublicLearningPathSummaryDto> = emptyList(),
)

@Serializable
data class PublicLearningPathSummaryDto(
    val id: String,
    val slug: String,
    val subject: String = "zh",
    val status: String = "published",
    val visibility: String = "public",
    val levelTag: String = "",
    val targetVocabCount: Int? = null,
    val passScoreHint: Int? = null,
    val estimatedWeeksMin: Int = 2,
    val estimatedWeeksMax: Int = 4,
    val title: Map<String, String> = emptyMap(),
    val subtitle: Map<String, String> = emptyMap(),
    val summary: Map<String, String> = emptyMap(),
    val coverUrl: String? = null,
    val tags: List<String> = emptyList(),
    val sortOrder: Int = 0,
    val stageCount: Int = 0,
    val courseCount: Int = 0,
)

@Serializable
data class PublicLearningPathDetailDto(
    val id: String,
    val slug: String,
    val subject: String = "zh",
    val status: String = "published",
    val visibility: String = "public",
    val levelTag: String = "",
    val targetVocabCount: Int? = null,
    val passScoreHint: Int? = null,
    val estimatedWeeksMin: Int = 2,
    val estimatedWeeksMax: Int = 4,
    val title: Map<String, String> = emptyMap(),
    val subtitle: Map<String, String> = emptyMap(),
    val summary: Map<String, String> = emptyMap(),
    val coverUrl: String? = null,
    val tags: List<String> = emptyList(),
    val stageCount: Int = 0,
    val courseCount: Int = 0,
    val stages: List<PublicLearningPathStageDto> = emptyList(),
)

@Serializable
data class PublicLearningPathStageDto(
    val id: String,
    val ordinal: Int = 1,
    val title: Map<String, String> = emptyMap(),
    val milestoneGoal: Map<String, String> = emptyMap(),
    val estimatedDays: Int = 7,
    val skipBandThreshold: String? = null,
    val courseIds: List<String> = emptyList(),
    val courses: List<PathStageCourseBriefDto> = emptyList(),
    val speakingScenarioSlugs: List<String> = emptyList(),
    val milestoneExamId: String? = null,
)

@Serializable
data class PathStageCourseBriefDto(
    val courseId: String = "",
    val title: String = "",
    val localizedTitle: Map<String, String> = emptyMap(),
    val lessonCount: Int = 0,
    val totalLessons: Int = 0,
    val startedLessons: Int = 0,
    val completedLessons: Int = 0,
    val completed: Boolean = false,
    val coverUrl: String? = null,
    val levelLabel: String? = null,
)

@Serializable
data class ActiveUserLearningPathResponseDto(
    val path: ActiveUserLearningPathDto? = null,
)

@Serializable
data class ActiveUserLearningPathDto(
    val id: String = "",
    val pathId: String = "",
    val pathSlug: String = "",
    val subject: String = "zh",
    val levelTag: String = "",
    val title: Map<String, String> = emptyMap(),
    val subtitle: Map<String, String> = emptyMap(),
    val summary: Map<String, String> = emptyMap(),
    val targetVocabCount: Int? = null,
    val passScoreHint: Int? = null,
    val estimatedWeeksMin: Int = 2,
    val estimatedWeeksMax: Int = 4,
    val status: String = "active",
    val isPrimary: Boolean = true,
    val skippedStageIds: List<String> = emptyList(),
    val completedStages: Int = 0,
    val totalStages: Int = 0,
    val completedCourses: Int = 0,
    val totalCourses: Int = 0,
    val progressRatio: Double = 0.0,
    val stages: List<ActiveUserLearningPathStageDto> = emptyList(),
)

@Serializable
data class ActiveUserLearningPathStageDto(
    val stageId: String,
    val ordinal: Int = 1,
    val title: Map<String, String> = emptyMap(),
    val milestoneGoal: Map<String, String> = emptyMap(),
    val estimatedDays: Int = 7,
    val skipBandThreshold: String? = null,
    val recommendedSkip: Boolean = false,
    val skipped: Boolean = false,
    val completed: Boolean = false,
    val courses: List<PathStageCourseBriefDto> = emptyList(),
    val speakingScenarioSlugs: List<String> = emptyList(),
    val milestoneExamId: String? = null,
)

@Serializable
internal data class ActivateLearningPathBodyDto(
    val applyPlacementSkips: Boolean = false,
)

@Serializable
internal data class PatchPathStageSkipBodyDto(
    val skipped: Boolean,
)

@Serializable
internal data class ReportSearchGapBodyDto(
    val query: String,
    val locale: String,
)
