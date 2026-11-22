package com.echinese.core.data.content.v2

import com.echinese.core.data.api.ContentApiV2
import com.echinese.core.data.db.withDatabase
import com.echinese.core.model.v2.KnowledgePoint
import com.echinese.core.model.v2.Page
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * V-02：缓存优先的 v2 内容仓库（JVM 内存 SQLite）。
 *
 * 内存缓存命中时同一实例不再请求；版本校验发生在新的仓库实例读 content_blob 时（模拟重启），
 * 用缓存里的 version 调接口，返回 null 用缓存，有新内容则替换。
 */
class ContentRepositoriesV2Test {

    @Test
    fun 首读走接口并写缓存_二读命中缓存不再请求() = runTest {
        withDatabase { db ->
            val api = MockContentApiV2()
            val repo = CachedCourseRepositoryV2(api, db)

            val first = repo.outline("hsk3")
            assertEquals(1, first.version)
            assertEquals(1, api.calls)
            assertEquals(1, db.contentBlobQueries.byKind(KIND_V2_OUTLINE).executeAsList().size)

            val second = repo.outline("hsk3")
            assertEquals(first, second)
            assertEquals(1, api.calls, "内存缓存命中不应再请求接口")
        }
    }

    @Test
    fun 版本变化后冷启动替换缓存() = runTest {
        withDatabase { db ->
            val api = MockContentApiV2()
            val first = CachedCourseRepositoryV2(api, db)
            assertEquals(1, first.outline("hsk3").version)

            api.version = 2
            // 同一实例内存命中：不请求，仍返回旧版本。
            assertEquals(1, first.outline("hsk3").version)
            assertEquals(1, api.calls)

            // 冷启动（新实例）：读缓存的 version 1 校验，拿到 version 2 并替换。
            val restarted = CachedCourseRepositoryV2(api, db)
            assertEquals(2, restarted.outline("hsk3").version)
            assertEquals(listOf(2L), db.contentBlobQueries.byKind(KIND_V2_OUTLINE).executeAsList().map { it.version })
        }
    }

    @Test
    fun lesson和paper也按版本缓存() = runTest {
        withDatabase { db ->
            val api = MockContentApiV2()
            val repo = CachedCourseRepositoryV2(api, db)

            assertEquals(1, repo.lesson("L-3-04").version)
            assertEquals(1, repo.paper("quick-hsk3").version)
            val callsAfterFirst = api.calls
            assertEquals(1, repo.lesson("L-3-04").version)
            assertEquals(1, repo.paper("quick-hsk3").version)
            assertEquals(callsAfterFirst, api.calls, "第二次读命中内存缓存")

            api.version = 2
            val restarted = CachedCourseRepositoryV2(api, db)
            assertEquals(2, restarted.lesson("L-3-04").version)
            assertEquals(2, restarted.paper("quick-hsk3").version)
        }
    }

    @Test
    fun 接口异常时退回缓存() = runTest {
        withDatabase { db ->
            val api = MockContentApiV2()
            CachedCourseRepositoryV2(api, db).outline("hsk3")

            api.failNext = 1
            val restarted = CachedCourseRepositoryV2(api, db)
            assertEquals(1, restarted.outline("hsk3").version, "网络失败时用缓存")
        }
    }

    @Test
    fun 没有缓存且接口异常时抛出() = runTest {
        withDatabase { db ->
            val api = MockContentApiV2().apply { failNext = 1 }
            val repo = CachedCourseRepositoryV2(api, db)
            assertFailsWith<IllegalStateException> { repo.outline("hsk3") }
        }
    }

    @Test
    fun db为空时只用内存缓存() = runTest {
        val api = MockContentApiV2()
        val courses = CachedCourseRepositoryV2(api, null)
        val first = courses.outline("hsk3")
        assertEquals(first, courses.outline("hsk3"))
        assertEquals(1, api.calls)

        val syllabus = CachedSyllabusRepository(api, null)
        assertEquals(32, syllabus.points(level = 3, kind = null).first().size)
    }

    @Test
    fun points先发缓存再发新数据() = runTest {
        withDatabase { db ->
            val api = MutablePointsApi(pages = listOf(word("W-A")))
            val repo = CachedSyllabusRepository(api, db)

            assertEquals(listOf("W-A"), repo.points(level = 3, kind = null).first().map { it.id })
            assertEquals(1, db.contentBlobQueries.byKind(KIND_V2_POINTS).executeAsList().size)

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
            val api = MockContentApiV2()
            val repo = CachedSyllabusRepository(api, db)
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
            val api = MockContentApiV2()
            val repo = CachedSyllabusRepository(api, db)

            val words = repo.points(level = 3, kind = "word").first()
            assertEquals(13, words.size)
            val rows = db.contentBlobQueries.byKind(KIND_V2_POINTS).executeAsList()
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
            val repo = CachedSyllabusRepository(MockContentApiV2(), db)
            assertTrue(repo.pointsByIds(emptyList()).isEmpty())
            assertTrue(repo.pointsByIds(listOf("missing-a", "missing-b")).isEmpty())
        }
    }

    private fun word(id: String) = KnowledgePoint.Word(
        id = id,
        level = 3,
        hanzi = id.removePrefix("W-"),
        pinyin = "test",
    )

    /** 分页可控的考纲接口；其余方法交给 Mock。 */
    private class MutablePointsApi(
        private val delegate: ContentApiV2 = MockContentApiV2(),
        var pages: List<KnowledgePoint> = emptyList(),
    ) : ContentApiV2 by delegate {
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
}
