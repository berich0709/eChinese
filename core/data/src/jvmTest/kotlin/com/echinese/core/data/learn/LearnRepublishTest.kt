package com.echinese.core.data.learn

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.net.HttpLearnContentApi
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseOutline
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * RB-7 / P0-6：同一 contentVersion 重发（contentHash 变了）在进程内生效。
 *
 * - 远端清单缓存可失效：不重建 LearnCourseContent / HttpLearnContentApi 也能拿到清单 B / entry B；
 * - 重发标记在新包下载并写入缓存成功后才消费：新 entry 下载失败一次时标记保留，第二次读取成功。
 *
 * 后端接口用 MockEngine 回放 resources/learn-v5 的真实样例。
 */
class LearnRepublishTest {

    private val apiConfig = ApiConfig(baseUrl = "https://api.test")
    private val lessonId = "ls_h1l100000000"

    @Test
    fun `P0-6 同版本重发_不重建实例也能读到新内容`() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val content = content(server, db)
            val outline = content.course(LearnSamples.HSK1) ?: error("no outline before republish")
            assertEquals("你好！", lessonTitle(outline))

            // 同一 contentVersion（0.1.0）重发：contentHash、manifest 的 entry 制品 hash 与 entry 都变了。
            republishSameVersion(server)
            assertTrue(content.checkForUpdates(), "contentHash 变了应下载并切换到重发内容")

            val refreshed = content.course(LearnSamples.HSK1) ?: error("no outline after republish")
            assertEquals("你好！（重发）", lessonTitle(refreshed))
            assertEquals(outline.version, refreshed.version, "重发不改 contentVersion")
            assertEquals(
                "你好！（重发）",
                content.lesson(lessonId)?.title?.get(Langs.ZH),
                "重发后整课内容也要读新的",
            )
        }
    }

    @Test
    fun `P0-6 重发的新 entry 下载失败时保留标记_成功后读到新内容`() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val content = content(server, db)
            val outline = content.course(LearnSamples.HSK1) ?: error("no outline before republish")

            republishSameVersion(server)
            assertTrue(content.checkForUpdates(), "后台应先把重发内容下载进缓存")

            // 重发标记已设；下一次强制重拉新 entry 失败一次 → 标记必须保留。
            server.entryFailures = 1
            assertFailsWith<LearnContentException> { content.course(LearnSamples.HSK1) }

            // 第二次读取重试成功，读到 B。
            val refreshed = content.course(LearnSamples.HSK1) ?: error("no outline after retry")
            assertEquals("你好！（重发）", lessonTitle(refreshed))

            // 标记已消费：同版本再带 knownVersion 询问返回 null（304），不再重拉。
            assertNull(content.course(LearnSamples.HSK1, knownVersion = outline.version))
        }
    }

    private fun content(server: LearnSampleServer, db: EchineseDb?): LearnCourseContent = LearnCourseContent(
        remote = HttpLearnContentApi(apiConfig, server.engine),
        fallback = MockContentApi(),
        db = db,
        localSlots = mapOf("1/exam" to LearnSamples.HSK1),
        uiLang = { Langs.ZH },
    )

    private fun lessonTitle(outline: CourseOutline): String? =
        outline.units.flatMap { it.lessons }.firstOrNull { it.id == lessonId }?.title?.get(Langs.ZH)

    /** 同版本重发：只改 entry 内容与 manifest 的 entry 制品 hash，contentVersion 保持 0.1.0。 */
    private fun republishSameVersion(server: LearnSampleServer) {
        val entry = LearnSamples.text("${LearnSamples.PACK1}-entry.json").replace(
            "\"title\":{\"zh-Hans\":\"你好！\"}",
            "\"title\":{\"zh-Hans\":\"你好！（重发）\"}",
        )
        val hash = "sha256:" + sha256Hex(entry.encodeToByteArray())
        val original = LearnSamples.manifest(LearnSamples.PACK1)
        val artifacts = (original["artifacts"] as JsonArray).map { element ->
            val obj = element as JsonObject
            if ((obj["role"] as? JsonPrimitive)?.content == "entry") {
                JsonObject(obj + ("hash" to JsonPrimitive(hash)))
            } else {
                obj
            }
        }
        val manifest = EJson.encodeToString(
            JsonObject.serializer(),
            JsonObject(original + ("artifacts" to JsonArray(artifacts))),
        )
        server.entryOverride = entry
        server.manifestOverride = manifest
        server.contentHash = hash
    }
}
