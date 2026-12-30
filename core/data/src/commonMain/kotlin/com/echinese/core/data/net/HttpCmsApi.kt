package com.echinese.core.data.net

import com.echinese.core.data.ai.normalizeCloudLocale
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.cms.CmsApi
import com.echinese.core.data.cms.CmsChannel
import com.echinese.core.data.cms.CmsChannelsResponseDto
import com.echinese.core.data.cms.CmsFeedbackRequest
import com.echinese.core.data.cms.CmsFeedbackResponse
import com.echinese.core.data.cms.CmsNotification
import com.echinese.core.data.cms.CmsNotificationsResponseDto
import com.echinese.core.data.cms.CmsPage
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.cms.CmsPlacementsResponseDto
import com.echinese.core.data.cms.CmsSlots
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

/**
 * 内容运营（`/v1/cms` 系列端点）HTTP 客户端实现（REQ-021）：
 * - 公开只读，不发 Authorization / Cookie；
 * - 显式通过 query `locale` 决定多语言响应，契合服务端缓存策略；
 * - 404、非 2xx、网络异常或解析失败一律静默降级返回空列表 / null，确保离线与老后端零退化。
 */
class HttpCmsApi(
    private val config: ApiConfig,
    private val client: HttpClient,
    private val session: () -> Session? = { null },
    private val cacheTtlMs: Long = 0L,
) : CmsApi {
    private var preferHomeBannerSlot: Boolean = false
    private val placementCacheLock = Mutex()
    private val placementCache = mutableMapOf<String, Pair<TimeSource.Monotonic.ValueTimeMark, List<CmsPlacement>>>()

    constructor(config: ApiConfig, engine: HttpClientEngine) : this(config, apiClient(config, engine))

    override fun close() {
        client.close()
    }

    override suspend fun channels(locale: String?): List<CmsChannel> = safeOrDefault(emptyList()) {
        val rawLoc = rawQueryLocale(locale)
        var response = client.get(endpoint("v1/cms/channels")) {
            rawLoc?.let { parameter("locale", it) }
        }
        val normLoc = rawLoc?.let(::normalizeCloudLocale)
        if (response.status.value == 422 && normLoc != null && normLoc != rawLoc) {
            response = client.get(endpoint("v1/cms/channels")) { parameter("locale", normLoc) }
        }
        if (!response.status.isSuccess()) return@safeOrDefault emptyList()
        val dto = EJson.decodeFromString(CmsChannelsResponseDto.serializer(), response.bodyAsText())
        dto.channels
            .filter { it.slug.isNotBlank() && it.label.isNotBlank() }
            .sortedBy { it.sortOrder }
    }

    override suspend fun placements(
        slot: String,
        locale: String?,
        scenario: String?,
        limit: Int,
    ): List<CmsPlacement> = safeOrDefault(emptyList()) {
        val cleanSlot = slot.trim()
        if (cleanSlot.isEmpty()) return@safeOrDefault emptyList()
        val effectiveSlot = if (cleanSlot == CmsSlots.HOME_NOTICE && preferHomeBannerSlot) HOME_BANNER_SLOT else cleanSlot
        val rawLoc = rawQueryLocale(locale)
        val clamped = limit.coerceIn(1, MAX_PLACEMENT_LIMIT)
        val cleanScenario = scenario?.trim()?.takeIf { it.isNotEmpty() }
        val cacheKey = "$effectiveSlot|${rawLoc.orEmpty()}|${cleanScenario.orEmpty()}|$clamped"
        if (cacheTtlMs > 0L) {
            placementCacheLock.withLock {
                placementCache[cacheKey]?.takeIf { it.first.elapsedNow().inWholeMilliseconds < cacheTtlMs }?.second
            }?.let { return@safeOrDefault it }
        }
        var response = client.get(endpoint("v1/cms/placements")) {
            parameter("slot", effectiveSlot)
            rawLoc?.let { parameter("locale", it) }
            cleanScenario?.let { parameter("scenario", it) }
            parameter("limit", clamped)
        }
        var bodyText: String? = null
        if (response.status.value == 422) {
            val errText = response.bodyAsText()
            if (effectiveSlot == CmsSlots.HOME_NOTICE && errText.contains(HOME_BANNER_SLOT)) {
                preferHomeBannerSlot = true
                response = client.get(endpoint("v1/cms/placements")) {
                    parameter("slot", HOME_BANNER_SLOT)
                    rawLoc?.let { parameter("locale", it) }
                    cleanScenario?.let { parameter("scenario", it) }
                    parameter("limit", clamped)
                }
            } else {
                val normLoc = rawLoc?.let(::normalizeCloudLocale)
                if (normLoc != null && normLoc != rawLoc) {
                    response = client.get(endpoint("v1/cms/placements")) {
                        parameter("slot", effectiveSlot)
                        parameter("locale", normLoc)
                        cleanScenario?.let { parameter("scenario", it) }
                        parameter("limit", clamped)
                    }
                } else {
                    bodyText = errText
                }
            }
        }
        if (!response.status.isSuccess()) return@safeOrDefault emptyList()
        val dto = EJson.decodeFromString(CmsPlacementsResponseDto.serializer(), bodyText ?: response.bodyAsText())
        val items = dto.items
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .map { item ->
                val resolvedImage = item.imageUrl?.let(::resolveCmsUrl)
                if (resolvedImage == item.imageUrl) item else item.copy(imageUrl = resolvedImage)
            }
        if (cacheTtlMs > 0L) {
            placementCacheLock.withLock {
                placementCache[cacheKey] = TimeSource.Monotonic.markNow() to items
            }
        }
        items
    }

    override suspend fun page(
        slug: String,
        locale: String?,
        legalVersion: String?,
    ): CmsPage? = safeOrDefault(null) {
        val cleanSlug = slug.trim()
        if (cleanSlug.isEmpty()) return@safeOrDefault null
        val rawLoc = rawQueryLocale(locale)
        val cleanVer = legalVersion?.trim()?.takeIf { it.isNotEmpty() }
        var response = client.get(endpoint("v1/cms/pages/${cleanSlug.encodeURLPathPart()}")) {
            rawLoc?.let { parameter("locale", it) }
            cleanVer?.let { parameter("legalVersion", it) }
        }
        val normLoc = rawLoc?.let(::normalizeCloudLocale)
        if (response.status.value == 422 && normLoc != null && normLoc != rawLoc) {
            response = client.get(endpoint("v1/cms/pages/${cleanSlug.encodeURLPathPart()}")) {
                parameter("locale", normLoc)
                cleanVer?.let { parameter("legalVersion", it) }
            }
        }
        if (!response.status.isSuccess()) return@safeOrDefault null
        val page = EJson.decodeFromString(CmsPage.serializer(), response.bodyAsText())
        page.takeIf { it.slug.isNotBlank() }
    }

    override suspend fun notifications(
        locale: String?,
        scenario: String?,
        limit: Int,
    ): List<CmsNotification> = safeOrDefault(emptyList()) {
        val normLoc = rawQueryLocale(locale)?.let(::normalizeCloudLocale)
        val cleanScenario = scenario?.trim()?.takeIf { it.isNotEmpty() }
        val response = client.get(endpoint("v1/cms/notifications")) {
            normLoc?.let { parameter("locale", it) }
            cleanScenario?.let { parameter("scenario", it) }
            parameter("limit", limit.coerceIn(1, 30))
        }
        if (!response.status.isSuccess()) return@safeOrDefault emptyList()
        EJson.decodeFromString(CmsNotificationsResponseDto.serializer(), response.bodyAsText())
            .items
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
    }

    override suspend fun submitFeedback(request: CmsFeedbackRequest): CmsFeedbackResponse? = safeOrDefault(null) {
        val cleanMsg = request.message.trim()
        if (cleanMsg.isEmpty()) return@safeOrDefault null
        val authed = session()?.takeIf { !it.guest && ApiAuth.bearerToken(it) != null }
        val body = request.copy(
            locale = normalizeCloudLocale(request.locale),
            message = cleanMsg,
        )
        val response = client.post(endpoint("v1/cms/feedback")) {
            val attached = authed?.let { bearer(it) } == true
            if (!attached) {
                config.baseUrl.trim().trimEnd('/').takeIf { it.isNotEmpty() }?.let { header(HttpHeaders.Origin, it) }
            }
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        if (!response.status.isSuccess()) return@safeOrDefault null
        EJson.decodeFromString(CmsFeedbackResponse.serializer(), response.bodyAsText())
    }

    override fun mediaUrl(assetId: String): String {
        val trimmed = assetId.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        if (trimmed.startsWith("/")) {
            return "${config.baseUrl.trimEnd('/')}$trimmed"
        }
        return endpoint("v1/cms/media/${trimmed.encodeURLPathPart()}")
    }

    private fun resolveCmsUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else if (trimmed.startsWith("/")) {
            "${config.baseUrl.trimEnd('/')}$trimmed"
        } else {
            endpoint(trimmed)
        }
    }

    private fun rawQueryLocale(locale: String?): String? =
        locale?.trim()?.takeIf { it.length in MIN_LOCALE_LEN..MAX_LOCALE_LEN }

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    private suspend inline fun <T> safeOrDefault(fallback: T, block: () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        fallback
    }

    private companion object {
        const val HOME_BANNER_SLOT = "home_banner"
        const val MAX_PLACEMENT_LIMIT = 5
        const val MIN_LOCALE_LEN = 2
        const val MAX_LOCALE_LEN = 35
    }
}

/** 按配置创建公开只读 CMS 接口；壳模块仅依赖本工厂，不暴露 Ktor 类型。 */
fun createCmsApi(
    config: ApiConfig,
    session: () -> Session? = { null },
): CmsApi = HttpCmsApi(config, apiClient(config, defaultApiEngine()), session, cacheTtlMs = 60_000L)
