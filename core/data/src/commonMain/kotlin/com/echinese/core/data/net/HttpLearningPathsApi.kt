package com.echinese.core.data.net

import com.echinese.core.data.ai.normalizeCloudLocale
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.paths.ActivateLearningPathBodyDto
import com.echinese.core.data.paths.ActiveUserLearningPathDto
import com.echinese.core.data.paths.ActiveUserLearningPathResponseDto
import com.echinese.core.data.paths.LearningPathsApi
import com.echinese.core.data.paths.PatchPathStageSkipBodyDto
import com.echinese.core.data.paths.PublicLearningPathDetailDto
import com.echinese.core.data.paths.PublicLearningPathSummaryDto
import com.echinese.core.data.paths.PublicLearningPathsResponseDto
import com.echinese.core.data.paths.ReportSearchGapBodyDto
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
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
 * `/v1/catalog/paths`、`/v1/learning/paths/...` 与 `/v1/learning/search-gaps` HTTP 客户端。
 */
class HttpLearningPathsApi(
    private val config: ApiConfig,
    private val session: () -> Session?,
    private val client: HttpClient,
    private val cacheTtlMs: Long = 0L,
) : LearningPathsApi {
    private val pathsCacheLock = Mutex()
    private val pathsCache = mutableMapOf<String, Pair<TimeSource.Monotonic.ValueTimeMark, List<PublicLearningPathSummaryDto>>>()

    constructor(
        config: ApiConfig,
        session: () -> Session?,
        engine: HttpClientEngine,
    ) : this(config, session, apiClient(config, engine))

    override fun close() {
        client.close()
    }

    override suspend fun publicPaths(
        subject: String,
        level: String?,
        tag: String?,
    ): List<PublicLearningPathSummaryDto> = safeOrDefault(emptyList()) {
        val cacheKey = "${subject.trim()}|${level.orEmpty()}|${tag.orEmpty()}"
        if (cacheTtlMs > 0L) {
            pathsCacheLock.withLock {
                pathsCache[cacheKey]?.takeIf { it.first.elapsedNow().inWholeMilliseconds < cacheTtlMs }?.second
            }?.let { return@safeOrDefault it }
        }
        val response = client.get(endpoint("v1/catalog/paths")) {
            subject.trim().takeIf { it.isNotEmpty() }?.let { parameter("subject", it) }
            level?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("level", it) }
            tag?.trim()?.takeIf { it.isNotEmpty() }?.let { parameter("tag", it) }
        }
        if (!response.status.isSuccess()) return@safeOrDefault emptyList()
        val dto = EJson.decodeFromString(PublicLearningPathsResponseDto.serializer(), response.bodyAsText())
        val items = dto.items.map { item ->
            item.copy(coverUrl = resolveCatalogMediaUrl(config.baseUrl, item.coverUrl))
        }
        if (cacheTtlMs > 0L && items.isNotEmpty()) {
            pathsCacheLock.withLock {
                pathsCache[cacheKey] = TimeSource.Monotonic.markNow() to items
            }
        }
        items
    }

    override suspend fun publicPathDetail(slug: String): PublicLearningPathDetailDto? = safeOrDefault(null) {
        val cleanSlug = slug.trim().takeIf { it.isNotEmpty() } ?: return@safeOrDefault null
        val response = client.get(endpoint("v1/catalog/paths/${cleanSlug.encodeURLPathPart()}"))
        if (!response.status.isSuccess()) return@safeOrDefault null
        val dto = EJson.decodeFromString(PublicLearningPathDetailDto.serializer(), response.bodyAsText())
        dto.copy(
            coverUrl = resolveCatalogMediaUrl(config.baseUrl, dto.coverUrl),
            stages = dto.stages.map { st ->
                st.copy(
                    courses = st.courses.map { c ->
                        c.copy(coverUrl = resolveCatalogMediaUrl(config.baseUrl, c.coverUrl))
                    },
                )
            },
        )
    }

    override suspend fun activePath(): ActiveUserLearningPathDto? = safeOrDefault(null) {
        val authed = authedSession() ?: return@safeOrDefault null
        val response = client.get(endpoint("v1/learning/paths/active")) { bearer(authed) }
        if (!response.status.isSuccess()) return@safeOrDefault null
        EJson.decodeFromString(ActiveUserLearningPathResponseDto.serializer(), response.bodyAsText()).path?.resolveCovers()
    }

    override suspend fun activatePath(
        slug: String,
        applyPlacementSkips: Boolean,
    ): ActiveUserLearningPathDto? = safeOrDefault(null) {
        val cleanSlug = slug.trim().takeIf { it.isNotEmpty() } ?: return@safeOrDefault null
        val authed = authedSession() ?: return@safeOrDefault null
        val response = client.post(endpoint("v1/learning/paths/${cleanSlug.encodeURLPathPart()}/activate")) {
            bearer(authed)
            contentType(ContentType.Application.Json)
            setBody(ActivateLearningPathBodyDto(applyPlacementSkips = applyPlacementSkips))
        }
        if (!response.status.isSuccess()) return@safeOrDefault null
        EJson.decodeFromString(ActiveUserLearningPathResponseDto.serializer(), response.bodyAsText()).path?.resolveCovers()
    }

    override suspend fun updateStageSkip(
        slug: String,
        stageId: String,
        skipped: Boolean,
    ): ActiveUserLearningPathDto? = safeOrDefault(null) {
        val cleanSlug = slug.trim().takeIf { it.isNotEmpty() } ?: return@safeOrDefault null
        val cleanStage = stageId.trim().takeIf { it.isNotEmpty() } ?: return@safeOrDefault null
        val authed = authedSession() ?: return@safeOrDefault null
        val response = client.patch(
            endpoint("v1/learning/paths/${cleanSlug.encodeURLPathPart()}/stages/${cleanStage.encodeURLPathPart()}"),
        ) {
            bearer(authed)
            contentType(ContentType.Application.Json)
            setBody(PatchPathStageSkipBodyDto(skipped = skipped))
        }
        if (!response.status.isSuccess()) return@safeOrDefault null
        EJson.decodeFromString(ActiveUserLearningPathResponseDto.serializer(), response.bodyAsText()).path?.resolveCovers()
    }

    override suspend fun deactivatePath(slug: String): Boolean = safeOrDefault(false) {
        val cleanSlug = slug.trim().takeIf { it.isNotEmpty() } ?: return@safeOrDefault false
        val authed = authedSession() ?: return@safeOrDefault false
        val response = client.delete(endpoint("v1/learning/paths/${cleanSlug.encodeURLPathPart()}")) {
            bearer(authed)
        }
        response.status.isSuccess()
    }

    override suspend fun reportSearchGap(query: String, locale: String): Boolean = safeOrDefault(false) {
        val trimmed = query.trim().take(64)
        if (trimmed.isEmpty()) return@safeOrDefault false
        val authed = authedSession()
        val response = client.post(endpoint("v1/learning/search-gaps")) {
            val attached = authed?.let { bearer(it) } == true
            if (!attached) {
                config.baseUrl.trim().trimEnd('/').takeIf { it.isNotEmpty() }?.let { header(HttpHeaders.Origin, it) }
            }
            contentType(ContentType.Application.Json)
            setBody(ReportSearchGapBodyDto(query = trimmed, locale = normalizeCloudLocale(locale)))
        }
        response.status.isSuccess()
    }

    private fun ActiveUserLearningPathDto.resolveCovers(): ActiveUserLearningPathDto = copy(
        stages = stages.map { st ->
            st.copy(
                courses = st.courses.map { c ->
                    c.copy(coverUrl = resolveCatalogMediaUrl(config.baseUrl, c.coverUrl))
                },
            )
        },
    )

    private fun authedSession(): Session? =
        session()?.takeIf { !it.guest && ApiAuth.bearerToken(it) != null }

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    private suspend inline fun <T> safeOrDefault(fallback: T, block: () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        fallback
    }
}

fun createLearningPathsApi(
    config: ApiConfig,
    session: () -> Session?,
): LearningPathsApi = HttpLearningPathsApi(config, session, apiClient(config, defaultApiEngine()), cacheTtlMs = 60_000L)
