package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.learn.LearnContentException
import com.echinese.core.data.learn.LearnSamples
import com.echinese.core.data.learn.LearnSampleServer
import com.echinese.core.model.EJson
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
