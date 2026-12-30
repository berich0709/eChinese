package com.echinese.core.data.net

import com.echinese.core.data.ai.normalizeCloudLocale
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.discovery.DiscoveryApi
import com.echinese.core.data.discovery.DiscoveryItemDto
import com.echinese.core.data.discovery.DiscoverySurfaceResponseDto
import com.echinese.core.data.discovery.PublicSearchResponseDto
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

/**
 * `/v1/discovery` 在线推荐展示面与公开三合一搜索 HTTP 客户端。
 */
class HttpDiscoveryApi(
    private val config: ApiConfig,
    private val session: () -> Session?,
    private val client: HttpClient,
    private val cacheTtlMs: Long = 0L,
) : DiscoveryApi {
    private val surfaceCacheLock = Mutex()
    private val surfaceCache = mutableMapOf<String, Pair<TimeSource.Monotonic.ValueTimeMark, DiscoverySurfaceResponseDto>>()

    constructor(
        config: ApiConfig,
        session: () -> Session?,
        engine: HttpClientEngine,
    ) : this(config, session, apiClient(config, engine))

    override fun close() {
        client.close()
    }

    override suspend fun surface(
        surface: String,
        locale: String,
        scenario: String?,
        fresh: Boolean,
    ): DiscoverySurfaceResponseDto? = safeOrNull {
        val cleanSurface = surface.trim().takeIf { it.isNotEmpty() } ?: return@safeOrNull null
        val normLocale = normalizeCloudLocale(locale)
        val cleanScenario = scenario?.trim()?.takeIf { it in VALID_SCENARIOS }
        val authed = session()?.takeIf { !it.guest && ApiAuth.bearerToken(it) != null }
        val cacheKey = "$cleanSurface|$normLocale|${cleanScenario.orEmpty()}|${authed?.userId ?: "guest"}"
        if (cacheTtlMs > 0L && !fresh) {
            surfaceCacheLock.withLock {
                surfaceCache[cacheKey]?.takeIf { it.first.elapsedNow().inWholeMilliseconds < cacheTtlMs }?.second
            }?.let { return@safeOrNull it }
        }
        val path = if (authed != null) {
            "v1/discovery/surfaces/${cleanSurface.encodeURLPathPart()}"
        } else {
            "v1/discovery/public/surfaces/${cleanSurface.encodeURLPathPart()}"
        }
        val response = client.get(endpoint(path)) {
            authed?.let { bearer(it) }
            parameter("locale", normLocale)
            cleanScenario?.let { parameter("scenario", it) }
            if (authed != null && fresh) parameter("fresh", "1")
        }
        if (!response.status.isSuccess()) return@safeOrNull null
        val dto = EJson.decodeFromString(DiscoverySurfaceResponseDto.serializer(), response.bodyAsText())
        val resolved = dto.copy(
            sections = dto.sections.map { sec ->
                sec.copy(items = sec.items.map { it.resolveMedia(config.baseUrl) })
            },
        )
        if (cacheTtlMs > 0L) {
            surfaceCacheLock.withLock {
                surfaceCache[cacheKey] = TimeSource.Monotonic.markNow() to resolved
            }
        }
        resolved
    }

    override suspend fun publicSearch(
        query: String,
        locale: String,
        type: String,
        level: String?,
        limit: Int,
    ): PublicSearchResponseDto? = safeOrNull {
        val trimmed = query.trim().take(MAX_QUERY_LEN)
        if (trimmed.isEmpty()) return@safeOrNull null
        val normLocale = normalizeCloudLocale(locale)
        val cleanType = type.trim().takeIf { it in VALID_TYPES } ?: "all"
        val cleanLevel = level?.trim()?.takeIf { it.isNotEmpty() }
        val response = client.get(endpoint("v1/discovery/public/search")) {
            parameter("q", trimmed)
            parameter("locale", normLocale)
            parameter("type", cleanType)
            cleanLevel?.let { parameter("level", it) }
            parameter("limit", limit.coerceIn(1, MAX_SEARCH_LIMIT))
        }
        if (!response.status.isSuccess()) return@safeOrNull null
        val dto = EJson.decodeFromString(PublicSearchResponseDto.serializer(), response.bodyAsText())
        dto.copy(
            knowledge = dto.knowledge.map { item ->
                item.copy(
                    readings = item.readings.map { r ->
                        r.copy(
                            audioUrl = resolveCatalogMediaUrl(config.baseUrl, r.audioUrl),
                            senses = r.senses.map { s ->
                                s.copy(
                                    examples = s.examples.map { ex ->
                                        ex.copy(audioUrl = resolveCatalogMediaUrl(config.baseUrl, ex.audioUrl))
                                    },
                                )
                            },
                        )
                    },
                )
            },
            courses = dto.courses.map { c -> c.copy(coverUrl = resolveCatalogMediaUrl(config.baseUrl, c.coverUrl)) },
            exams = dto.exams.map { e -> e.copy(coverUrl = resolveCatalogMediaUrl(config.baseUrl, e.coverUrl)) },
        )
    }

    private fun DiscoveryItemDto.resolveMedia(baseUrl: String): DiscoveryItemDto {
        val resolved = resolveCatalogMediaUrl(baseUrl, coverUrl)
        return if (resolved == coverUrl) this else copy(coverUrl = resolved)
    }

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    private suspend inline fun <T> safeOrNull(block: () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val MAX_QUERY_LEN = 64
        const val MAX_SEARCH_LIMIT = 10
        val VALID_SCENARIOS = setOf("textbook", "workplace", "self", "exam")
        val VALID_TYPES = setOf("all", "knowledge", "course", "exam")
    }
}

fun createDiscoveryApi(
    config: ApiConfig,
    session: () -> Session?,
): DiscoveryApi = HttpDiscoveryApi(config, session, apiClient(config, defaultApiEngine()), cacheTtlMs = 60_000L)
