package com.echinese.core.data.ai

import com.echinese.core.model.account.Session

/**
 * 后端 C 端真实 AI 接口（REQ-024，3 个端点）：
 *
 * - `GET /v1/learning/ai/quota`：查询当日配额与 3 个 C 端 AI 场景开关；
 * - `POST /v1/learning/ai/question-explain`：课内错题 / 模考回看一键 AI 追问；
 * - `POST /v1/learning/ai/exam-diagnostics/{attemptId}`：已出分模考 AI 母语诊断报告。
 *
 * 约定：401/403/404/409/422/429/5xx 与网络异常一律返回 [CloudAiResult.Failure]，绝不抛出未捕获异常。
 */
interface CloudLearningAiApi {
    suspend fun quota(session: Session?): CloudAiResult<CloudAiQuotaResponseDto>

    suspend fun explainQuestion(
        session: Session?,
        request: CloudAiQuestionExplainRequest,
    ): CloudAiResult<CloudAiQuestionExplainResponseDto>

    suspend fun examDiagnostics(
        session: Session?,
        attemptId: String,
        locale: String,
        retryFailed: Boolean = false,
    ): CloudAiResult<CloudAiDiagnosticReportDto>

    fun close() {}
}

/** 离线 / Demo / 单测默认空实现：不发请求，优雅返回 NotFound，便于界面无缝降级。 */
object NoopCloudLearningAiApi : CloudLearningAiApi {
    private val notAvailable = CloudAiResult.Failure(
        CloudAiError(kind = CloudAiErrorKind.NotFound, status = 404, code = "not_configured"),
    )

    override suspend fun quota(session: Session?): CloudAiResult<CloudAiQuotaResponseDto> = notAvailable

    override suspend fun explainQuestion(
        session: Session?,
        request: CloudAiQuestionExplainRequest,
    ): CloudAiResult<CloudAiQuestionExplainResponseDto> = notAvailable

    override suspend fun examDiagnostics(
        session: Session?,
        attemptId: String,
        locale: String,
        retryFailed: Boolean,
    ): CloudAiResult<CloudAiDiagnosticReportDto> = notAvailable
}
