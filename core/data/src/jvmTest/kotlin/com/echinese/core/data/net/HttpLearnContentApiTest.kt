package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.learn.LearnContentException
import com.echinese.core.data.learn.LearnSamples
import com.echinese.core.data.learn.LearnSampleServer
import com.echinese.core.model.EJson
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 后端内容接口的 HTTP 实现：MockEngine 回放 resources/learn-v5 的真实响应。 */
class HttpLearnContentApiTest {

    private val config = ApiConfig(baseUrl = "https://api.test")

    @Test
    fun catalog翻完所有cursor页() = runTest {
        val server = LearnSampleServer(pageSize = 1)
        val api = HttpLearnContentApi(config, server.engine)

        val courses = api.catalog()

        assertEquals(2, courses.size)
        assertTrue(courses.any { it.courseId == LearnSamples.HSK1 })
        val hsk1 = courses.single { it.courseId == LearnSamples.HSK1 }
        assertEquals(LearnSamples.PACK1, hsk1.packId)
        assertEquals(LearnSamples.VERSION, hsk1.contentVersion)
        assertTrue(hsk1.contentHash?.startsWith("sha256:") == true)
        assertEquals("HSK 1 · 问候与自我介绍", hsk1.title)
        assertTrue(server.hasRequest("cursor="))
        assertTrue(server.hasRequest("subject=zh"))
    }

    @Test
    fun catalogCourse返回版本引用_不存在返回null() = runTest {
        val server = LearnSampleServer()
        val api = HttpLearnContentApi(config, server.engine)

        val course = api.catalogCourse(LearnSamples.HSK2)
        assertEquals(LearnSamples.HSK2, course?.courseId)
        assertEquals(LearnSamples.PACK2, course?.packId)
        assertEquals(LearnSamples.VERSION, course?.contentVersion)
        assertNull(api.catalogCourse("cr_missing"))
    }

    @Test
    fun 包清单和课程文档按pack版本取() = runTest {
        val server = LearnSampleServer()
        val api = HttpLearnContentApi(config, server.engine)

        val manifest = api.manifest(LearnSamples.PACK1, LearnSamples.VERSION)
        assertEquals(LearnSamples.PACK1, (manifest["packId"] as JsonPrimitive).content)
        assertEquals(5, (manifest["schemaVersion"] as JsonPrimitive).content.toInt())
        assertTrue(LearnSamples.artifactHash(LearnSamples.PACK1, "entry").startsWith("sha256:"))

        val entry = api.entry(LearnSamples.PACK1, LearnSamples.VERSION)
        assertEquals(LearnSamples.HSK1, (entry["id"] as JsonPrimitive).content)
        assertEquals(
            "https://api.test/v1/delivery/packs/${LearnSamples.PACK1}/versions/0.1.0/media/media_x",
            api.mediaUrl(LearnSamples.PACK1, LearnSamples.VERSION, "media_x"),
        )
    }

    @Test
    fun entry的sha256与manifest不一致时抛异常() = runTest {
        val server = LearnSampleServer().apply {
            entryOverride = LearnSamples.text("${LearnSamples.PACK1}-entry.json").replace("你好！", "您好！")
        }
        val api = HttpLearnContentApi(config, server.engine)
        assertFailsWith<LearnContentException> { api.entry(LearnSamples.PACK1, LearnSamples.VERSION) }
    }

    @Test
    fun knowledge的sha256与manifest不一致时抛异常() = runTest {
        val server = LearnSampleServer().apply {
            manifestOverride = manifestWithArtifactHash("knowledge", "sha256:" + "0".repeat(64))
        }
        val api = HttpLearnContentApi(config, server.engine)
        assertFailsWith<LearnContentException> { api.knowledge(LearnSamples.PACK1, LearnSamples.VERSION) }
    }

    @Test
    fun knowledge不存在返回null() = runTest {
        val server = LearnSampleServer().apply { knowledgeAvailable = false }
        val api = HttpLearnContentApi(config, server.engine)
        assertNull(api.knowledge(LearnSamples.PACK1, LearnSamples.VERSION))
    }

    @Test
    fun 课程包请求404时抛异常() = runTest {
        val server = LearnSampleServer()
        val api = HttpLearnContentApi(config, server.engine)
        assertFailsWith<LearnContentException> { api.manifest("pack-missing", LearnSamples.VERSION) }
        assertFailsWith<LearnContentException> { api.entry("pack-missing", LearnSamples.VERSION) }
    }

    @Test
    fun 知识快照是entries对象() = runTest {
        val server = LearnSampleServer()
        val api = HttpLearnContentApi(config, server.engine)
        val knowledge = api.knowledge(LearnSamples.PACK1, LearnSamples.VERSION)
        assertTrue(knowledge is JsonObject)
        assertTrue((knowledge["entries"] as? JsonObject)?.isNotEmpty() == true)
    }

    @Test
    fun courseVersions返回版本历史且未知课程404返回空列表() = runTest {
        val server = LearnSampleServer()
        val api = HttpLearnContentApi(config, server.engine)

        val versions = api.courseVersions(LearnSamples.HSK1, limit = 10)
        assertEquals(2, versions.size)
        assertEquals(LearnSamples.VERSION, versions[0].contentVersion)
        assertTrue(versions[0].isActive)
        assertEquals("2026-12-20T08:00:00.000Z", versions[0].publishedAt)
        assertEquals("0.0.1", versions[1].contentVersion)
        assertTrue(!versions[1].isActive)
        assertTrue(server.hasRequest("/v1/catalog/courses/${LearnSamples.HSK1}/versions?limit=10"))

        assertEquals(emptyList(), api.courseVersions("cr_missing"))
    }

    @Test
    fun packReleases返回发布摘要且私有或未知包返回空列表() = runTest {
        val server = LearnSampleServer()
        val api = HttpLearnContentApi(config, server.engine)

        val releases = api.packReleases(LearnSamples.PACK1, limit = 15)
        assertEquals(2, releases.size)
        assertEquals(LearnSamples.VERSION, releases[0].contentVersion)
        assertTrue(releases[0].contentHash?.startsWith("sha256:") == true)
        assertEquals("2026-12-20T08:00:00.000Z", releases[0].publishedAt)
        assertTrue(server.hasRequest("/v1/delivery/packs/${LearnSamples.PACK1}/releases?limit=15"))

        assertEquals(emptyList(), api.packReleases("pack-unknown"))
    }

    @Test
    fun catalog与catalogCourse解析REQ021新增富字段并兼容缺省老后端() = runTest {
        val richEngine = MockEngine { req ->
            when (req.url.encodedPath) {
                "/v1/catalog/courses" -> respond(
                    content = """
                        {
                          "courses": [
                            {
                              "courseId": "cr_rich1",
                              "packId": "pk_rich1",
                              "subject": "zh",
                              "title": "HSK 1 问候",
                              "visibility": "public",
                              "activeVersion": {
                                "contentVersion": "1.2.0",
                                "contentHash": "sha256:${"a".repeat(64)}",
                                "publishedAt": "2026-12-20T00:00:00.000Z"
                              },
                              "localizedTitle": {"zh-Hans": "HSK 1 问候", "en": "HSK 1 Greetings", "id": "HSK 1 Sapaan"},
                              "summary": {"zh-Hans": "从零开口", "en": "Start speaking", "id": "Mulai berbicara"},
                              "unitCount": 3,
                              "lessonCount": 12,
                              "estimatedMinutes": 90,
                              "translationLocales": ["en", "id"],
                              "tags": ["hsk1", "beginner"]
                            },
                            {
                              "courseId": "cr_legacy",
                              "packId": "pk_legacy",
                              "subject": "zh",
                              "title": "HSK 2 旧后端课",
                              "activeVersion": {
                                "contentVersion": "0.1.0",
                                "contentHash": "sha256:${"b".repeat(64)}",
                                "publishedAt": "2026-12-01T00:00:00.000Z"
                              }
                            }
                          ],
                          "nextCursor": null
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                "/v1/catalog/courses/cr_rich1" -> respond(
                    content = """
                        {
                          "courseId": "cr_rich1",
                          "packId": "pk_rich1",
                          "subject": "zh",
                          "title": "HSK 1 问候",
                          "visibility": "unlisted",
                          "activeVersion": {
                            "contentVersion": "1.2.0",
                            "contentHash": "sha256:${"a".repeat(64)}",
                            "publishedAt": "2026-12-20T00:00:00.000Z"
                          },
                          "localizedTitle": {"zh-Hans": "HSK 1 问候", "id": "HSK 1 Sapaan"},
                          "summary": {"id": "Mulai berbicara"},
                          "unitCount": 3,
                          "lessonCount": 12,
                          "estimatedMinutes": 90,
                          "translationLocales": ["en", "id"],
                          "tags": ["hsk1", "beginner"],
                          "lessons": [
                            {
                              "lessonId": "ls_1",
                              "unitId": "un_1",
                              "unitTitle": {"zh-Hans": "第一单元", "id": "Unit 1"},
                              "title": {"zh-Hans": "你好", "id": "Halo"},
                              "order": 1
                            }
                          ],
                          "updatedAt": "2026-12-20T00:00:00.000Z"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                else -> respond("{}", HttpStatusCode.NotFound)
            }
        }
        val api = HttpLearnContentApi(config, richEngine)

        val list = api.catalog()
        assertEquals(2, list.size)
        val rich = list[0]
        assertEquals("HSK 1 Sapaan", rich.localizedTitle["id"])
        assertEquals("Start speaking", rich.summary["en"])
        assertEquals(3, rich.unitCount)
        assertEquals(12, rich.lessonCount)
        assertEquals(90, rich.estimatedMinutes)
        assertEquals(listOf("en", "id"), rich.translationLocales)
        assertEquals(listOf("hsk1", "beginner"), rich.tags)
        assertEquals("public", rich.visibility)

        val legacy = list[1]
        assertEquals("cr_legacy", legacy.courseId)
        assertEquals(emptyMap(), legacy.localizedTitle)
        assertEquals(0, legacy.lessonCount)
        assertEquals(0, legacy.estimatedMinutes)
        assertEquals("public", legacy.visibility)

        val detail = api.catalogCourse("cr_rich1")!!
        assertEquals("unlisted", detail.visibility)
        assertEquals(1, detail.lessons.size)
        assertEquals("ls_1", detail.lessons.single().lessonId)
        assertEquals("un_1", detail.lessons.single().unitId)
        assertEquals("Halo", detail.lessons.single().title["id"])
        assertEquals(1, detail.lessons.single().order)
    }

    private fun manifestWithArtifactHash(role: String, hash: String): String {
        val original = LearnSamples.manifest(LearnSamples.PACK1)
        val artifacts = (original["artifacts"] as JsonArray).map { element ->
            val obj = element as JsonObject
            if ((obj["role"] as? JsonPrimitive)?.content == role) {
                JsonObject(obj + ("hash" to JsonPrimitive(hash)))
            } else {
                obj
            }
        }
        val updated = JsonObject(original + ("artifacts" to JsonArray(artifacts)))
        return EJson.encodeToString(JsonObject.serializer(), updated)
    }
}
