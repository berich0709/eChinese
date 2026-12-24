package com.echinese.core.data.net

import com.echinese.core.data.ai.CloudAiDiagnosticReportDto
import com.echinese.core.data.ai.CloudAiDiagnosticRequestDto
import com.echinese.core.data.ai.CloudAiError
import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.ai.normalizeCloudLocale
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.placement.CloudPlacementApi
import com.echinese.core.data.placement.CloudPlacementAttemptDetailDto
import com.echinese.core.data.placement.CloudPlacementAttemptListDto
import com.echinese.core.data.placement.CloudPlacementClaimRequestDto
import com.echinese.core.data.placement.CloudPlacementClaimResponseDto
import com.echinese.core.data.placement.CloudPlacementMediaBytes
import com.echinese.core.data.placement.CloudPlacementPackageDto
import com.echinese.core.data.placement.CloudPlacementRouteRequestDto
import com.echinese.core.data.placement.CloudPlacementRouteResponseDto
import com.echinese.core.data.placement.CloudPlacementScoreRequestDto
import com.echinese.core.data.placement.CloudPlacementScoreResponseDto
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException

/**
 * 后端双维短摸底 HTTP 实现（REQ-023，完整实现全部 8 个学习端端点）：
 *
 * - `active` / `route` / `score`：游客不带 Bearer，登录态自动带 Bearer；
 * - `media`：匿名白名单媒体流（支持单段 Range 206）与 [mediaUrl] 拼接 helper；
 * - `claim` / `attempts` / `attemptDetail` / `diagnose`：需有效登录态 Bearer。
 */
class HttpCloudPlacementApi(
    private val config: ApiConfig,
    private val client: HttpClient,
) : CloudPlacementApi {

    constructor(config: ApiConfig, engine: HttpClientEngine) : this(config, apiClient(config, engine))

    override fun close() {
        client.close()
    }

    override suspend fun activePackage(
        subject: String,
        session: Session?,
    ): CloudAiResult<CloudPlacementPackageDto> {
        if (!config.enabled) return notConfiguredResult()
        val cleanSubject = subject.trim().ifEmpty { DEFAULT_SUBJECT }
        return executeJson(CloudPlacementPackageDto.serializer()) {
            client.get(endpoint(PATH_ACTIVE)) {
                bearer(session)
                parameter("subject", cleanSubject)
            }
        }
    }

    override fun mediaUrl(configId: String, assetId: String): String {
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return ""
        val safeConfig = configId.trim().encodeURLPathPart()
        val safeAsset = assetId.trim().encodeURLPathPart()
        if (safeConfig.isEmpty() || safeAsset.isEmpty()) return ""
        return "$base/$PATH_MEDIA/$safeConfig/$safeAsset"
    }

    override suspend fun fetchMedia(
        configId: String,
        assetId: String,
        rangeHeader: String?,
    ): CloudAiResult<CloudPlacementMediaBytes> {
        if (!config.enabled) return notConfiguredResult()
        val url = mediaUrl(configId, assetId)
        if (url.isEmpty()) {
            return CloudAiResult.Failure(
                CloudAiError(kind = CloudAiErrorKind.Unsupported, status = 422, code = "validation_failed"),
            )
        }
        val response = try {
            client.get(url) {
                rangeHeader?.trim()?.takeIf { it.isNotEmpty() }?.let { header(HttpHeaders.Range, it) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (timeout: HttpRequestTimeoutException) {
            return CloudAiResult.Failure(CloudAiError(kind = CloudAiErrorKind.Offline, detail = timeout.message))
        } catch (io: IOException) {
            return CloudAiResult.Failure(CloudAiError(kind = CloudAiErrorKind.Offline, detail = io.message))
        } catch (error: Exception) {
            return CloudAiResult.Failure(CloudAiError(kind = CloudAiErrorKind.Offline, detail = error.message))
        }
        if (!response.status.isSuccess()) {
            val text = runCatching { response.bodyAsText() }.getOrDefault("")
            return CloudAiResult.Failure(mapCloudProblemError(response.status.value, text))
        }
        val bytes = try {
            response.bodyAsBytes()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return CloudAiResult.Failure(CloudAiError(kind = CloudAiErrorKind.Offline, detail = error.message))
        }
        return CloudAiResult.Success(
            CloudPlacementMediaBytes(
                bytes = bytes,
                contentType = response.headers[HttpHeaders.ContentType].orEmpty(),
                etag = response.headers[HttpHeaders.ETag],
                status = response.status.value,
            ),
        )
    }

    override suspend fun route(
        request: CloudPlacementRouteRequestDto,
        session: Session?,
    ): CloudAiResult<CloudPlacementRouteResponseDto> {
        if (!config.enabled) return notConfiguredResult()
        return executeJson(CloudPlacementRouteResponseDto.serializer()) {
            client.post(endpoint(PATH_ROUTE)) {
                if (!bearer(session)) applyTrustedOrigin()
                contentType(ContentType.Application.Json)
                setBody(CloudWireJson.encodeToString(CloudPlacementRouteRequestDto.serializer(), request))
            }
        }
    }

    override suspend fun score(
        request: CloudPlacementScoreRequestDto,
        session: Session?,
    ): CloudAiResult<CloudPlacementScoreResponseDto> {
        if (!config.enabled) return notConfiguredResult()
        val normalized = request.copy(locale = request.locale?.let { normalizeCloudLocale(it) })
        return executeJson(CloudPlacementScoreResponseDto.serializer()) {
            client.post(endpoint(PATH_SCORE)) {
                if (!bearer(session)) applyTrustedOrigin()
                contentType(ContentType.Application.Json)
                setBody(CloudWireJson.encodeToString(CloudPlacementScoreRequestDto.serializer(), normalized))
            }
        }
    }

    override suspend fun claim(
        session: Session?,
        request: CloudPlacementClaimRequestDto,
    ): CloudAiResult<CloudPlacementClaimResponseDto> {
        val authed = requireAuthed(session) ?: return unauthenticatedResult()
        if (!config.enabled) return notConfiguredResult()
        return executeJson(CloudPlacementClaimResponseDto.serializer()) {
            client.post(endpoint(PATH_CLAIM)) {
                bearer(authed)
                contentType(ContentType.Application.Json)
                setBody(CloudWireJson.encodeToString(CloudPlacementClaimRequestDto.serializer(), request))
            }
        }
    }

    override suspend fun attempts(
        session: Session?,
        subject: String?,
        cursor: String?,
        limit: Int,
    ): CloudAiResult<CloudPlacementAttemptListDto> {
        val authed = requireAuthed(session) ?: return unauthenticatedResult()
        if (!config.enabled) return notConfiguredResult()
        val clampedLimit = limit.coerceIn(1, MAX_ATTEMPTS_LIMIT)
        return executeJson(CloudPlacementAttemptListDto.serializer()) {
            client.get(endpoint(PATH_ATTEMPTS)) {
                bearer(authed)
                subject?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("subject", it) }
                cursor?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("cursor", it) }
                parameter("limit", clampedLimit)
            }
        }
    }

    override suspend fun attemptDetail(
        session: Session?,
        attemptId: String,
        locale: String?,
    ): CloudAiResult<CloudPlacementAttemptDetailDto> {
        val authed = requireAuthed(session) ?: return unauthenticatedResult()
        if (!config.enabled) return notConfiguredResult()
        val safeId = attemptId.trim()
        if (safeId.isEmpty()) {
            return CloudAiResult.Failure(
                CloudAiError(kind = CloudAiErrorKind.Unsupported, status = 422, code = "validation_failed"),
            )
        }
        return executeJson(CloudPlacementAttemptDetailDto.serializer()) {
            client.get(endpoint("$PATH_ATTEMPTS/${safeId.encodeURLPathPart()}")) {
                bearer(authed)
                locale?.takeIf { it.isNotBlank() }?.let { parameter("locale", normalizeCloudLocale(it)) }
            }
        }
    }

    override suspend fun diagnose(
        session: Session?,
        attemptId: String,
        locale: String,
        retryFailed: Boolean,
    ): CloudAiResult<CloudAiDiagnosticReportDto> {
        val authed = requireAuthed(session) ?: return unauthenticatedResult()
        if (!config.enabled) return notConfiguredResult()
        val safeId = attemptId.trim()
        if (safeId.isEmpty()) {
            return CloudAiResult.Failure(
                CloudAiError(kind = CloudAiErrorKind.Unsupported, status = 422, code = "validation_failed"),
            )
        }
        val payload = CloudAiDiagnosticRequestDto(
            locale = normalizeCloudLocale(locale),
            retryFailed = retryFailed,
        )
        return executeJson(CloudAiDiagnosticReportDto.serializer()) {
            client.post(endpoint("$PATH_ATTEMPTS/${safeId.encodeURLPathPart()}/diagnose")) {
                bearer(authed)
                contentType(ContentType.Application.Json)
                setBody(CloudWireJson.encodeToString(CloudAiDiagnosticRequestDto.serializer(), payload))
            }
        }
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyTrustedOrigin() {
        val origin = config.origin.trim().trimEnd('/').ifEmpty { config.baseUrl.trim().trimEnd('/') }
        if (origin.isNotEmpty()) {
            header(HttpHeaders.Origin, origin)
        }
    }

    private fun requireAuthed(session: Session?): Session? =
        session?.takeIf { ApiAuth.bearerToken(it) != null }

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    private companion object {
        const val DEFAULT_SUBJECT = "zh"
        const val MAX_ATTEMPTS_LIMIT = 50
        const val PATH_ACTIVE = "v1/learning/placement/active"
        const val PATH_MEDIA = "v1/learning/placement/media"
        const val PATH_ROUTE = "v1/learning/placement/route"
        const val PATH_SCORE = "v1/learning/placement/score"
        const val PATH_CLAIM = "v1/learning/placement/claim"
        const val PATH_ATTEMPTS = "v1/learning/placement/attempts"
    }
}

/** 壳层工厂函数：Ktor 类型留在 core:data 内部。 */
fun createCloudPlacementApi(config: ApiConfig): CloudPlacementApi =
    HttpCloudPlacementApi(config, apiClient(config, defaultApiEngine()))
