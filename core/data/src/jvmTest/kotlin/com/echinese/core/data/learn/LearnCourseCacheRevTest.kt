package com.echinese.core.data.learn

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.ContentCache
import com.echinese.core.data.content.KIND_LESSON
import com.echinese.core.data.content.KIND_OUTLINE
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.content.convertedCacheKey
import com.echinese.core.data.content.defaultCacheClock
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.net.HttpLearnContentApi
import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * CT-7：v2_outline / v2_lesson 的缓存键带转换器版本（LEARN_CONVERSION_REV）。
 *
 * - 升级前写的缓存（裸 id / 旧 rev）不会被命中：冷启动重新转换，不再把旧步骤（version = 1_000_000）交给界面；
 * - 同一 rev 内仍按课程 contentVersion 校验：版本没变就用缓存，不重复转换 / 下载；
 * - paper 不分转换器版本（仍按 id 缓存），这里不做额外断言。
 */
class LearnCourseCacheRevTest {

    private val apiConfig = ApiConfig(baseUrl = "https://api.test")
    private val lessonId = "ls_h1l100000000"

    @Test
    fun 升级前没有转换器版本的缓存不会被命中() = runTest {
        withDatabase { db ->
            val (outline, lesson) = outlineAndLesson(db)
            // 旧版 App 直接按课程 / 课时 id 写缓存；转换产物是旧逻辑（整课步骤 version = 1_000_000）。
            seedStale(db, keyOf = { it }, outline = outline, lesson = lesson)

            val upgraded = CachedCourseRepository(content(db), db)
            val freshOutline = upgraded.outline(LearnSamples.HSK1) ?: error("no outline after upgrade")
            val freshLesson = upgraded.lesson(lessonId) ?: error("no lesson after upgrade")

            assertEquals(outline, freshOutline, "旧大纲缓存不能被命中，必须重新转换")
            assertEquals(lesson, freshLesson, "旧整课缓存不能被命中，必须重新转换")
            assertCurrentRows(db)
        }
    }

    @Test
    fun 转换器版本变化后大纲和整课都会重新转换() = runTest {
        withDatabase { db ->
            val (outline, lesson) = outlineAndLesson(db)
            // 上一个 rev 写的缓存：键和当前 rev 不同，即使课程 contentVersion 一样也不能命中。
            val oldRev = LEARN_CONVERSION_REV - 1
            seedStale(db, keyOf = { convertedCacheKey(it, oldRev) }, outline = outline, lesson = lesson)

            val upgraded = CachedCourseRepository(content(db), db)
            val freshOutline = upgraded.outline(LearnSamples.HSK1) ?: error("no outline after rev bump")
            val freshLesson = upgraded.lesson(lessonId) ?: error("no lesson after rev bump")

            assertEquals(outline, freshOutline, "rev 变了，大纲要重新转换")
            assertEquals(lesson, freshLesson, "rev 变了，整课要重新转换")
            assertCurrentRows(db)
        }
    }

    @Test
    fun 同一转换器版本命中缓存不重复转换() = runTest {
        withDatabase { db ->
            val version = learnVersionInt(LearnSamples.VERSION)
            val outline = CourseOutline(id = "cr_cache", level = 1, version = version)
            val lesson = CourseLesson(id = "ls_cache", version = version)
            val api = RecordingContentApi(outline, lesson)

            val warm = CachedCourseRepository(api, db)
            assertEquals(outline, warm.outline(outline.id))
            assertEquals(lesson, warm.lesson(lesson.id))
            assertEquals(1, api.outlineFetches)
            assertEquals(1, api.lessonFetches)

            // 冷启动：同一个 rev，先返回缓存；后台带版本校验，接口返回 null（304），不重新转换。
            api.reset()
            val restarted = CachedCourseRepository(api, db, scope = backgroundScope)
            assertEquals(outline, restarted.outline(outline.id))
            assertEquals(lesson, restarted.lesson(lesson.id))
            // 后台校验不是 advanceUntilIdle 的语义（backgroundScope 的延迟任务要显式推进时间）。
            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf<Int?>(version), api.outlineKnown, "同一 rev 内仍带缓存版本校验")
            assertEquals(listOf<Int?>(version), api.lessonKnown, "同一 rev 内仍带缓存版本校验")
            assertEquals(0, api.outlineFetches, "命中缓存时不应重新转换大纲")
            assertEquals(0, api.lessonFetches, "命中缓存时不应重新转换整课")
        }
    }

    /** 直接转换一份当前逻辑的课程结构（不经过 CachedCourseRepository，不写 v2_outline / v2_lesson）。 */
    private suspend fun outlineAndLesson(db: EchineseDb): Pair<CourseOutline, CourseLesson> {
        val content = content(db)
        val outline = content.course(LearnSamples.HSK1) ?: error("no outline")
        val lesson = content.lesson(lessonId) ?: error("no lesson")
        return outline to lesson
    }

    /** 模拟旧版缓存：键由 [keyOf] 决定（裸 id = 没有 rev；convertedCacheKey(旧 rev) = rev 不同）。 */
    private suspend fun seedStale(
        db: EchineseDb,
        keyOf: (String) -> String,
        outline: CourseOutline,
        lesson: CourseLesson,
    ) {
        val cache = ContentCache(db, defaultCacheClock())
        val version = learnVersionInt(LearnSamples.VERSION)
        // 空 units 标记旧的大纲转换产物；整课把步骤 version 改成旧版的课程包版本（真机症状）。
        cache.put(
            KIND_OUTLINE,
            keyOf(outline.id),
            version,
            outline.copy(units = emptyList()),
            CourseOutline.serializer(),
        )
        val staleLesson = lesson.copy(
            sections = lesson.sections.map { section ->
                section.copy(items = section.items.map { it.copy(version = OLD_STEP_VERSION) })
            },
        )
        cache.put(KIND_LESSON, keyOf(lesson.id), version, staleLesson, CourseLesson.serializer())
    }

    /** 重新转换后，两份产物按带 rev 的键写回 content_blob。 */
    private fun assertCurrentRows(db: EchineseDb) {
        val version = learnVersionInt(LearnSamples.VERSION).toLong()
        assertNotNull(
            db.contentBlobQueries.get(convertedCacheKey(LearnSamples.HSK1), version).executeAsOneOrNull(),
            "大纲应按带转换器版本的键写回缓存",
        )
        assertNotNull(
            db.contentBlobQueries.get(convertedCacheKey(lessonId), version).executeAsOneOrNull(),
            "整课应按带转换器版本的键写回缓存",
        )
    }

    private fun content(db: EchineseDb): LearnCourseContent = LearnCourseContent(
        remote = HttpLearnContentApi(apiConfig, LearnSampleServer().engine),
        fallback = MockContentApi(),
        db = db,
        localSlots = mapOf("1/exam" to LearnSamples.HSK1),
        uiLang = { Langs.ZH },
    )

    /** 记录仓库传下来的 knownVersion，并像接口一样在版本一致时返回 null（304）。 */
    private class RecordingContentApi(
        private val outline: CourseOutline,
        private val lesson: CourseLesson,
    ) : ContentApi by MockContentApi() {

        val outlineKnown = mutableListOf<Int?>()
        val lessonKnown = mutableListOf<Int?>()
        var outlineFetches = 0
        var lessonFetches = 0

        fun reset() {
            outlineKnown.clear()
            lessonKnown.clear()
            outlineFetches = 0
            lessonFetches = 0
        }

        override suspend fun course(courseId: String, knownVersion: Int?): CourseOutline? {
            outlineKnown += knownVersion
            if (knownVersion == outline.version) return null
            outlineFetches++
            return outline
        }

        override suspend fun lesson(lessonId: String, knownVersion: Int?, capabilities: String?): CourseLesson? {
            lessonKnown += knownVersion
            if (knownVersion == lesson.version) return null
            lessonFetches++
            return lesson
        }
    }

    private companion object {
        /** CT-6 之前写进 Item.version 的课程包版本（真机「需要更新 App」的旧缓存）。 */
        const val OLD_STEP_VERSION = 1_000_000
    }
}
