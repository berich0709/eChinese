package com.echinese.core.data.learn

import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.learn.LearnCatalogCourse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * PF-1 ④：课程来源按课程分锁 + 目录缓存优先。
 *
 * - 同一门课的并发目录校验合并成一次网络；
 * - 不同课程的后台校验可以同时进行，不共用一把全局锁；
 * - 有目录缓存时 courses() 立即返回，远端目录刷新在后台跑。
 */
class LearnCourseContentConcurrencyTest {
    private val testIo = Dispatchers.Unconfined

    @Test
    fun 同一课程并发校验只发一次网络() = runTest {
        withDatabase { db ->
            val api = FakeLearnApi()
            val slots = mapOf("1/exam" to LearnSamples.HSK1)
            val warm = content(api, db, slots)
            warm.course(LearnSamples.HSK1, knownVersion = null)

            api.delayMs = 10_000
            api.resetCounters()
            val v1 = learnVersionInt(LearnSamples.VERSION)
            val cold = content(api, db, slots)
            val results = List(5) { async { cold.course(LearnSamples.HSK1, knownVersion = v1) } }.awaitAll()

            assertTrue(results.all { it == null })
            assertEquals(1, api.catalogCourseCalls, "同一 courseId 的并发校验应合并成一次 catalogCourse")
        }
    }

    @Test
    fun 不同课程的后台校验不互相排队() = runTest {
        withDatabase { db ->
            val api = FakeLearnApi()
            val slots = mapOf("1/exam" to LearnSamples.HSK1, "2/exam" to LearnSamples.HSK2)
            val warm = content(api, db, slots)
            warm.course(LearnSamples.HSK1, knownVersion = null)
            warm.course(LearnSamples.HSK2, knownVersion = null)

            api.delayMs = 10_000
            api.resetCounters()
            val v1 = learnVersionInt(LearnSamples.VERSION)
            val cold = content(api, db, slots)
            val first = async { cold.course(LearnSamples.HSK1, knownVersion = v1) }
            val second = async { cold.course(LearnSamples.HSK2, knownVersion = v1) }
            runCurrent()
            assertEquals(2, api.maxActive, "两门课应同时校验，而不是共用一把全局锁")

            advanceTimeBy(10_000)
            runCurrent()
            assertTrue(first.isCompleted && second.isCompleted)
            assertNull(first.await())
            assertNull(second.await())
        }
    }

    @Test
    fun 有目录缓存时课程列表立即返回_目录刷新在后台() = runTest {
        withDatabase { db ->
            val api = FakeLearnApi()
            val slots = mapOf("1/exam" to LearnSamples.HSK1)
            val warm = content(api, db, slots)
            assertEquals(listOf(LearnSamples.HSK1), warm.courses().map { it.id })

            api.delayMs = 10_000
            api.resetCounters()
            val cold = content(api, db, slots, scope = backgroundScope)
            val courses = withTimeout(100) { cold.courses() }
            assertEquals(listOf(LearnSamples.HSK1), courses.map { it.id }, "有目录缓存时先返回缓存")
            assertEquals(0, api.catalogCompleted, "目录刷新还没回来，读取不应等它")

            advanceTimeBy(100)
            runCurrent()
            assertEquals(0, api.catalogCompleted, "100ms 内仍在后台刷新")
            advanceTimeBy(10_001)
            runCurrent()
            assertEquals(1, api.catalogCompleted, "后台目录刷新最终完成")
        }
    }

    /**
     * 真机场景（PF-1 追修）：本机已有转换缓存，冷启动后第一次 outline / lesson 触发后台目录校验，
     * catalogCourse 卡在 10 秒网络里时，再次读 outline / lesson 必须 100ms 内返回，不能排在后台校验后面。
     */
    @Test
    fun 后台目录校验挂起时再次读大纲和课不排队() = runTest {
        withDatabase { db ->
            val slots = mapOf("1/exam" to LearnSamples.HSK1)
            val lessonId = "ls_h1l100000000"

            // 1. 预热：写 content_blob（目录 / 课程包 / 转换产物），模拟上一次启动的本地缓存。
            val warm = content(FakeLearnApi(), db, slots)
            val warmRepo = CachedCourseRepository(warm, db, io = testIo)
            val outline = warmRepo.outline(LearnSamples.HSK1)
            val lesson = warmRepo.lesson(lessonId)

            // 2. 冷启动：新实例读同一份数据库；catalogCourse 挂起 10 秒（虚拟时间）。
            val api = FakeLearnApi().apply { delayMs = 10_000 }
            val cold = content(api, db, slots, scope = backgroundScope)
            val repo = CachedCourseRepository(cold, db, scope = backgroundScope, io = testIo)
            assertEquals(outline, repo.outline(LearnSamples.HSK1))
            assertEquals(lesson, repo.lesson(lessonId))
            runCurrent()
            assertEquals(1, api.catalogCourseCalls, "同一门课的后台目录校验只发一次")
            assertEquals(0, api.catalogCourseCompleted, "目录校验还挂在 10 秒网络上")

            // 3. 后台校验进行中再次读取：只读本机缓存，100ms（虚拟时间）内返回。
            withTimeout(100) {
                assertEquals(outline, repo.outline(LearnSamples.HSK1))
                assertEquals(lesson, repo.lesson(lessonId))
            }
            assertEquals(0, api.catalogCourseCompleted, "前台读取没有等后台校验")

            advanceTimeBy(10_001)
            runCurrent()
            assertEquals(1, api.catalogCourseCompleted)
        }
    }

    /**
     * 后台校验发现新版本：先返回缓存，校验完成后下次读取拿到新内容（PF-1 ③）。
     * 校验路径（knownVersion != null）等在后台跑的目录哈希校验；显示路径仍然只读缓存。
     */
    @Test
    fun 后台校验发现新版本后下次读取拿到新内容() = runTest {
        withDatabase { db ->
            val slots = mapOf("1/exam" to LearnSamples.HSK1)
            val warmApi = FakeLearnApi()
            val warmRepo = CachedCourseRepository(content(warmApi, db, slots), db, io = testIo)
            val outline = warmRepo.outline(LearnSamples.HSK1)
            assertEquals(learnVersionInt(LearnSamples.VERSION), outline.version)

            val api = FakeLearnApi().apply { contentVersion = "0.2.0" }
            val cold = content(api, db, slots, scope = backgroundScope)
            val repo = CachedCourseRepository(cold, db, scope = backgroundScope, io = testIo)
            assertEquals(outline.version, repo.outline(LearnSamples.HSK1).version, "先返回旧缓存")
            advanceTimeBy(1)
            runCurrent()
            assertEquals(
                learnVersionInt("0.2.0"),
                repo.outline(LearnSamples.HSK1).version,
                "后台校验发现新版本后，下次读取是新内容",
            )
        }
    }

    private fun content(
        api: FakeLearnApi,
        db: EchineseDb?,
        slots: Map<String, String>,
        scope: CoroutineScope? = null,
    ): LearnCourseContent = LearnCourseContent(
        remote = api,
        fallback = MockContentApi(),
        db = db,
        localSlots = slots,
        uiLang = { Langs.ZH },
        scope = scope,
        io = testIo,
    )

    /** 直接回放 resources/learn-v5 样例的远端；[delayMs] 模拟慢网络，[active] 统计并发请求数。 */
    private class FakeLearnApi : com.echinese.core.data.api.LearnContentApi {
        var delayMs: Long = 0
        var active: Int = 0
            private set
        var maxActive: Int = 0
            private set
        var catalogCalls: Int = 0
            private set
        var catalogCourseCalls: Int = 0
            private set
        var catalogCompleted: Int = 0
            private set
        var catalogCourseCompleted: Int = 0
            private set
        /** 远端当前发布的内容版本；切到 0.2.0 模拟后台发现新版本。 */
        var contentVersion: String = LearnSamples.VERSION

        private fun courses() = listOf(
            course(LearnSamples.HSK1, LearnSamples.PACK1),
            course(LearnSamples.HSK2, LearnSamples.PACK2),
        )

        fun resetCounters() {
            active = 0
            maxActive = 0
            catalogCalls = 0
            catalogCourseCalls = 0
            catalogCompleted = 0
            catalogCourseCompleted = 0
        }

        override suspend fun catalog(subject: String): List<LearnCatalogCourse> {
            catalogCalls++
            pause()
            catalogCompleted++
            return courses()
        }

        override suspend fun catalogCourse(courseId: String): LearnCatalogCourse? {
            catalogCourseCalls++
            pause()
            catalogCourseCompleted++
            return courses().firstOrNull { it.courseId == courseId }
        }

        override suspend fun manifest(packId: String, contentVersion: String): JsonObject =
            LearnSamples.manifest(packId)

        override suspend fun entry(packId: String, contentVersion: String): JsonObject {
            val text = LearnSamples.text("$packId-entry.json")
                .replace("\"contentVersion\":\"${LearnSamples.VERSION}\"", "\"contentVersion\":\"$contentVersion\"")
            return EJson.decodeFromString(JsonObject.serializer(), text)
        }

        override suspend fun knowledge(packId: String, contentVersion: String): JsonObject? = null

        override fun mediaUrl(packId: String, contentVersion: String, assetId: String): String =
            "https://cdn.test/$packId/$contentVersion/$assetId"

        private suspend fun pause() {
            active++
            maxActive = maxOf(maxActive, active)
            try {
                if (delayMs > 0) delay(delayMs)
            } finally {
                active--
            }
        }

        private fun course(courseId: String, packId: String) = LearnCatalogCourse(
            courseId = courseId,
            packId = packId,
            subject = "zh",
            title = courseId,
            contentVersion = contentVersion,
            contentHash = "sha256:test-$contentVersion",
        )
    }
}
