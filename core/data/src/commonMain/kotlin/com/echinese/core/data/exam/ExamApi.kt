package com.echinese.core.data.exam

import kotlinx.serialization.json.JsonObject

/*
 * 后端学习端考试接口（/v1/exam/，REQ-006）。实现见 core/data/net/HttpLearnExamApi.kt。
 *
 * 失败统一抛 [ExamApiException]：status = HTTP 状态码（离线 / 超时为 0），code = problem+json 的 code
 * （exam_session_replaced、exam_paper_updated、not_found …）。调用方按 [ExamApiException.isUnavailable]
 * 判断「后端没有考试模块 / 没权限 / 离线」并静默回退到本地演示卷。
 */
interface ExamApi {
    /** 公开只读上线考试列表（GET /v1/exam/public/exams，游客可浏览，不带 Bearer；404/失败优雅返回空列表）。 */
    suspend fun publicExams(maxPages: Int = 5): List<ExamSummaryDto> = emptyList()
    /** 公开只读上线考试详情（GET /v1/exam/public/exams/{examId}，不带 Bearer；404/失败返回 null）。 */
    suspend fun publicExam(examId: String): ExamDetailDto? = null
    /** 上线考试列表（翻完 cursor 页，最多 [maxPages] 页）。 */
    suspend fun exams(maxPages: Int = 5): List<ExamSummaryDto>
    suspend fun exam(examId: String): ExamDetailDto
    /** 准备：新建返回 sessionId；已有未结束作答返回它且 sessionId = null。 */
    suspend fun prepare(examId: String): PrepareAttemptDto
    suspend fun start(attemptId: String, sessionId: String): ExamAttemptStateDto
    suspend fun claim(attemptId: String): ClaimAttemptDto
    /** 本人已开始的作答（不含 preparing）。 */
    suspend fun attempts(maxPages: Int = 3): List<ExamAttemptListItemDto>
    suspend fun attempt(attemptId: String, sessionId: String? = null): ExamAttemptDetailDto
    /** paper.json 原文（考生投影，无答案）。 */
    suspend fun paper(attemptId: String): JsonObject
    suspend fun saveAnswers(attemptId: String, request: SaveAnswersRequestDto): SaveAnswersResponseDto
    suspend fun finishPart(attemptId: String, partId: String, sessionId: String): ExamAttemptStateDto
    suspend fun submit(attemptId: String, sessionId: String): ExamAttemptStateDto
    suspend fun result(attemptId: String): ExamAttemptResultDto
    suspend fun review(attemptId: String): ExamAttemptReviewDto
    /** review.json 原文（reviewPolicy = full 才有，否则 403）。 */
    suspend fun reviewContent(attemptId: String): JsonObject
    /** 试卷媒体地址（需要鉴权：播放器 / 预取要带 Authorization 头）。 */
    fun mediaUrl(attemptId: String, assetId: String): String
    fun close() {}
}

/** 考试接口失败：[status] 0 表示网络不可达 / 超时；[code] 是 problem+json 的 code。 */
class ExamApiException(
    val status: Int,
    val code: String? = null,
    message: String? = null,
    cause: Throwable? = null,
) : Exception(message ?: "exam api $status ${code.orEmpty()}", cause) {

    /** 后端没有部署考试模块（404）、没有权限 / 未验证（401 / 403）、离线：整块功能静默降级。 */
    val isUnavailable: Boolean
        get() = status == 0 || status == HTTP_UNAUTHORIZED || status == HTTP_FORBIDDEN ||
            (status == HTTP_NOT_FOUND && (code == null || code == CODE_NOT_FOUND))

    val isSessionReplaced: Boolean get() = code == CODE_SESSION_REPLACED
    val isPaperUpdated: Boolean get() = code == CODE_PAPER_UPDATED
    val isVerificationRequired: Boolean
        get() = status == HTTP_FORBIDDEN &&
            (code == CODE_CONTACT_VERIFICATION_REQUIRED || code == CODE_EMAIL_VERIFICATION_REQUIRED)

    companion object {
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        const val HTTP_NOT_FOUND = 404
        const val HTTP_CONFLICT = 409
        const val CODE_NOT_FOUND = "not_found"
        const val CODE_CONTACT_VERIFICATION_REQUIRED = "contact_verification_required"
        const val CODE_EMAIL_VERIFICATION_REQUIRED = "email_verification_required"
        const val CODE_SESSION_REPLACED = "exam_session_replaced"
        const val CODE_PAPER_UPDATED = "exam_paper_updated"
        const val CODE_ATTEMPT_CLOSED = "exam_attempt_closed"
        const val CODE_NOT_SUBMITTED = "exam_attempt_not_submitted"
        const val CODE_PAPER_INCOMPATIBLE = "exam_paper_incompatible"
        const val CODE_ADMISSION_DENIED = "exam_admission_denied"
    }
}
