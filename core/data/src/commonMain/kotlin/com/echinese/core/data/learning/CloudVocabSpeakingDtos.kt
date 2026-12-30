package com.echinese.core.data.learning

import kotlinx.serialization.Serializable

/*
 * 云端生词本（GET/POST/DELETE /v1/learning/vocab）、
 * 多轮真 AI 情景开口微对话（/v1/learning/speaking/...）与
 * 课内跟读真 AI 声调评测（POST /v1/learning/ai/read-aloud-assess）契约 DTO。
 */

@Serializable
data class CloudSavedVocabListDto(
    val items: List<CloudSavedVocabItemDto> = emptyList(),
    val totalCount: Int = 0,
    val nextCursor: String? = null,
)

@Serializable
data class CloudSavedVocabItemDto(
    val entryId: String,
    val subject: String = "zh",
    val sourceCourseId: String? = null,
    val sourceLessonId: String? = null,
    val createdAt: String = "",
    val knowledge: CloudSavedVocabKnowledgeDto? = null,
)

@Serializable
data class CloudSavedVocabKnowledgeDto(
    val title: String = "",
    val subtitle: String = "",
    val category: String = "term",
    val translations: Map<String, String> = emptyMap(),
    val audioUrl: String? = null,
    val exampleSentence: CloudSavedVocabExampleDto? = null,
)

@Serializable
data class CloudSavedVocabExampleDto(
    val text: String = "",
    val pinyin: String? = null,
    val translation: String? = null,
    val translations: Map<String, String> = emptyMap(),
)

@Serializable
internal data class SaveCloudVocabBodyDto(
    val subject: String = "zh",
    val entryId: String,
    val sourceCourseId: String? = null,
    val sourceLessonId: String? = null,
)

@Serializable
data class SaveCloudVocabResponseDto(
    val item: CloudSavedVocabItemDto,
    val created: Boolean = true,
)

/* ---------- 2 分钟真 AI 情景开口微对话（/v1/learning/speaking/...） ---------- */

@Serializable
data class CloudSpeakingScenarioListV2Dto(
    val items: List<CloudSpeakingScenarioSummaryV2Dto> = emptyList(),
)

@Serializable
data class CloudSpeakingScenarioSummaryV2Dto(
    val id: String,
    val slug: String,
    val subject: String = "zh",
    val targetLevel: String = "level:hsk30-1",
    val perspectiveTags: List<String> = emptyList(),
    val sortOrder: Int = 0,
    val title: Map<String, String> = emptyMap(),
    val subtitle: Map<String, String> = emptyMap(),
    val taskGoal: Map<String, String> = emptyMap(),
    val maxTurns: Int = 5,
    val targetWordCount: Int = 4,
    val culturalTags: List<String> = emptyList(),
)

@Serializable
data class CloudSpeakingScenarioDetailV2Dto(
    val id: String,
    val slug: String,
    val subject: String = "zh",
    val targetLevel: String = "level:hsk30-1",
    val perspectiveTags: List<String> = emptyList(),
    val sortOrder: Int = 0,
    val title: Map<String, String> = emptyMap(),
    val subtitle: Map<String, String> = emptyMap(),
    val taskGoal: Map<String, String> = emptyMap(),
    val maxTurns: Int = 5,
    val targetWordCount: Int = 4,
    val culturalTags: List<String> = emptyList(),
    val aiRoleName: Map<String, String> = emptyMap(),
    val opening: CloudSpeakingOpeningDto = CloudSpeakingOpeningDto(),
    val targetEntries: List<CloudSpeakingTargetEntryDto> = emptyList(),
    val quickChips: List<CloudSpeakingQuickChipDto> = emptyList(),
)

@Serializable
data class CloudSpeakingOpeningDto(
    val hanzi: String = "",
    val pinyin: String = "",
    val translation: Map<String, String> = emptyMap(),
)

@Serializable
data class CloudSpeakingTargetEntryDto(
    val entryId: String = "",
    val headword: String = "",
    val pinyin: String? = null,
    val gloss: Map<String, String> = emptyMap(),
)

@Serializable
data class CloudSpeakingQuickChipDto(
    val hanzi: String = "",
    val pinyin: String = "",
    val translation: Map<String, String> = emptyMap(),
)

@Serializable
data class StartSpeakingSessionRequestDto(
    val scenarioSlug: String,
    val locale: String,
    val includeOpeningAudio: Boolean = false,
)

@Serializable
data class StartSpeakingSessionResponseDto(
    val sessionId: String,
    val scenario: CloudSpeakingScenarioDetailV2Dto? = null,
    val openingAudioBase64: String? = null,
    val openingAudioMimeType: String? = null,
)

@Serializable
data class SubmitSpeakingSessionTurnRequestDto(
    val inputMode: String,
    val text: String? = null,
    val chipIndex: Int? = null,
    val audioBase64: String? = null,
    val audioMimeType: String? = null,
    val includeAudio: Boolean = false,
)

@Serializable
data class SubmitSpeakingSessionTurnResponseDto(
    val sessionId: String = "",
    val turnIndex: Int = 1,
    val status: String = "active",
    val inputMode: String = "text",
    val userTranscript: String = "",
    val aiReply: CloudSpeakingAiReplyDto = CloudSpeakingAiReplyDto(),
    val hitTargetEntryIds: List<String> = emptyList(),
    val goalAchieved: Boolean = false,
    val audioBase64: String? = null,
    val audioMimeType: String? = null,
)

@Serializable
data class CloudSpeakingAiReplyDto(
    val hanzi: String = "",
    val pinyin: String = "",
    val translation: String = "",
    val microCorrection: CloudSpeakingMicroCorrectionDto? = null,
)

@Serializable
data class CloudSpeakingMicroCorrectionDto(
    val naturalExpression: String = "",
    val tip: String = "",
)

@Serializable
data class FinishSpeakingSessionResponseDto(
    val sessionId: String = "",
    val scenarioSlug: String = "",
    val status: String = "completed",
    val turnCount: Int = 0,
    val maxTurns: Int = 5,
    val hitTargetEntryIds: List<String> = emptyList(),
    val totalTargetEntries: Int = 0,
    val targetHitRate: Double = 0.0,
    val goalAchieved: Boolean = false,
    val remedialLessons: List<SpeakingRemedialLessonDto> = emptyList(),
)

@Serializable
data class SpeakingRemedialLessonDto(
    val courseId: String = "",
    val courseTitle: Map<String, String> = emptyMap(),
    val lessonId: String = "",
    val lessonOrder: Int = 1,
    val lessonTitle: Map<String, String> = emptyMap(),
)

@Serializable
data class SpeakingTtsRequestDto(
    val sessionId: String,
    val turnIndex: Int,
    val speed: Double = 1.0,
)

@Serializable
data class SpeakingTtsResponseDto(
    val audioBase64: String = "",
    val audioMimeType: String = "audio/mpeg",
    val cached: Boolean = false,
)

sealed interface SpeakingSessionStartOutcome {
    data class Started(val response: StartSpeakingSessionResponseDto) : SpeakingSessionStartOutcome
    data class Blocked(val status: Int, val code: String) : SpeakingSessionStartOutcome
}

/* ---------- 课内跟读真 AI 声调评测（POST /v1/learning/ai/read-aloud-assess） ---------- */

@Serializable
data class CloudReadAloudAssessRequestDto(
    val courseId: String,
    val contentVersion: String,
    val lessonId: String,
    val itemId: String,
    val entryId: String? = null,
    val audioBase64: String,
    val audioMimeType: String = "audio/wav",
)

@Serializable
data class CloudReadAloudAssessResponseDto(
    val referenceText: String = "",
    val granularity: String = "sentence",
    val assessment: CloudReadAloudAssessmentBodyDto = CloudReadAloudAssessmentBodyDto(),
)

@Serializable
data class CloudReadAloudAssessmentBodyDto(
    val overall: CloudReadAloudOverallDto = CloudReadAloudOverallDto(),
    val units: List<CloudReadAloudUnitDto> = emptyList(),
)

@Serializable
data class CloudReadAloudOverallDto(
    val accuracy: Double = 0.0,
    val fluency: Double = 0.0,
    val completeness: Double = 0.0,
    val toneScore: Double? = null,
    val totalScore: Double? = null,
)

@Serializable
data class CloudReadAloudUnitDto(
    val text: String = "",
    val pinyin: String? = null,
    val score: Double = 0.0,
    val expectedTone: Int? = null,
    val detectedTone: Int? = null,
)
