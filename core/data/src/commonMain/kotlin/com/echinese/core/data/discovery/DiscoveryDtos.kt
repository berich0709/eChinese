package com.echinese.core.data.discovery

import kotlinx.serialization.Serializable

/**
 * Discovery 在线推荐展示面（`/v1/discovery/...`）与三合一公开搜索（`/v1/discovery/public/search`）DTO。
 * 所有字段带安全默认值，兼容 EJson 宽松解析。
 */
object DiscoverySurfaces {
    const val HOME_RECOMMENDED = "home_recommended"
    const val COURSE_CATALOG = "course_catalog"
    const val EXAM_CENTER = "exam_center"
    const val ONBOARDING_PICKS = "onboarding_picks"
}

@Serializable
data class DiscoverySurfaceResponseDto(
    val surface: String = "",
    val locale: String = "",
    val scenario: String? = null,
    val degraded: Boolean = false,
    val sections: List<DiscoverySectionDto> = emptyList(),
)

@Serializable
data class DiscoverySectionDto(
    val id: String = "",
    val slug: String = "",
    val title: String = "",
    val description: String? = null,
    val resolvedLocale: String = "",
    val layoutPreset: String = "",
    val targetKinds: List<String> = emptyList(),
    val maxItems: Int = 10,
    val hideWhenEmpty: Boolean = false,
    val items: List<DiscoveryItemDto> = emptyList(),
)

@Serializable
data class DiscoveryItemDto(
    val itemKey: String = "",
    val kind: String = "course",
    val id: String = "",
    val title: String = "",
    val subtitle: String? = null,
    val coverUrl: String? = null,
    val highlight: String? = null,
    val reasonCode: String? = null,
    val pinned: Boolean = false,
    val band: Int = 0,
    val metadata: DiscoveryItemMetadataDto = DiscoveryItemMetadataDto(),
    val userState: DiscoveryItemUserStateDto = DiscoveryItemUserStateDto(),
)

@Serializable
data class DiscoveryItemMetadataDto(
    val level: String? = null,
    val lessonCount: Int? = null,
    val estimatedMinutes: Int? = null,
    val purpose: String? = null,
    val questionCount: Int? = null,
    val totalDurationSeconds: Int? = null,
    val totalScore: Double? = null,
    val passLine: Double? = null,
    val tags: List<String> = emptyList(),
    val publishedAt: String? = null,
    val learnerCount: Int? = null,
    val heatTier: String? = null,
)

@Serializable
data class DiscoveryItemUserStateDto(
    val status: String = "none",
    val progressPercent: Int? = null,
    val bestScore: Double? = null,
    val completedLessons: Int? = null,
    val totalLessons: Int? = null,
)

@Serializable
data class PublicSearchResponseDto(
    val query: String = "",
    val locale: String = "",
    val type: String = "all",
    val level: String? = null,
    val degraded: Boolean = false,
    val counts: PublicSearchCountsDto = PublicSearchCountsDto(),
    val knowledge: List<SearchKnowledgeItemDto> = emptyList(),
    val courses: List<SearchCourseItemDto> = emptyList(),
    val exams: List<SearchExamItemDto> = emptyList(),
)

@Serializable
data class SearchCourseItemDto(
    val courseId: String = "",
    val title: String = "",
    val subtitle: String? = null,
    val coverUrl: String? = null,
    val level: String? = null,
    val tags: List<String> = emptyList(),
    val lessonCount: Int = 0,
    val estimatedMinutes: Int? = null,
    val learnerCount: Int? = null,
    val heatTier: String? = null,
    val publishedAt: String? = null,
)

@Serializable
data class SearchExamItemDto(
    val examId: String = "",
    val title: String = "",
    val subtitle: String? = null,
    val coverUrl: String? = null,
    val level: String? = null,
    val tags: List<String> = emptyList(),
    val questionCount: Int? = null,
    val totalDurationSeconds: Int? = null,
    val totalScore: Double? = null,
    val passLine: Double? = null,
    val participantCount: Int? = null,
    val heatTier: String? = null,
    val publishedAt: String? = null,
)

@Serializable
data class PublicSearchCountsDto(
    val all: Int = 0,
    val knowledge: Int = 0,
    val course: Int = 0,
    val exam: Int = 0,
)

@Serializable
data class SearchKnowledgeItemDto(
    val entryId: String,
    val subject: String = "zh",
    val category: String = "term",
    val headword: String = "",
    val levels: List<String> = emptyList(),
    val readings: List<SearchKnowledgeReadingDto> = emptyList(),
    val matchedReadingIndex: Int = 0,
    val sourceLessons: List<SearchSourceLessonDto> = emptyList(),
)

@Serializable
data class SearchKnowledgeReadingDto(
    val id: String = "",
    val pinyin: String = "",
    val traditional: String? = null,
    val audioUrl: String? = null,
    val levels: List<String> = emptyList(),
    val senses: List<SearchKnowledgeSenseDto> = emptyList(),
)

@Serializable
data class SearchKnowledgeSenseDto(
    val id: String = "",
    val pos: String? = null,
    val gloss: String = "",
    val localizedGloss: String? = null,
    val translations: Map<String, String> = emptyMap(),
    val examples: List<SearchKnowledgeExampleDto> = emptyList(),
)

@Serializable
data class SearchKnowledgeExampleDto(
    val id: String = "",
    val text: String = "",
    val pinyin: String? = null,
    val translation: String? = null,
    val translations: Map<String, String> = emptyMap(),
    val audioUrl: String? = null,
)

@Serializable
data class SearchSourceLessonDto(
    val courseId: String = "",
    val packId: String = "",
    val courseTitle: String = "",
    val lessonId: String = "",
    val lessonOrder: Int = 0,
    val lessonTitle: String = "",
    val via: String = "lesson",
)
