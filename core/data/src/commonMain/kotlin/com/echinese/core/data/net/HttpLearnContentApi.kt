package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.learn.LEARN_ARTIFACT_ENTRY
import com.echinese.core.data.learn.LEARN_ARTIFACT_KNOWLEDGE
import com.echinese.core.data.learn.LearnContentException
import com.echinese.core.data.learn.LearnManifestInvalidator
import com.echinese.core.data.learn.hasLearnArtifact
import com.echinese.core.data.learn.learnArtifactHash
import com.echinese.core.data.learn.sha256Hex
import com.echinese.core.model.EJson
import com.echinese.core.model.learn.LearnCatalogCourse
import com.echinese.core.model.learn.LearnCatalogLessonSummary
import com.echinese.core.model.learn.LearnCourseVersion
import com.echinese.core.model.learn.LearnPackRelease
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * 后端（~/code/learn）学习端内容接口的 HTTP 实现（docs/sop/24 第 2 节）。
 *
 * - 匿名只读，不带 Cookie / Origin；
 * - catalog 翻完 cursor 页；catalogCourse 404 返回 null；
 * - entry / knowledge 用 manifest.artifacts[role].hash 校验 sha256，不一致抛 [LearnContentException]
 *   （整课失败，不播半坏内容）；
 * - 有没有字词快照看 manifest.artifacts 有没有 role = knowledge，没有时不请求；404 返回 null；
 * - mediaUrl 只拼地址，真正的字节由图片 / 音频加载器取。
 */
class HttpLearnContentApi(
    private val config: ApiConfig,
    private val client: HttpClient,
) : LearnContentApi, LearnManifestInvalidator {

    /** 生产 / 单测都从引擎创建客户端；引擎负责传输（OkHttp / MockEngine）。 */
    constructor(config: ApiConfig, engine: HttpClientEngine) : this(config, apiClient(config, engine))

    /** P0-1 ②：关闭底层 HttpClient（AppGraph.close 调用）。 */
    override fun close() {
        client.close()
    }

    /** manifest 在 entry 校验和缓存里都会用到，进程内只取一次；重发时由 [invalidateManifest] 失效（P0-6）。 */
    private val manifests = mutableMapOf<String, JsonObject>()

    /** P0-6：重发路径先失效该 key 的清单，下一次 manifest 才会重新取，entry 也按新清单的 hash 校验。 */
    override fun invalidateManifest(packId: String, contentVersion: String) {
        manifests.remove(key(packId, contentVersion))
    }

    override suspend fun catalog(subject: String): List<LearnCatalogCourse> {
        val result = mutableListOf<LearnCatalogCourse>()
        var cursor: String? = null
        var pages = 0
        while (pages < MAX_CATALOG_PAGES) {
            pages++
            val response = client.get(endpoint("v1/catalog/courses")) {
                parameter("subject", subject)
                parameter("limit", CATALOG_PAGE_SIZE)
                cursor?.let { parameter("cursor", it) }
            }
            val page = decode(requireSuccess(response).bodyAsText(), LearnCatalogPageDto.serializer())
            result += page.courses.map { it.toModel(config.baseUrl) }
            val next = page.nextCursor ?: break
            // 空页或 cursor 不前进都说明服务端已经到底，避免死循环。
            if (page.courses.isEmpty() || next == cursor) break
            cursor = next
        }
        return result
    }

    override suspend fun catalogCourse(courseId: String): LearnCatalogCourse? {
        val response = client.get(endpoint("v1/catalog/courses/$courseId"))
        if (response.status.value == HTTP_NOT_FOUND) return null
        val dto = decode(requireSuccess(response).bodyAsText(), LearnCatalogCourseDto.serializer())
        return dto.toModel(config.baseUrl)
    }

    override suspend fun courseVersions(courseId: String, limit: Int): List<LearnCourseVersion> {
        val response = client.get(endpoint("v1/catalog/courses/$courseId/versions")) {
            parameter("limit", limit.coerceIn(1, MAX_HISTORY_LIMIT))
        }
        if (response.status.value == HTTP_NOT_FOUND) return emptyList()
        val dto = decode(requireSuccess(response).bodyAsText(), LearnCourseVersionsResponseDto.serializer())
        return dto.versions.map { it.toModel() }
    }

    override suspend fun packReleases(packId: String, limit: Int): List<LearnPackRelease> {
        val response = client.get(endpoint("v1/delivery/packs/$packId/releases")) {
            parameter("limit", limit.coerceIn(1, MAX_HISTORY_LIMIT))
        }
        if (response.status.value == HTTP_NOT_FOUND) return emptyList()
        val dto = decode(requireSuccess(response).bodyAsText(), LearnPackReleasesResponseDto.serializer())
        return dto.releases.map { it.toModel() }
    }

    override suspend fun manifest(packId: String, contentVersion: String): JsonObject {
        val key = key(packId, contentVersion)
        manifests[key]?.let { return it }
        val response = client.get(endpoint("v1/delivery/packs/$packId/versions/$contentVersion"))
        val text = requireSuccess(response).bodyAsText()
        val manifest = decode(text, JsonObject.serializer())
        manifests[key] = manifest
        return manifest
    }

    override suspend fun entry(packId: String, contentVersion: String): JsonObject {
        val manifest = manifest(packId, contentVersion)
        val expected = manifest.learnArtifactHash(LEARN_ARTIFACT_ENTRY)
            ?: throw LearnContentException("manifest $packId@$contentVersion missing entry artifact hash")
        val response = client.get(endpoint("v1/delivery/packs/$packId/versions/$contentVersion/entry"))
        val text = requireSuccess(response).bodyAsText()
        val actual = "sha256:" + sha256Hex(text.encodeToByteArray())
        if (!actual.equals(expected, ignoreCase = true)) {
            throw LearnContentException("entry hash mismatch for $packId@$contentVersion: $actual != $expected")
        }
        return decode(text, JsonObject.serializer())
    }

    override suspend fun knowledge(packId: String, contentVersion: String): JsonObject? {
        val manifest = manifest(packId, contentVersion)
        if (!manifest.hasLearnArtifact(LEARN_ARTIFACT_KNOWLEDGE)) return null
        val response = client.get(endpoint("v1/delivery/packs/$packId/versions/$contentVersion/knowledge"))
        if (response.status.value == HTTP_NOT_FOUND) return null
        val text = requireSuccess(response).bodyAsText()
        val expected = manifest.learnArtifactHash(LEARN_ARTIFACT_KNOWLEDGE)
            ?: throw LearnContentException("manifest $packId@$contentVersion missing knowledge artifact hash")
        val actual = "sha256:" + sha256Hex(text.encodeToByteArray())
        if (!actual.equals(expected, ignoreCase = true)) {
            throw LearnContentException("knowledge hash mismatch for $packId@$contentVersion: $actual != $expected")
        }
        return decode(text, JsonObject.serializer())
    }

    override fun mediaUrl(packId: String, contentVersion: String, assetId: String): String =
        endpoint("v1/delivery/packs/$packId/versions/$contentVersion/media/$assetId")

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    private fun key(packId: String, contentVersion: String): String = "$packId@$contentVersion"

    /** 非 2xx 一律抛出；具体错误码由调用方按 null / 异常区分（404 只在 catalogCourse / knowledge 特殊处理）。 */
    private fun requireSuccess(response: HttpResponse): HttpResponse {
        if (!response.status.isSuccess()) {
            throw LearnContentException("HTTP ${response.status.value} for ${response.call.request.url}")
        }
        return response
    }

    private fun <T> decode(text: String, serializer: KSerializer<T>): T = try {
        EJson.decodeFromString(serializer, text)
    } catch (e: Exception) {
        throw LearnContentException("invalid JSON response", e)
    }

    private companion object {
        const val HTTP_NOT_FOUND = 404
        const val CATALOG_PAGE_SIZE = 100
        /** 防止 cursor 异常导致死循环。 */
        const val MAX_CATALOG_PAGES = 100
        const val MAX_HISTORY_LIMIT = 100
    }
}

/** 后端目录响应（GET /v1/catalog/courses）：activeVersion 嵌套在课程项里。 */
@Serializable
internal data class LearnCatalogPageDto(
    val courses: List<LearnCatalogCourseDto> = emptyList(),
    val nextCursor: String? = null,
)

@Serializable
internal data class LearnCatalogLessonSummaryDto(
    val lessonId: String = "",
    val unitId: String? = null,
    val unitTitle: Map<String, String>? = null,
    val title: Map<String, String> = emptyMap(),
    val order: Int = 0,
) {
    fun toModel(): LearnCatalogLessonSummary = LearnCatalogLessonSummary(
        lessonId = lessonId,
        unitId = unitId,
        unitTitle = unitTitle,
        title = title,
        order = order,
    )
}

@Serializable
internal data class LearnCatalogCourseDto(
    val courseId: String,
    val packId: String,
    val subject: String = "zh",
    val title: String? = null,
    val visibility: String = "public",
    val activeVersion: LearnCatalogVersionDto? = null,
    val localizedTitle: Map<String, String> = emptyMap(),
    val summary: Map<String, String> = emptyMap(),
    val unitCount: Int = 0,
    val lessonCount: Int = 0,
    val estimatedMinutes: Int = 0,
    val translationLocales: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val coverUrl: String? = null,
    val levelLabel: String? = null,
    val lessons: List<LearnCatalogLessonSummaryDto> = emptyList(),
) {
    fun toModel(baseUrl: String = ""): LearnCatalogCourse = LearnCatalogCourse(
        courseId = courseId,
        packId = packId,
        subject = subject,
        title = title,
        contentVersion = activeVersion?.contentVersion,
        contentHash = activeVersion?.contentHash,
        publishedAt = activeVersion?.publishedAt,
        visibility = visibility.ifBlank { "public" },
        localizedTitle = localizedTitle,
        summary = summary,
        unitCount = unitCount.coerceAtLeast(0),
        lessonCount = lessonCount.coerceAtLeast(0),
        estimatedMinutes = estimatedMinutes.coerceAtLeast(0),
        translationLocales = translationLocales.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        coverUrl = resolveCatalogMediaUrl(baseUrl, coverUrl),
        levelLabel = levelLabel?.trim()?.takeIf { it.isNotEmpty() },
        lessons = lessons.filter { it.lessonId.isNotBlank() }.map { it.toModel() },
    )
}

internal fun resolveCatalogMediaUrl(baseUrl: String, rawUrl: String?): String? {
    val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        return trimmed
    }
    val cleanBase = baseUrl.trim().trimEnd('/')
    if (cleanBase.isEmpty()) return trimmed
    return if (trimmed.startsWith("/")) "$cleanBase$trimmed" else "$cleanBase/$trimmed"
}

@Serializable
internal data class LearnCatalogVersionDto(
    val contentVersion: String,
    val contentHash: String? = null,
    val publishedAt: String? = null,
)

@Serializable
internal data class LearnCourseVersionsResponseDto(
    val versions: List<LearnCourseVersionDto> = emptyList(),
)

@Serializable
internal data class LearnCourseVersionDto(
    val contentVersion: String,
    val contentHash: String? = null,
    val publishedAt: String? = null,
    val isActive: Boolean = false,
) {
    fun toModel(): LearnCourseVersion = LearnCourseVersion(
        contentVersion = contentVersion,
        contentHash = contentHash,
        publishedAt = publishedAt,
        isActive = isActive,
    )
}

@Serializable
internal data class LearnPackReleasesResponseDto(
    val releases: List<LearnPackReleaseDto> = emptyList(),
)

@Serializable
internal data class LearnPackReleaseDto(
    val contentVersion: String,
    val contentHash: String? = null,
    val publishedAt: String? = null,
) {
    fun toModel(): LearnPackRelease = LearnPackRelease(
        contentVersion = contentVersion,
        contentHash = contentHash,
        publishedAt = publishedAt,
    )
}

/** 按配置创建后端课程内容接口；壳模块只看得到这个工厂（Ktor 类型留在 core:data）。 */
fun createLearnContentApi(config: ApiConfig): LearnContentApi =
    HttpLearnContentApi(config, apiClient(config, defaultApiEngine()))
