package com.echinese.core.data.learn

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.net.HttpLearnContentApi
import com.echinese.core.model.Langs
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * REQ-007 课程目录动态发现单测：
 * - catalogCourses() 动态发现全部后端课程并解析 HSK 级别与版本号；
 * - 即使课程不在 courseSlots 中也能按任意 courseId 直接拉课包生成 CourseOutline 与播放 lesson；
 * - 严格保持 courses() / courseForLevel() 原有语义不被破坏；
 * - 断网冷启动时从 SQLite content_blob 目录缓存兜底返回。
 */
class LearnCatalogDiscoveryTest {

    private val apiConfig = ApiConfig(baseUrl = "https://api.test")

    @Test
    fun parseHskLevelFromTitle覆盖常见标题格式并排除版本号30() {
        assertEquals(1, parseHskLevelFromTitle("HSK 1 · 问候与自我介绍"))
        assertEquals(2, parseHskLevelFromTitle("HSK2 日常对话"))
        assertEquals(3, parseHskLevelFromTitle("hsk-3 语法精讲"))
        assertEquals(4, parseHskLevelFromTitle("HSK 3.0 标准 · HSK 4 核心课"))
        assertEquals(0, parseHskLevelFromTitle("商务汉语入门"))
        assertEquals(0, parseHskLevelFromTitle(null))
    }

    @Test
    fun 不在courseSlots里的后端课程也可动态发现并加载大纲与课时且不影响courseForLevel() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val content = LearnCourseContent(
                remote = HttpLearnContentApi(apiConfig, server.engine),
                fallback = MockContentApi(),
                db = db,
                localSlots = emptyMap(),
                uiLang = { Langs.ZH },
            )

            // 1. 原有 slot 语义严格不变：未配置 slot 时 courses() 为空，courseForLevel 返回 null。
            assertTrue(content.courses().isEmpty())
            val repo = CachedCourseRepository(content, db)
            assertNull(repo.courseForLevel(1, Purpose.EXAM))
            assertNull(repo.courseForLevel(2, Purpose.EXAM))

            // 2. 动态目录发现返回后端全部已发布课程，并解析 HSK 级别与版本号。
            val discovered = content.catalogCourses()
            assertEquals(listOf(LearnSamples.HSK1, LearnSamples.HSK2), discovered.map { it.courseId })
            assertEquals(listOf(LearnSamples.PACK1, LearnSamples.PACK2), discovered.map { it.packId })
            assertEquals(listOf(1, 2), discovered.map { it.level })
            assertEquals(LearnSamples.VERSION, discovered.first().contentVersion)
            assertTrue(content.isBackendCourse(LearnSamples.HSK2))

            // 3. 即使不在 courseSlots 中，也能直接按任意后端 courseId 拉大纲和按 lessonId 播课时。
            val outline = content.course(LearnSamples.HSK2) ?: error("expected outline for non-slot course")
            assertEquals(2, outline.level)
            assertTrue(outline.units.isNotEmpty())

            val lesson = content.lesson("ls_h2l300000000") ?: error("expected lesson for non-slot course")
            assertEquals("喝茶还是喝咖啡？", lesson.title[Langs.ZH])
        }
    }

    @Test
    fun 离线冷启动从SQLite目录缓存兜底并可继续打开课程() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val online = LearnCourseContent(
                remote = HttpLearnContentApi(apiConfig, server.engine),
                fallback = MockContentApi(),
                db = db,
                localSlots = emptyMap(),
                uiLang = { Langs.ZH },
            )
            val first = online.catalogCourses()
            assertEquals(2, first.size)
            val onlineOutline = online.course(LearnSamples.HSK2) ?: error("no outline")
            val onlineLesson = online.lesson("ls_h2l300000000") ?: error("no lesson")

            // 模拟断网 + 冷启动新建 LearnCourseContent 实例，共享同一个 SQLite db。
            server.offline = true
            server.reset()
            val offline = LearnCourseContent(
                remote = HttpLearnContentApi(apiConfig, server.engine),
                fallback = MockContentApi(),
                db = db,
                localSlots = emptyMap(),
                uiLang = { Langs.ZH },
            )
            val cachedList = offline.catalogCourses()
            assertEquals(first.map { it.courseId }, cachedList.map { it.courseId })
            assertEquals(onlineOutline, offline.course(LearnSamples.HSK2))
            assertEquals(onlineLesson, offline.lesson("ls_h2l300000000"))
        }
    }

    @Test
    fun courseVersions与packReleases在线返回历史且离线优雅返回空列表() = runTest {
        withDatabase { db ->
            val server = LearnSampleServer()
            val content = LearnCourseContent(
                remote = HttpLearnContentApi(apiConfig, server.engine),
                fallback = MockContentApi(),
                db = db,
                localSlots = emptyMap(),
                uiLang = { Langs.ZH },
            )

            val versions = content.courseVersions(LearnSamples.HSK1)
            assertEquals(2, versions.size)
            assertTrue(versions.first().isActive)
            val releases = content.packReleases(LearnSamples.PACK1)
            assertEquals(2, releases.size)

            server.offline = true
            assertTrue(content.courseVersions(LearnSamples.HSK1).isEmpty())
            assertTrue(content.packReleases(LearnSamples.PACK1).isEmpty())
        }
    }

    @Test
    fun toDiscoveredCourseDetail解析多语标题简介课数时长与标签() {
        val rich = com.echinese.core.model.learn.LearnCatalogCourse(
            courseId = "cr_hsk1",
            packId = "pk_1",
            subject = "zh",
            title = "基础问候",
            contentVersion = "1.0.0",
            visibility = "public",
            localizedTitle = mapOf("zh-Hans" to "基础问候", "en" to "Basic Greetings", "id" to "Sapaan Dasar"),
            summary = mapOf("id" to "Belajar menyapa sehari-hari", "en" to "Everyday greetings"),
            unitCount = 2,
            lessonCount = 8,
            estimatedMinutes = 45,
            translationLocales = listOf("en", "id"),
            tags = listOf("hsk1", "starter"),
        )
        val detail = toDiscoveredCourseDetail(rich)!!
        assertEquals("Sapaan Dasar", detail.title[Langs.ID])
        assertEquals("Basic Greetings", detail.title[Langs.EN])
        assertEquals("基础问候", detail.title[Langs.ZH])
        assertEquals("Belajar menyapa sehari-hari", detail.summary[Langs.ID])
        assertEquals(1, detail.level)
        assertEquals(2, detail.unitCount)
        assertEquals(8, detail.lessonCount)
        assertEquals(45, detail.estimatedMinutes)
        assertEquals(listOf("hsk1", "starter"), detail.tags)
    }
}
