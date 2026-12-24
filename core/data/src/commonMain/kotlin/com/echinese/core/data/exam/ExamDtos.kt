package com.echinese.core.data.exam

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * 后端学习端考试接口（~/code/learn packages/modules/exam/contracts/src/attempt.ts、exam.ts）的响应 / 请求 DTO。
 *
 * - 时间一律 ISO 8601 UTC 字符串，按需用 [parseIsoMillis] 换算；
 * - 部分 / 小部分标题是 LocalizedText（键是 zh-Hans / en / id 这类 locale），用 [normalizedLocales] 转成界面语言键；
 * - 解析宽松：服务端新增字段被 EJson 忽略，缺省字段给默认值，避免老客户端崩溃。
 */

/** GET /v1/exam/exams 与 GET /v1/exam/public/exams 的一项（只列 online 考试；新增字段全带默认值兼容旧后端）。 */
@Serializable
data class ExamSummaryDto(
    val id: String,
    val title: String,
    val updatedAt: String = "",
    val localizedTitle: Map<String, String>? = null,
    val tags: List<String> = emptyList(),
    val totalScore: Double = 0.0,
    val passLine: Double? = null,
    val partCount: Int = 0,
    val questionCount: Int = 0,
    val totalDurationSeconds: Int = 0,
    val publishedAt: String? = null,
)

@Serializable
data class ExamListDto(
    val exams: List<ExamSummaryDto> = emptyList(),
    val nextCursor: String? = null,
)

/** 考试详情里的部分摘要（无题目内容）。timingMode：countdown / recording。 */
@Serializable
data class ExamPartSummaryDto(
    val id: String,
    val title: Map<String, String> = emptyMap(),
    val timingMode: String = "countdown",
    val durationSeconds: Int = 0,
    val questionCount: Int = 0,
)

/** 本人未结束的作答（preparing / in_progress）。 */
@Serializable
data class ExamActiveAttemptDto(
    val id: String,
    val status: String,
)

/** GET /v1/exam/exams/{examId} 与 GET /v1/exam/public/exams/{examId}。 */
@Serializable
data class ExamDetailDto(
    val id: String,
    val title: String,
    val totalScore: Double = 0.0,
    val passLine: Double? = null,
    val parts: List<ExamPartSummaryDto> = emptyList(),
    val activeAttempt: ExamActiveAttemptDto? = null,
    val localizedTitle: Map<String, String>? = null,
)

/** 作答内固定的试卷引用；开始前 hash 为 null。 */
@Serializable
data class ExamAttemptPaperDto(
    val paperId: String = "",
    val version: String = "",
    val hash: String? = null,
)

@Serializable
data class ExamAttemptPartStateDto(
    val partId: String,
    val startedAt: String,
    val deadlineAt: String,
    val endedAt: String? = null,
)

/** 作答状态（不含 sessionId）。status：preparing / in_progress / submitted / finalized。 */
@Serializable
data class ExamAttemptStateDto(
    val id: String,
    val examId: String,
    val status: String,
    val paper: ExamAttemptPaperDto = ExamAttemptPaperDto(),
    val serverTime: String = "",
    val startedAt: String? = null,
    val currentPartId: String? = null,
    val parts: List<ExamAttemptPartStateDto> = emptyList(),
)

/** 考生卷引用的媒体（预下载与录音时长）。 */
@Serializable
data class ExamAttemptMediaDto(
    val assetId: String,
    val mimetype: String = "",
    val bytes: Long = 0,
    val durationMs: Long? = null,
)

/** 考试客户端需要的组件版本（type + payload version）。 */
@Serializable
data class ExamAttemptComponentDto(
    val type: String,
    val version: Int,
)

/** POST /v1/exam/exams/{examId}/attempts：新建 201 带 sessionId；已有未结束作答 200 且 sessionId = null（接管须 claim）。 */
@Serializable
data class PrepareAttemptDto(
    val attempt: ExamAttemptStateDto,
    val sessionId: String? = null,
    val media: List<ExamAttemptMediaDto> = emptyList(),
    val components: List<ExamAttemptComponentDto> = emptyList(),
)

@Serializable
data class ClaimAttemptDto(val sessionId: String)

/** GET /v1/exam/attempts/{id} 的答案行（已清空的不出现）。 */
@Serializable
data class ExamAttemptAnswerDto(
    val questionId: String,
    val response: JsonElement? = null,
    val clientSeq: Int = 0,
    val answeredAt: String = "",
)

/** GET /v1/exam/attempts/{id}：作答状态 + 非空答案 + 媒体清单。 */
@Serializable
data class ExamAttemptDetailDto(
    val id: String,
    val examId: String,
    val status: String,
    val paper: ExamAttemptPaperDto = ExamAttemptPaperDto(),
    val serverTime: String = "",
    val startedAt: String? = null,
    val currentPartId: String? = null,
    val parts: List<ExamAttemptPartStateDto> = emptyList(),
    val answers: List<ExamAttemptAnswerDto> = emptyList(),
    val media: List<ExamAttemptMediaDto> = emptyList(),
) {
    fun state(): ExamAttemptStateDto =
        ExamAttemptStateDto(id, examId, status, paper, serverTime, startedAt, currentPartId, parts)
}

/** PUT answers 的一条。 */
@Serializable
data class SaveAnswerItemDto(
    val questionId: String,
    val response: JsonObject?,
    val clientSeq: Int,
    val answeredAt: String,
)

@Serializable
data class SaveAnswersRequestDto(
    val sessionId: String,
    val answers: List<SaveAnswerItemDto>,
)

/** 逐条保存结果：saved / stale / rejected（reason：unknown_question / invalid_response / part_not_started / part_closed / submitted）。 */
@Serializable
data class SaveAnswerResultDto(
    val questionId: String,
    val status: String,
    val reason: String? = null,
)

@Serializable
data class SaveAnswersResponseDto(
    val results: List<SaveAnswerResultDto> = emptyList(),
    val attempt: ExamAttemptStateDto? = null,
)

@Serializable
data class SessionRequestDto(val sessionId: String)

/** GET /v1/exam/attempts 的一项（不含 preparing）。 */
@Serializable
data class ExamAttemptListItemDto(
    val id: String,
    val examId: String,
    val examTitle: String = "",
    val status: String,
    val startedAt: String = "",
    val submittedAt: String? = null,
    val total: Double? = null,
    val maxTotal: Double? = null,
)

@Serializable
data class ExamAttemptListDto(
    val attempts: List<ExamAttemptListItemDto> = emptyList(),
    val nextCursor: String? = null,
)

@Serializable
data class ExamResultSectionDto(
    val sectionId: String,
    val title: Map<String, String>? = null,
    val correctCount: Int = 0,
    val pointCount: Int = 0,
)

@Serializable
data class ExamResultPartDto(
    val partId: String,
    val title: Map<String, String> = emptyMap(),
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
    val sections: List<ExamResultSectionDto> = emptyList(),
)

@Serializable
data class ExamResultValueDto(
    val total: Double,
    val maxTotal: Double,
    val passLine: Double? = null,
    val passed: Boolean? = null,
    val finalizedAt: String = "",
    val parts: List<ExamResultPartDto> = emptyList(),
)

@Serializable
data class ExamLateQuestionDto(
    val questionId: String,
    val numbers: List<Int> = emptyList(),
)

@Serializable
data class ExamObjectiveScoreDto(
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
)

/** 主观写作阶段判分进度：writing = "ai_scoring" | "awaiting_teacher"。 */
@Serializable
data class ExamGradingProgressDto(
    val objective: ExamObjectiveScoreDto? = null,
    val writing: String? = null,
    val pendingCount: Int = 0,
)

/** GET /v1/exam/attempts/{id}/result：已交卷未判分时 result = null（writing = awaiting_teacher 时展示待老师评分态）。 */
@Serializable
data class ExamAttemptResultDto(
    val attemptId: String,
    val examId: String = "",
    val examTitle: String = "",
    val status: String = "submitted",
    val submitReason: String = "user",
    val submittedAt: String = "",
    val reviewPolicy: String = "full",
    val result: ExamResultValueDto? = null,
    val grading: ExamGradingProgressDto? = null,
    val lateQuestions: List<ExamLateQuestionDto> = emptyList(),
    val localizedTitle: Map<String, String>? = null,
)

@Serializable
data class ExamRubricBreakdownDto(
    val rubricItemId: String = "",
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
)

/** 逐题回看的一个计分点：outcome correct / partial / incorrect；source auto / ai / human；可带人工维度分与老师评语。 */
@Serializable
data class ExamReviewPointDto(
    val questionId: String,
    val pointId: String = "",
    val partId: String = "",
    val sectionId: String = "",
    val number: Int,
    val outcome: String,
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
    val source: String = "auto",
    val breakdown: List<ExamRubricBreakdownDto>? = null,
    val feedback: String? = null,
)

/** GET /v1/exam/attempts/{id}/review：策略 score 或未判完分时 points = null。 */
@Serializable
data class ExamAttemptReviewDto(
    val attemptId: String,
    val status: String = "submitted",
    val reviewPolicy: String = "full",
    val points: List<ExamReviewPointDto>? = null,
)

/** RFC 9457 problem+json（只取客户端分支要用的 code / status / detail）。 */
@Serializable
internal data class ExamProblemDto(
    val code: String? = null,
    val status: Int? = null,
    val title: String? = null,
    val detail: String? = null,
)
