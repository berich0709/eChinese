package com.echinese.core.data.placement

import com.echinese.core.data.ai.CloudAiDiagnosticReportDto
import com.echinese.core.data.ai.CloudAiError
import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.model.account.Session

/**
 * 后端双维短摸底接口（REQ-023，完整覆盖全部 8 个学习端端点）：
 *
 * 1. `GET /v1/learning/placement/active`（游客不带 Bearer，登录带 Bearer）
 * 2. `GET /v1/learning/placement/media/{configId}/{assetId}`（+ [mediaUrl] URL 拼接 helper）
 * 3. `POST /v1/learning/placement/route`（游客不带 Bearer，登录带 Bearer）
 * 4. `POST /v1/learning/placement/score`（游客不带 Bearer 返 HMAC `guestClaimToken`，登录带 Bearer 直接落库）
 * 5. `POST /v1/learning/placement/claim`（需 Bearer）
 * 6. `GET /v1/learning/placement/attempts`（需 Bearer）
 * 7. `GET /v1/learning/placement/attempts/{attemptId}`（需 Bearer）
 * 8. `POST /v1/learning/placement/attempts/{attemptId}/diagnose`（需 Bearer）
 */
interface CloudPlacementApi {
    suspend fun activePackage(
        subject: String = "zh",
        session: Session? = null,
    ): CloudAiResult<CloudPlacementPackageDto>

    /** 拼装摸底卷白名单媒体完整地址（供 ExoPlayer / Coil 加载）。 */
    fun mediaUrl(configId: String, assetId: String): String

    suspend fun fetchMedia(
        configId: String,
        assetId: String,
        rangeHeader: String? = null,
    ): CloudAiResult<CloudPlacementMediaBytes>

    suspend fun route(
        request: CloudPlacementRouteRequestDto,
        session: Session? = null,
    ): CloudAiResult<CloudPlacementRouteResponseDto>

    suspend fun score(
        request: CloudPlacementScoreRequestDto,
        session: Session? = null,
    ): CloudAiResult<CloudPlacementScoreResponseDto>

    suspend fun claim(
        session: Session?,
        request: CloudPlacementClaimRequestDto,
    ): CloudAiResult<CloudPlacementClaimResponseDto>

    suspend fun attempts(
        session: Session?,
        subject: String? = null,
        cursor: String? = null,
        limit: Int = DEFAULT_ATTEMPTS_LIMIT,
    ): CloudAiResult<CloudPlacementAttemptListDto>

    suspend fun attemptDetail(
        session: Session?,
        attemptId: String,
        locale: String? = null,
    ): CloudAiResult<CloudPlacementAttemptDetailDto>

    suspend fun diagnose(
        session: Session?,
        attemptId: String,
        locale: String,
        retryFailed: Boolean = false,
    ): CloudAiResult<CloudAiDiagnosticReportDto>

    fun close() {}

    companion object {
        const val DEFAULT_ATTEMPTS_LIMIT: Int = 10
    }
}

/** 离线 / Demo / 单测用空实现：绝不发网络请求，统一返回 404 便于静默降级至本地 3 目的快测。 */
object NoopCloudPlacementApi : CloudPlacementApi {
    private val notAvailable = CloudAiResult.Failure(
        CloudAiError(kind = CloudAiErrorKind.NotFound, status = 404, code = "not_configured"),
    )

    override suspend fun activePackage(
        subject: String,
        session: Session?,
    ): CloudAiResult<CloudPlacementPackageDto> = notAvailable

    override fun mediaUrl(configId: String, assetId: String): String = ""

    override suspend fun fetchMedia(
        configId: String,
        assetId: String,
        rangeHeader: String?,
    ): CloudAiResult<CloudPlacementMediaBytes> = notAvailable

    override suspend fun route(
        request: CloudPlacementRouteRequestDto,
        session: Session?,
    ): CloudAiResult<CloudPlacementRouteResponseDto> = notAvailable

    override suspend fun score(
        request: CloudPlacementScoreRequestDto,
        session: Session?,
    ): CloudAiResult<CloudPlacementScoreResponseDto> = notAvailable

    override suspend fun claim(
        session: Session?,
        request: CloudPlacementClaimRequestDto,
    ): CloudAiResult<CloudPlacementClaimResponseDto> = notAvailable

    override suspend fun attempts(
        session: Session?,
        subject: String?,
        cursor: String?,
        limit: Int,
    ): CloudAiResult<CloudPlacementAttemptListDto> = notAvailable

    override suspend fun attemptDetail(
        session: Session?,
        attemptId: String,
        locale: String?,
    ): CloudAiResult<CloudPlacementAttemptDetailDto> = notAvailable

    override suspend fun diagnose(
        session: Session?,
        attemptId: String,
        locale: String,
        retryFailed: Boolean,
    ): CloudAiResult<CloudAiDiagnosticReportDto> = notAvailable
}
