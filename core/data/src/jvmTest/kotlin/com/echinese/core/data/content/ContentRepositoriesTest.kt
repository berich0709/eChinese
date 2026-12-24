package com.echinese.core.data.content

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.db.withDatabase
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.Page
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * 缓存优先的 repos 内容仓库（JVM 内存 SQLite）。
 *
 * PF-1 ③：有缓存时立即返回，后台带 knownVersion 校验；版本变了更新缓存，下次读取拿到新值。
 * 同一 id 的并发读取只发一次网络；没有缓存且接口失败时抛出（学习页错误态）。
 */
class ContentRepositoriesTest {

    @Test
    fun 首读走接口并写缓存_二读命中缓存不再请求() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = CachedCourseRepository(api, db, io = Dispatchers.Unconfined)

            val first = repo.outline("hsk3")
            assertEquals(1, first.version)
            assertEquals(1, api.calls)
            assertEquals(1, db.contentBlobQueries.byKind(KIND_OUTLINE).executeAsList().size)

            val second = repo.outline("hsk3")
            assertEquals(first, second)
            assertEquals(1, api.calls, "内存缓存命中不应再请求接口")
        }
    }

    @Test
    fun 版本变化后冷启动先返回缓存_后台校验后再替换() = runTest {
        withDatabase { db ->
            val delegate = MockContentApi()
            val api = SlowCourseApi(delegate)
            val first = CachedCourseRepository(api, db, io = Dispatchers.Unconfined)
            assertEquals(1, first.outline("hsk3").version)

            delegate.version = 2
            // 同一实例内存命中：不请求，仍返回旧版本。
            assertEquals(1, first.outline("hsk3").version)
            assertEquals(1, delegate.calls)

            // 冷启动（新实例）：读缓存的 version 1 立即返回；10 秒的网络校验在后台跑。
            api.delayMs = 10_000
            val restarted = CachedCourseRepository(api, db, scope = backgroundScope, io = Dispatchers.Unconfined)
            assertEquals(1, restarted.outline("hsk3").version, "有缓存时先返回缓存，不等网络")
            advanceTimeBy(10_001)
            runCurrent()
            assertEquals(2, restarted.outline("hsk3").version, "后台校验到新版本后下次读取是新内容")
            assertEquals(listOf(2L), db.contentBlobQueries.byKind(KIND_OUTLINE).executeAsList().map { it.version })
        }
    }

    /**
     * 真机场景（PF-1 追修）：本机缓存已有 + 后台校验正卡在网络上时，前台再读不能排在它后面。
     * 旧实现把缓存读取和后台校验放在同一把 id 锁里，第二次 outline / lesson 会等满 10 秒。
     */
    @Test
    fun 后台校验挂起时再读缓存不排队() = runTest {
        withDatabase { db ->
            val api = SlowCourseApi()
            val warm = CachedCourseRepository(api, db, io = Dispatchers.Unconfined)
            assertEquals(1, warm.outline("hsk3").version)
            assertEquals(1, warm.lesson("L-3-04").version)
            assertEquals(1, warm.paper("quick-hsk3").version)

            api.delayMs = 10_000
            api.resetCounters()
            val cold = CachedCourseRepository(api, db, scope = backgroundScope, io = Dispatchers.Unconfined)
            // 先读一遍：命中的缓存立即返回，同时三个后台校验各自发出、卡在 10 秒的网络里。
            assertEquals(1, cold.outline("hsk3").version)
            assertEquals(1, cold.lesson("L-3-04").version)
            assertEquals(1, cold.paper("quick-hsk3").version)
            runCurrent()
            assertEquals(3, api.active, "outline / lesson / paper 的后台校验应同时在跑")

            withTimeout(100) {
                assertEquals(1, cold.outline("hsk3").version)
                assertEquals(1, cold.lesson("L-3-04").version)
                assertEquals(1, cold.paper("quick-hsk3").version)
            }
            assertEquals(3, api.active, "前台读缓存不应等后台校验")

            advanceTimeBy(10_001)
            runCurrent()
            assertEquals(0, api.active)
        }
    }

    @Test
    fun 同一课程并发取大纲只发一次网络() = runTest {
        withDatabase { db ->
            val api = SlowCourseApi(MockContentApi())
            api.delayMs = 10_000
            val repo = CachedCourseRepository(api, db, io = Dispatchers.Unconfined)
            val results = List(5) { async { repo.outline("hsk3") } }.awaitAll()
            assertEquals(List(5) { 1 }, results.map { it.version })
            assertEquals(1, api.courseCalls, "同一 courseId 的并发读取应合并成一次网络")
        }
    }

    @Test
    fun lesson和paper也按版本缓存() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = CachedCourseRepository(api, db, io = Dispatchers.Unconfined)

            assertEquals(1, repo.lesson("L-3-04").version)
            assertEquals(1, repo.paper("quick-hsk3").version)
            val callsAfterFirst = api.calls
            assertEquals(1, repo.lesson("L-3-04").version)
            assertEquals(1, repo.paper("quick-hsk3").version)
            assertEquals(callsAfterFirst, api.calls, "第二次读命中内存缓存")

            api.version = 2
            val restarted = CachedCourseRepository(api, db, scope = backgroundScope, io = Dispatchers.Unconfined)
            assertEquals(1, restarted.lesson("L-3-04").version, "有缓存先显示")
            assertEquals(1, restarted.paper("quick-hsk3").version, "有缓存先显示")
            advanceTimeBy(10_001)
            runCurrent()
            assertEquals(2, restarted.lesson("L-3-04").version)
            assertEquals(2, restarted.paper("quick-hsk3").version)
        }
    }

    @Test
    fun 接口异常时退回缓存() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            CachedCourseRepository(api, db, io = Dispatchers.Unconfined).outline("hsk3")

            api.failNext = 1
            val restarted = CachedCourseRepository(api, db, scope = backgroundScope, io = Dispatchers.Unconfined)
            assertEquals(1, restarted.outline("hsk3").version, "网络失败时用缓存")
            advanceTimeBy(1)
            runCurrent()
            assertEquals(1, restarted.outline("hsk3").version, "后台校验失败也不影响缓存")
        }
    }

    @Test
    fun 没有缓存且接口异常时抛出() = runTest {
        withDatabase { db ->
            val api = MockContentApi().apply { failNext = 1 }
            val repo = CachedCourseRepository(api, db, io = Dispatchers.Unconfined)
            assertFailsWith<IllegalStateException> { repo.outline("hsk3") }
        }
    }

    @Test
    fun db为空时只用内存缓存() = runTest {
        val api = MockContentApi()
        val courses = CachedCourseRepository(api, null, io = Dispatchers.Unconfined)
        val first = courses.outline("hsk3")
        assertEquals(first, courses.outline("hsk3"))
        assertEquals(1, api.calls)

        val syllabus = CachedSyllabusRepository(api, null, io = Dispatchers.Unconfined)
        assertEquals(33, syllabus.points(level = 3, kind = null).first().size)
    }

    @Test
    fun points先发缓存再发新数据() = runTest {
        withDatabase { db ->
            val api = MutablePointsApi(pages = listOf(word("W-A")))
            val repo = CachedSyllabusRepository(api, db, io = Dispatchers.Unconfined)

            assertEquals(listOf("W-A"), repo.points(level = 3, kind = null).first().map { it.id })
            assertEquals(1, db.contentBlobQueries.byKind(KIND_POINTS).executeAsList().size)

            api.pages = listOf(word("W-A"), word("W-B"))
            val emissions = repo.points(level = 3, kind = null).toList()
            assertEquals(
                listOf(listOf("W-A"), listOf("W-A", "W-B")),
                emissions.map { points -> points.map { it.id } },
            )
        }
    }

    @Test
    fun pointsByIds保持传入顺序并跳过找不到的() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = CachedSyllabusRepository(api, db, io = Dispatchers.Unconfined)
            val ids = listOf("W-老师", "missing-point", "G-1-是字句-01", "W-你好", "W-老师")
            assertEquals(
                listOf("W-老师", "G-1-是字句-01", "W-你好", "W-老师"),
                repo.pointsByIds(ids).map { it.id },
            )
        }
    }

    @Test
    fun points按级别和类别读缓存() = runTest {
        withDatabase { db ->
            val api = MockContentApi()
            val repo = CachedSyllabusRepository(api, db, io = Dispatchers.Unconfined)

            val words = repo.points(level = 3, kind = "word").first()
            assertEquals(13, words.size)
            val rows = db.contentBlobQueries.byKind(KIND_POINTS).executeAsList()
            assertEquals(1, rows.size)
            assertEquals("3:word", rows.single().id)

            // 第二遍先收到缓存，再由接口确认；内容没变不重复发。
            val again = repo.points(level = 3, kind = "word").toList()
            assertEquals(1, again.size)
            assertEquals(words, again.single())
        }
    }

    @Test
    fun 空id列表与找不到的考点() = runTest {
        withDatabase { db ->
            val repo = CachedSyllabusRepository(MockContentApi(), db, io = Dispatchers.Unconfined)
            assertTrue(repo.pointsByIds(emptyList()).isEmpty())
            assertTrue(repo.pointsByIds(listOf("missing-a", "missing-b")).isEmpty())
        }
    }

    @Test
    fun `REQ-009 课程仓库切换界面语言后缓存按语言隔离不串语`() = runTest {
        withDatabase { db ->
            var currentLang = "id"
            val api = LangAwareContentApi(lang = { currentLang })
            val repo = CachedCourseRepository(api, db, io = Dispatchers.Unconfined, lang = { currentLang })

            val idOutline = repo.outline("hsk3")
            val idLesson = repo.lesson("L-3-04")
            assertEquals("id", idOutline.units.first().title["id"])
            assertEquals("id", idLesson.title["id"])
            assertEquals(1, api.courseCalls)
            assertEquals(1, api.lessonCalls)

            // 切语到 en：不能命中 id 的内存或 content_blob 缓存，应重新按 en 转换并分开存储。
            currentLang = "en"
            val enOutline = repo.outline("hsk3")
            val enLesson = repo.lesson("L-3-04")
            assertEquals("en", enOutline.units.first().title["en"])
            assertEquals("en", enLesson.title["en"])
            assertEquals(2, api.courseCalls)
            assertEquals(2, api.lessonCalls)
            assertEquals(2, db.contentBlobQueries.byKind(KIND_OUTLINE).executeAsList().size)
            assertEquals(2, db.contentBlobQueries.byKind(KIND_LESSON).executeAsList().size)

            // 切回 id：仍直接命中 id 缓存，不再重拉。
            currentLang = "id"
            assertEquals("id", repo.outline("hsk3").units.first().title["id"])
            assertEquals("id", repo.lesson("L-3-04").title["id"])
            assertEquals(2, api.courseCalls)
            assertEquals(2, api.lessonCalls)
        }
    }

    @Test
    fun `REQ-009 考纲仓库切换界面语言后丢弃旧语言单独考点缓存`() = runTest {
        withDatabase { db ->
            var currentLang = "id"
            val api = LangAwareContentApi(lang = { currentLang })
            val repo = CachedSyllabusRepository(api, db, io = Dispatchers.Unconfined, lang = { currentLang })

            val idWord = repo.point("kp_ni") as KnowledgePoint.Word
            assertEquals("id:halo", idWord.meaning["id"])
            assertEquals(1, api.pointCalls)
            assertEquals("id:halo", (repo.point("kp_ni") as KnowledgePoint.Word).meaning["id"])
            assertEquals(1, api.pointCalls)

            currentLang = "zh"
            val zhWord = repo.pointsByIds(listOf("kp_ni")).single() as KnowledgePoint.Word
            assertEquals("zh:halo", zhWord.meaning["zh"])
            assertEquals(2, api.pointCalls)
        }
    }

    private fun word(id: String) = KnowledgePoint.Word(
        id = id,
        level = 3,
        hanzi = id.removePrefix("W-"),
        pinyin = "test",
    )

    /** 课程请求可延迟的接口；其余方法交给 Mock。 */
    private class SlowCourseApi(
        val delegate: MockContentApi = MockContentApi(),
        var delayMs: Long = 0,
    ) : ContentApi by delegate {
        var courseCalls: Int = 0
            private set
        var active: Int = 0
            private set
        var maxActive: Int = 0
            private set

        fun resetCounters() {
            active = 0
            maxActive = 0
            courseCalls = 0
        }

        override suspend fun course(courseId: String, knownVersion: Int?): CourseOutline? = pause {
            courseCalls++
            delegate.course(courseId, knownVersion)
        }

        override suspend fun lesson(lessonId: String, knownVersion: Int?, capabilities: String?): CourseLesson? =
            pause { delegate.lesson(lessonId, knownVersion, capabilities) }

        override suspend fun paper(paperId: String, capabilities: String?): PaperContent? =
            pause { delegate.paper(paperId, capabilities) }

        private suspend fun <T> pause(block: suspend () -> T): T {
            active++
            maxActive = maxOf(maxActive, active)
            try {
                if (delayMs > 0) delay(delayMs)
                return block()
            } finally {
                active--
            }
        }
    }

    /** 分页可控的考纲接口；其余方法交给 Mock。 */
    private class MutablePointsApi(
        private val delegate: ContentApi = MockContentApi(),
        var pages: List<KnowledgePoint> = emptyList(),
    ) : ContentApi by delegate {
        override suspend fun points(
            level: Int?,
            kind: String?,
            updatedSince: Long?,
            cursor: String?,
            limit: Int,
        ): Page<KnowledgePoint> {
            val offset = cursor?.toIntOrNull() ?: 0
            val items = pages.drop(offset).take(limit)
            val next = offset + items.size
            return Page(items, if (next < pages.size) next.toString() else null)
        }
    }

    /** 按当前语言产出不同译文的内容接口，用于验证 REQ-009 切语不串语。 */
    private class LangAwareContentApi(
        private val lang: () -> String,
        private val delegate: MockContentApi = MockContentApi(),
    ) : ContentApi by delegate {
        var courseCalls: Int = 0
        var lessonCalls: Int = 0
        var pointCalls: Int = 0

        override suspend fun course(courseId: String, knownVersion: Int?): CourseOutline? {
            courseCalls++
            val base = delegate.course(courseId, knownVersion) ?: return null
            val current = lang()
            val updatedUnits = base.units.map { it.copy(title = LocalizedText.of(current to current)) }
            return base.copy(units = updatedUnits)
        }

        override suspend fun lesson(lessonId: String, knownVersion: Int?, capabilities: String?): CourseLesson? {
            lessonCalls++
            val base = delegate.lesson(lessonId, knownVersion, capabilities) ?: return null
            val current = lang()
            return base.copy(title = LocalizedText.of(current to current))
        }

        override suspend fun point(pointId: String): KnowledgePoint? {
            pointCalls++
            val current = lang()
            return KnowledgePoint.Word(
                id = pointId,
                level = 1,
                hanzi = "你好",
                pinyin = "nǐ hǎo",
                meaning = LocalizedText.of(current to "$current:halo"),
            )
        }
    }
}
