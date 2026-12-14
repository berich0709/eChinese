package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnBundle
import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.content.PerfLog
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.learn.LearnCatalogCourse
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * PF-2：安装包优先（第一次打开不用先下载）、后台更新、课中不换版本。
 *
 * 安装包用 jvmTest/resources/learn-v5 下的真实预发样例（catalog / manifest / entry / knowledge）；
 * 网络请求走虚拟时间，验证「没有缓存 + 网络每个请求 10 秒」时仍然 100ms 内从安装包返回。
 */
class LearnBundledContentTest {

    private val lessonId = "ls_h1l100000000"

    @Test
    fun 没有缓存时课程和大纲100毫秒内从安装包返回() = runTest {
        val remote = SlowSampleApi()
        val logs = mutableListOf<String>()
        val content = content(remote, db = null, scope = backgroundScope, perf = { logs += it })
        val repo = CachedCourseRepository(content)

        val (course, outline) = withTimeout(100) {
            val summary = repo.courseForLevel(1, Purpose.EXAM) ?: error("bundle 里应该有 HSK 1")
            summary to repo.outline(summary.id)
        }

        assertEquals(LearnSamples.HSK1, course.id)
        assertEquals(learnVersionInt(LearnSamples.VERSION), outline.version)
        assertEquals(0, remote.catalogCompleted, "安装包命中时不应等 10 秒网络")
        advanceUntilIdle()
        assertTrue(logs.any { "bundle" in it }, "EchinesePerf 日志要标出命中安装包：$logs")
    }

    @Test
    fun 仓库层大纲和课时日志按下层实际来源记bundle() = runTest {
        val remote = SlowSampleApi()
        val logs = mutableListOf<String>()
        val outlineContent = content(remote, db = null, scope = backgroundScope)
        val outlineRepo = CachedCourseRepository(outlineContent, perf = { logs += it })
        val summary = outlineRepo.courseForLevel(1, Purpose.EXAM) ?: error("bundle 里应该有 HSK 1")
        outlineRepo.outline(summary.id)

        assertTrue(
            logs.any { it.startsWith("outline ${LearnSamples.HSK1} bundle ") },
            "outline 日志要按下层来源记 bundle：$logs",
        )

        // 大纲已经把课程文档读进内存，课时日志仍按文档最初来源（安装包）记。
        outlineRepo.lesson(lessonId)

        assertTrue(
            logs.any { it.startsWith("lesson $lessonId bundle ") },
            "lesson 日志要按下层来源记 bundle：$logs",
        )
        assertFalse(
            logs.any { it.startsWith("outline ${LearnSamples.HSK1} network ") },
            "安装包内容不要记成 network：$logs",
        )
    }

    @Test
    fun 后台发现新版本并下载后下一次读取拿到新内容() = runTest {
        withDatabase { db ->
            val remote = VersionedSampleApi()
            val content = content(remote, db, backgroundScope)
            val repo = CachedCourseRepository(content, db, backgroundScope)
            assertEquals(learnVersionInt(LearnSamples.VERSION), repo.outline(LearnSamples.HSK1).version)
            advanceUntilIdle()

            remote.publish("0.2.0")
            assertTrue(content.checkForUpdates(), "应下载并切换到 0.2.0")

            // 壳在下载成功后清转换缓存；当前页面已经拿到的旧对象不受影响，下一次进入页面读新内容。
            repo.invalidateCachedContent()
            assertEquals(learnVersionInt("0.2.0"), repo.outline(LearnSamples.HSK1).version)

            // 新包已经写进 content_blob：换一个实例 + 断网也能读新版本。
            remote.offline = true
            val offline = CachedCourseRepository(content(remote, db, scope = null), db)
            assertEquals(learnVersionInt("0.2.0"), offline.outline(LearnSamples.HSK1).version)
        }
    }

    @Test
    fun 网络失败时仍从安装包返回() = runTest {
        val remote = VersionedSampleApi().apply { offline = true }
        val content = content(remote, db = null, scope = backgroundScope)
        val repo = CachedCourseRepository(content)

        val summary = repo.courseForLevel(1, Purpose.EXAM) ?: error("网络失败也要有安装包课程")
        val outline = repo.outline(summary.id)
        assertEquals(LearnSamples.HSK1, summary.id)
        assertEquals(learnVersionInt(LearnSamples.VERSION), outline.version)
        assertFalse(content.checkForUpdates(), "网络失败不应算作更新成功")
    }

    @Test
    fun 安装包比本机缓存旧时用缓存() = runTest {
        withDatabase { db ->
            val remote = VersionedSampleApi()
            val warm = CachedCourseRepository(content(remote, db, scope = null), db)
            remote.publish("0.2.0")
            // 直接下载并写入缓存：模拟上一次启动已经拿到 0.2.0。
            val download = content(remote, db, scope = null)
            val repo = CachedCourseRepository(download, db)
            val summary = repo.courseForLevel(1, Purpose.EXAM) ?: error("no course")
            assertEquals(learnVersionInt("0.2.0"), repo.outline(summary.id).version)
            assertTrue(warm.courses().isNotEmpty())

            // 这次启动的安装包里只有 0.1.0：缓存更新，应该继续用 0.2.0。
            remote.offline = true
            val cold = CachedCourseRepository(content(remote, db, scope = null), db)
            val coldSummary = cold.courseForLevel(1, Purpose.EXAM) ?: error("no cached course")
            assertEquals(learnVersionInt("0.2.0"), cold.outline(coldSummary.id).version)
        }
    }

    @Test
    fun 结构版本不支持时保留旧版本() = runTest {
        withDatabase { db ->
            val remote = VersionedSampleApi()
            val content = content(remote, db, null)
            val repo = CachedCourseRepository(content, db)
            assertEquals(learnVersionInt(LearnSamples.VERSION), repo.outline(LearnSamples.HSK1).version)

            remote.publish("0.2.0", schemaVersion = 3)
            assertFalse(content.checkForUpdates(), "manifest.schemaVersion ≠ 5 时丢弃更新")
            assertEquals(learnVersionInt(LearnSamples.VERSION), repo.outline(LearnSamples.HSK1).version)
        }
    }

    @Test
    fun 课中后台更新不改变上报版本() = runTest {
        withDatabase { db ->
            val remote = VersionedSampleApi()
            val content = content(remote, db, null)
            val repo = CachedCourseRepository(content, db)
            repo.outline(LearnSamples.HSK1)

            content.lessonOpened(lessonId)
            assertEquals(LearnSamples.VERSION, content.lessonRef(lessonId)?.contentVersion)

            remote.publish("0.2.0")
            assertTrue(content.checkForUpdates(), "后台应下载新版本")
            assertEquals(
                LearnSamples.VERSION,
                content.lessonRef(lessonId)?.contentVersion,
                "正在上的课继续用旧版本，上报带旧 contentVersion",
            )

            content.lessonFinished(lessonId)
            assertEquals(
                "0.2.0",
                content.lessonRef(lessonId)?.contentVersion,
                "下课 / 重新进入后按最新版本上报",
            )
        }
    }

    private fun content(
        api: LearnContentApi,
        db: EchineseDb?,
        scope: CoroutineScope?,
        perf: PerfLog = NoopPerfLog,
    ): LearnCourseContent = LearnCourseContent(
        remote = api,
        fallback = MockContentApi(),
        db = db,
        localSlots = mapOf("1/exam" to LearnSamples.HSK1),
        uiLang = { Langs.ZH },
        scope = scope,
        perf = perf,
        bundle = BundledLearnContentApi(sampleBundle(), "https://api.test", Dispatchers.Unconfined),
    )

    /** resources/learn-v5 的真实样例当安装包：catalog.json + <packId>@<version>/{manifest,entry,knowledge}.json。 */
    private fun sampleBundle(): LearnBundle = LearnBundle { path ->
        val name = when {
            path == "catalog.json" -> path
            path.endsWith("/manifest.json") -> "${path.substringBefore('@')}-manifest.json"
            path.endsWith("/entry.json") -> "${path.substringBefore('@')}-entry.json"
            path.endsWith("/knowledge.json") -> "${path.substringBefore('@')}-knowledge.json"
            else -> null
        }
        name?.let { resource ->
            LearnSamples::class.java.getResourceAsStream("/learn-v5/$resource")?.use { it.readBytes().decodeToString() }
        }
    }

    /** 慢网络：每个请求 10 秒（虚拟时间），用来证明显示路径完全不走网络。 */
    private class SlowSampleApi : LearnContentApi {
        var catalogCompleted = 0
            private set

        override suspend fun catalog(subject: String): List<LearnCatalogCourse> {
            delay(10_000)
            catalogCompleted++
            return courses()
        }

        override suspend fun catalogCourse(courseId: String): LearnCatalogCourse? {
            delay(10_000)
            return courses().firstOrNull { it.courseId == courseId }
        }

        override suspend fun manifest(packId: String, contentVersion: String): JsonObject {
            delay(10_000)
            return LearnSamples.manifest(packId)
        }

        override suspend fun entry(packId: String, contentVersion: String): JsonObject {
            delay(10_000)
            return EJson.decodeFromString(
                JsonObject.serializer(),
                LearnSamples.text("$packId-entry.json").replace(
                    "\"contentVersion\":\"${LearnSamples.VERSION}\"",
                    "\"contentVersion\":\"$contentVersion\"",
                ),
            )
        }

        override suspend fun knowledge(packId: String, contentVersion: String): JsonObject? {
            delay(10_000)
            return EJson.decodeFromString(JsonObject.serializer(), LearnSamples.text("$packId-knowledge.json"))
        }

        override fun mediaUrl(packId: String, contentVersion: String, assetId: String): String =
            "https://cdn.test/$packId/$contentVersion/$assetId"

        private fun courses(): List<LearnCatalogCourse> = listOf(
            LearnCatalogCourse(LearnSamples.HSK1, LearnSamples.PACK1, "zh", "HSK 1", LearnSamples.VERSION, HASH_1),
            LearnCatalogCourse(LearnSamples.HSK2, LearnSamples.PACK2, "zh", "HSK 2", LearnSamples.VERSION, HASH_2),
        )
    }

    /** 可切换发布版本的样例远端；[offline] 时所有请求失败。 */
    private class VersionedSampleApi : LearnContentApi {
        var offline = false
        var version: String = LearnSamples.VERSION
            private set
        private var contentHash: String = HASH_1
        private var manifestJson: JsonObject = LearnSamples.manifest(LearnSamples.PACK1)
        private var entryJson: JsonObject = sampleEntry(LearnSamples.VERSION)
        private var knowledgeJson: JsonObject? = sampleKnowledge()

        fun publish(version: String, schemaVersion: Int = 5, contentSchemaVersion: Int = 2) {
            val text = LearnSamples.text("${LearnSamples.PACK1}-entry.json")
                .replace("\"contentVersion\":\"${LearnSamples.VERSION}\"", "\"contentVersion\":\"$version\"")
                .replace("HSK 1 · 问候与自我介绍", "HSK 1 · 问候与自我介绍（$version）")
            val hash = "sha256:" + sha256Hex(text.encodeToByteArray())
            val original = LearnSamples.manifest(LearnSamples.PACK1)
            val artifacts = (original["artifacts"] as JsonArray).map { element ->
                val obj = element as JsonObject
                if ((obj["role"] as? JsonPrimitive)?.content == "entry") {
                    JsonObject(obj + ("hash" to JsonPrimitive(hash)))
                } else {
                    obj
                }
            }
            manifestJson = JsonObject(
                original + mapOf(
                    "contentVersion" to JsonPrimitive(version),
                    "artifacts" to JsonArray(artifacts),
                    "schemaVersion" to JsonPrimitive(schemaVersion),
                    "contentSchemaVersion" to JsonPrimitive(contentSchemaVersion),
                ),
            )
            entryJson = EJson.decodeFromString(JsonObject.serializer(), text)
            this.version = version
            contentHash = hash
        }

        override suspend fun catalog(subject: String): List<LearnCatalogCourse> {
            failIfOffline()
            return listOf(course(LearnSamples.HSK1, LearnSamples.PACK1), course(LearnSamples.HSK2, LearnSamples.PACK2))
        }

        override suspend fun catalogCourse(courseId: String): LearnCatalogCourse? {
            failIfOffline()
            return listOf(
                course(LearnSamples.HSK1, LearnSamples.PACK1),
                course(LearnSamples.HSK2, LearnSamples.PACK2),
            ).firstOrNull { it.courseId == courseId }
        }

        override suspend fun manifest(packId: String, contentVersion: String): JsonObject {
            failIfOffline()
            if (packId != LearnSamples.PACK1) return LearnSamples.manifest(packId)
            if (contentVersion != version) error("unknown version $contentVersion")
            return manifestJson
        }

        override suspend fun entry(packId: String, contentVersion: String): JsonObject {
            failIfOffline()
            if (packId != LearnSamples.PACK1) return EJson.decodeFromString(JsonObject.serializer(), LearnSamples.text("$packId-entry.json"))
            if (contentVersion != version) error("unknown version $contentVersion")
            return entryJson
        }

        override suspend fun knowledge(packId: String, contentVersion: String): JsonObject? {
            failIfOffline()
            if (packId != LearnSamples.PACK1) return null
            if (contentVersion != version) error("unknown version $contentVersion")
            return knowledgeJson
        }

        override fun mediaUrl(packId: String, contentVersion: String, assetId: String): String =
            "https://cdn.test/$packId/$contentVersion/$assetId"

        private fun failIfOffline() {
            if (offline) error("offline")
        }

        private fun course(courseId: String, packId: String) = LearnCatalogCourse(
            courseId = courseId,
            packId = packId,
            subject = "zh",
            title = courseId,
            contentVersion = version,
            contentHash = if (packId == LearnSamples.PACK1) contentHash else HASH_2,
        )

        private companion object {
            fun sampleEntry(version: String): JsonObject = EJson.decodeFromString(
                JsonObject.serializer(),
                LearnSamples.text("${LearnSamples.PACK1}-entry.json").replace(
                    "\"contentVersion\":\"${LearnSamples.VERSION}\"",
                    "\"contentVersion\":\"$version\"",
                ),
            )

            fun sampleKnowledge(): JsonObject =
                EJson.decodeFromString(JsonObject.serializer(), LearnSamples.text("${LearnSamples.PACK1}-knowledge.json"))
        }
    }

    private companion object {
        const val HASH_1 = "sha256:1111111111111111111111111111111111111111111111111111111111111111"
        const val HASH_2 = "sha256:2222222222222222222222222222222222222222222222222222222222222222"
    }
}
