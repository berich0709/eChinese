package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 用 resources/learn-v5 的真实样例回放后端接口（MockEngine）：catalog 分页、catalogCourse、
 * manifest / entry / knowledge。可切换离线、内容版本、contentHash 与 entry 内容，
 * 用于缓存、版本变化、hash 校验等单测。
 */
internal class LearnSampleServer(private val pageSize: Int = 100) {

    var offline: Boolean = false
    /** catalog 里所有课程的 contentVersion（默认样例版本）。 */
    var contentVersion: String = LearnSamples.VERSION
    /** catalog 里所有课程的 contentHash（null = 用样例里的 hash）。 */
    var contentHash: String? = null
    /** 指定版本时用这份 entry 代替样例（必须与 manifestOverride 的 entry 制品 hash 一致）。 */
    var entryOverride: String? = null
    var manifestOverride: String? = null
    /** 接下来 N 次 entry 请求返回 404（模拟新 entry 下载失败一次）。 */
    var entryFailures: Int = 0
    /** false 时 knowledge 返回 404（模拟没有引用字词的课程）。 */
    var knowledgeAvailable: Boolean = true

    val requests = mutableListOf<String>()
    val engine = MockEngine { request -> handle(request) }

    fun reset() {
        requests.clear()
    }

    fun countRequests(fragment: String): Int = requests.count { fragment in it }

    fun hasRequest(fragment: String): Boolean = requests.any { fragment in it }

    private suspend fun MockRequestHandleScope.handle(request: HttpRequestData): HttpResponseData {
        requests += request.url.toString()
        if (offline) throw IOException("offline")
        val path = request.url.encodedPath
        return when {
            path == "/v1/catalog/courses" -> json(this, catalogPage(request.url.parameters["cursor"]))
            path.startsWith("/v1/catalog/courses/") && path.endsWith("/versions") -> {
                val courseId = path.removePrefix("/v1/catalog/courses/").removeSuffix("/versions")
                courseVersions(this, courseId)
            }
            path.startsWith("/v1/catalog/courses/") -> catalogCourse(this, path.substringAfterLast('/'))
            path.startsWith("/v1/delivery/packs/") && path.endsWith("/releases") -> {
                val packId = path.removePrefix("/v1/delivery/packs/").removeSuffix("/releases")
                packReleases(this, packId)
            }
            path.startsWith("/v1/delivery/packs/") -> delivery(this, path)
            else -> notFound(this)
        }
    }

    private fun catalogPage(cursor: String?): String {
        val all = catalogCourses()
        val start = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val page = all.drop(start).take(pageSize)
        val next = if (start + page.size < all.size) (start + page.size).toString() else null
        val body = buildJsonObject {
            put("courses", JsonArray(page))
            put("nextCursor", next?.let(::JsonPrimitive) ?: JsonNull)
        }
        return EJson.encodeToString(JsonObject.serializer(), body)
    }

    private fun catalogCourse(scope: MockRequestHandleScope, courseId: String): HttpResponseData {
        val course = catalogCourses().firstOrNull { idOf(it) == courseId } ?: return notFound(scope)
        val detail = JsonObject(
            course + mapOf("updatedAt" to JsonPrimitive("2026-12-09T00:00:00.000Z")),
        )
        return json(scope, EJson.encodeToString(JsonObject.serializer(), detail))
    }

    private fun courseVersions(scope: MockRequestHandleScope, courseId: String): HttpResponseData {
        val course = catalogCourses().firstOrNull { idOf(it) == courseId } ?: return notFound(scope)
        val active = course["activeVersion"] as? JsonObject
        val activeVer = (active?.get("contentVersion") as? JsonPrimitive)?.content ?: contentVersion
        val activeHash = (active?.get("contentHash") as? JsonPrimitive)?.content ?: "sha256:${"a".repeat(64)}"
        val body = buildJsonObject {
            put(
                "versions",
                JsonArray(
                    listOf(
                        buildJsonObject {
                            put("contentVersion", JsonPrimitive(activeVer))
                            put("contentHash", JsonPrimitive(activeHash))
                            put("publishedAt", JsonPrimitive("2026-12-20T08:00:00.000Z"))
                            put("isActive", JsonPrimitive(true))
                        },
                        buildJsonObject {
                            put("contentVersion", JsonPrimitive("0.0.1"))
                            put("contentHash", JsonPrimitive("sha256:${"0".repeat(64)}"))
                            put("publishedAt", JsonPrimitive("2026-12-01T08:00:00.000Z"))
                            put("isActive", JsonPrimitive(false))
                        },
                    ),
                ),
            )
        }
        return json(scope, EJson.encodeToString(JsonObject.serializer(), body))
    }

    private fun packReleases(scope: MockRequestHandleScope, packId: String): HttpResponseData {
        val exists = catalogCourses().any { (it["packId"] as? JsonPrimitive)?.content == packId }
        val releases = if (!exists) {
            emptyList()
        } else {
            listOf(
                buildJsonObject {
                    put("contentVersion", JsonPrimitive(contentVersion))
                    put("contentHash", JsonPrimitive("sha256:${"b".repeat(64)}"))
                    put("publishedAt", JsonPrimitive("2026-12-20T08:00:00.000Z"))
                },
                buildJsonObject {
                    put("contentVersion", JsonPrimitive("0.0.1"))
                    put("contentHash", JsonPrimitive("sha256:${"c".repeat(64)}"))
                    put("publishedAt", JsonPrimitive("2026-12-01T08:00:00.000Z"))
                },
            )
        }
        val body = buildJsonObject { put("releases", JsonArray(releases)) }
        return json(scope, EJson.encodeToString(JsonObject.serializer(), body))
    }

    private fun delivery(scope: MockRequestHandleScope, path: String): HttpResponseData {
        val parts = path.trim('/').split('/')
        if (parts.size < 6 || parts[1] != "delivery" || parts[2] != "packs") return notFound(scope)
        val packId = parts[3]
        val version = parts[5]
        return when (parts.getOrNull(6)) {
            null -> manifest(packId, version)?.let { json(scope, it) } ?: notFound(scope)
            "entry" -> entry(packId, version)?.let { json(scope, it) } ?: notFound(scope)
            "knowledge" -> knowledge(packId, version)?.let { json(scope, it) } ?: notFound(scope)
            else -> notFound(scope)
        }
    }

    private fun manifest(packId: String, version: String): String? = when {
        version == contentVersion && manifestOverride != null -> manifestOverride
        version == LearnSamples.VERSION -> sample(packId, "manifest")
        else -> null
    }

    private fun entry(packId: String, version: String): String? {
        if (entryFailures > 0 && version == contentVersion) {
            entryFailures--
            return null
        }
        return when {
            version == contentVersion && entryOverride != null -> entryOverride
            version == LearnSamples.VERSION -> sample(packId, "entry")
            else -> null
        }
    }

    private fun knowledge(packId: String, version: String): String? {
        if (!knowledgeAvailable) return null
        return if (version == LearnSamples.VERSION) sample(packId, "knowledge") else null
    }

    private fun sample(packId: String, artifact: String): String? =
        runCatching { LearnSamples.text("$packId-$artifact.json") }.getOrNull()

    private fun catalogCourses(): List<JsonObject> {
        val root = EJson.parseToJsonElement(LearnSamples.text("catalog.json")) as JsonObject
        val courses = root["courses"] as? JsonArray ?: return emptyList()
        return courses.mapNotNull { it as? JsonObject }.map { course ->
            val active = course["activeVersion"] as? JsonObject
            if (active == null) {
                course
            } else {
                val values = buildMap {
                    putAll(active)
                    put("contentVersion", JsonPrimitive(contentVersion))
                    contentHash?.let { put("contentHash", JsonPrimitive(it)) }
                }
                JsonObject(course + mapOf("activeVersion" to JsonObject(values)))
            }
        }
    }

    private fun idOf(course: JsonObject): String? = (course["courseId"] as? JsonPrimitive)?.content

    private fun json(scope: MockRequestHandleScope, body: String): HttpResponseData = scope.respond(
        content = body,
        status = HttpStatusCode.OK,
        headers = headersOf(HttpHeaders.ContentType, "application/json; charset=utf-8"),
    )

    private fun notFound(scope: MockRequestHandleScope): HttpResponseData = scope.respond(
        content = """{"code":"not_found"}""",
        status = HttpStatusCode.NotFound,
        headers = headersOf(HttpHeaders.ContentType, "application/problem+json"),
    )
}
