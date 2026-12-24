package com.echinese.core.data.placement

import com.echinese.core.data.ai.CloudAiDiagnosticReportDto
import com.echinese.core.data.ai.CloudRemedialLessonDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/*
 * 后端双维短摸底（REQ-023，8 个学习端端点）请求与响应 DTO。
 * 严格对齐 learn/packages/modules/learning/contracts/src/placement.ts。
 */

/** 学习者背景枚举常量。 */
object CloudPlacementBackgrounds {
    const val HERITAGE_ORAL: String = "heritage_oral"
    const val NON_HERITAGE_ZERO: String = "non_heritage_zero"
    const val SOME_STUDY: String = "some_study"
}

/** 摸底分卷与维度常量。 */
object CloudPlacementConstants {
    const val BRANCH_LOW: String = "low"
    const val BRANCH_MID: String = "mid"
    const val BRANCH_HIGH: String = "high"
    const val DIM_ORAL: String = "oral"
    const val DIM_LITERACY: String = "literacy"
    const val PROFILE_BALANCED: String = "balanced"
    const val PROFILE_ORAL_AHEAD: String = "oral_ahead"
    const val PROFILE_LITERACY_AHEAD: String = "literacy_ahead"
    const val AI_LOCKED_LOGIN_REQUIRED: String = "login_required"
}

// ── GET /v1/learning/placement/active ──

@Serializable
data class CloudPlacementMediaRefDto(
    val kind: String = "media",
    val id: String = "",
)

@Serializable
data class CloudPlacementMediaDto(
    val assetId: String,
    val mimetype: String = "",
    val bytes: Long = 0L,
    val durationMs: Long? = null,
)

@Serializable
data class CloudPlacementRecordingCueDto(
    val targetId: String,
    val startMs: Long = 0L,
    val endMs: Long? = null,
)

@Serializable
data class CloudPlacementRecordingDto(
    val audio: CloudPlacementMediaRefDto? = null,
    val cues: List<CloudPlacementRecordingCueDto> = emptyList(),
)

@Serializable
data class CloudPlacementComponentDto(
    val id: String,
    val type: String,
    val version: Int = 1,
    val publicPayload: JsonElement? = null,
)

/** 兼容后端 `{key}` 与 `{text: LocalizedText}` 两种题干指导语联合形态。 */
@Serializable
data class CloudPlacementInstructionDto(
    val key: String? = null,
    val text: Map<String, String>? = null,
)

@Serializable
data class CloudPlacementStemDto(
    val instruction: CloudPlacementInstructionDto = CloudPlacementInstructionDto(),
    val content: CloudPlacementComponentDto? = null,
)

@Serializable
data class CloudPlacementQuestionDto(
    val id: String,
    val groupId: String? = null,
    val stem: CloudPlacementStemDto = CloudPlacementStemDto(),
    val materials: List<CloudPlacementComponentDto> = emptyList(),
    val component: CloudPlacementComponentDto,
    val mediaRefs: List<CloudPlacementMediaRefDto>? = null,
)

@Serializable
data class CloudPlacementSectionDto(
    val id: String,
    val title: Map<String, String>? = null,
    val instruction: Map<String, String>? = null,
    val dimension: String = CloudPlacementConstants.DIM_ORAL,
    val questions: List<CloudPlacementQuestionDto> = emptyList(),
)

@Serializable
data class CloudPlacementPartDto(
    val id: String,
    val title: Map<String, String> = emptyMap(),
    val recording: CloudPlacementRecordingDto? = null,
    val sections: List<CloudPlacementSectionDto> = emptyList(),
)

@Serializable
data class CloudPlacementBranchesDto(
    val low: CloudPlacementPartDto,
    val mid: CloudPlacementPartDto,
    val high: CloudPlacementPartDto,
)

@Serializable
data class CloudPlacementPackageDto(
    val configId: String,
    val subject: String = "zh",
    val title: Map<String, String> = emptyMap(),
    val paperId: String = "",
    val paperVersion: String = "",
    val routingPart: CloudPlacementPartDto,
    val branches: CloudPlacementBranchesDto,
    val sectionDimensions: Map<String, String> = emptyMap(),
    val mediaBasePath: String = "",
    val media: List<CloudPlacementMediaDto> = emptyList(),
)

/** GET /v1/learning/placement/media/{configId}/{assetId} 字节响应。 */
data class CloudPlacementMediaBytes(
    val bytes: ByteArray,
    val contentType: String = "",
    val etag: String? = null,
    val status: Int = 200,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CloudPlacementMediaBytes) return false
        return status == other.status &&
            contentType == other.contentType &&
            etag == other.etag &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + contentType.hashCode()
        result = 31 * result + (etag?.hashCode() ?: 0)
        result = 31 * result + status
        return result
    }
}

// ── POST /v1/learning/placement/route & /score ──

/** 单题客观作答；用户点「我不会，跳过」时 skipped = true 且 response = JsonNull。 */
@Serializable
data class CloudPlacementAnswerInputDto(
    val questionId: String,
    val skipped: Boolean = false,
    val response: JsonElement = JsonNull,
    val durationMs: Int? = null,
)

@Serializable
data class CloudPlacementRouteRequestDto(
    val configId: String,
    val heritageBackground: String,
    val answers: List<CloudPlacementAnswerInputDto>,
)

@Serializable
data class CloudPlacementStage1SummaryDto(
    val correctCount: Int = 0,
    val totalCount: Int = 0,
    val skippedCount: Int = 0,
    val accuracy: Double = 0.0,
)

@Serializable
data class CloudPlacementRouteResponseDto(
    val routedBranch: String,
    val stage1Summary: CloudPlacementStage1SummaryDto = CloudPlacementStage1SummaryDto(),
)

@Serializable
data class CloudPlacementScoreRequestDto(
    val configId: String,
    val clientAttemptId: String,
    val heritageBackground: String,
    val routedBranch: String,
    val answers: List<CloudPlacementAnswerInputDto>,
    val locale: String? = null,
)

@Serializable
data class CloudPlacementDimensionScoreDto(
    val band: String = "L0",
    val correctCount: Int = 0,
    val totalCount: Int = 0,
    val skippedCount: Int = 0,
    val accuracy: Double = 0.0,
)

@Serializable
data class CloudPlacementRecommendedCourseDto(
    val courseId: String,
    val title: Map<String, String> = emptyMap(),
    val reasonCode: String = "",
)

@Serializable
data class CloudPlacementScoreResponseDto(
    val attemptId: String? = null,
    val configId: String = "",
    val subject: String = "zh",
    val heritageBackground: String = "",
    val routedBranch: String = "",
    val oral: CloudPlacementDimensionScoreDto = CloudPlacementDimensionScoreDto(),
    val literacy: CloudPlacementDimensionScoreDto = CloudPlacementDimensionScoreDto(),
    val profileKind: String = CloudPlacementConstants.PROFILE_BALANCED,
    val weakEntryIds: List<String> = emptyList(),
    val recommendedCourses: List<CloudPlacementRecommendedCourseDto> = emptyList(),
    val remedialLessons: List<CloudRemedialLessonDto> = emptyList(),
    val guestClaimToken: String? = null,
    val aiLockedReason: String? = null,
    val completedAt: String = "",
)

// ── POST /claim & GET /attempts & GET /attempts/{id} ──

@Serializable
data class CloudPlacementClaimRequestDto(
    val clientAttemptId: String,
    val guestClaimToken: String,
)

@Serializable
data class CloudPlacementAttemptSummaryDto(
    val id: String,
    val configId: String = "",
    val subject: String = "zh",
    val paperId: String = "",
    val paperVersion: String = "",
    val heritageBackground: String = "",
    val routedBranch: String = "",
    val oral: CloudPlacementDimensionScoreDto = CloudPlacementDimensionScoreDto(),
    val literacy: CloudPlacementDimensionScoreDto = CloudPlacementDimensionScoreDto(),
    val profileKind: String = CloudPlacementConstants.PROFILE_BALANCED,
    val weakEntryIds: List<String> = emptyList(),
    val recommendedCourseIds: List<String> = emptyList(),
    val sourceMode: String = "direct",
    val completedAt: String = "",
    val createdAt: String = "",
)

@Serializable
data class CloudPlacementClaimResponseDto(
    val attemptId: String,
    val claimed: Boolean = false,
    val attempt: CloudPlacementAttemptSummaryDto,
)

@Serializable
data class CloudPlacementAttemptListDto(
    val attempts: List<CloudPlacementAttemptSummaryDto> = emptyList(),
    val nextCursor: String? = null,
)

@Serializable
data class CloudPlacementAnswerEvidenceDto(
    val questionId: String,
    val pointId: String = "",
    val dimension: String = CloudPlacementConstants.DIM_ORAL,
    val outcome: String = "incorrect",
    val skipped: Boolean = false,
    val entryIds: List<String> = emptyList(),
)

@Serializable
data class CloudPlacementAttemptDetailDto(
    val attempt: CloudPlacementAttemptSummaryDto,
    val evidences: List<CloudPlacementAnswerEvidenceDto> = emptyList(),
    val recommendedCourses: List<CloudPlacementRecommendedCourseDto> = emptyList(),
    val remedialLessons: List<CloudRemedialLessonDto> = emptyList(),
    val diagnosticReport: CloudAiDiagnosticReportDto? = null,
)
