package com.echinese.core.data.content

import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.PointKind
import com.echinese.core.model.syllabus.pointKindOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V-02：MockContentApi 读 V-01 的 repos JSON，覆盖过滤、分页、版本与题索引。 */
class MockContentApiTest {

    @Test
    fun 考纲与考点来自演示内容() = runTest {
        val api = MockContentApi()
        assertEquals((1..9).toList(), api.levels().map { it.level })
        assertEquals(106, api.points(limit = 500).items.size)
        assertEquals(8, api.questionTypes(3).size)
        assertTrue(api.questionTypes(9).isNotEmpty())
    }

    @Test
    fun points按级别和类别过滤() = runTest {
        val page = api().points(level = 3, kind = PointKind.WORD, limit = 500)
        assertEquals(13, page.items.size)
        assertTrue(page.items.all { it.level == 3 && pointKindOf(it.id) == PointKind.WORD })
        assertNull(page.nextCursor)

        assertTrue(api().points(level = 9, kind = PointKind.WORD).items.isEmpty())
    }

    @Test
    fun points按cursor偏移量分页() = runTest {
        val api = api()
        val all = mutableListOf<KnowledgePoint>()
        var cursor: String? = null
        var pages = 0
        do {
            val page = api.points(level = 3, kind = PointKind.WORD, cursor = cursor, limit = 5)
            assertTrue(page.items.size <= 5)
            all += page.items
            cursor = page.nextCursor
            pages++
        } while (cursor != null)
        assertEquals(13, all.size)
        assertEquals(13, all.map { it.id }.distinct().size)
        assertEquals(3, pages)
    }

    @Test
    fun knownVersion一致时返回null_版本变化后返回新内容() = runTest {
        val api = api()
        assertNull(api.course("hsk3", knownVersion = 1))
        assertEquals(1, api.course("hsk3")?.version)
        assertNull(api.lesson("L-3-04", knownVersion = 1))
        assertEquals(1, api.lesson("L-3-04")?.version)

        api.version = 2
        assertNull(api.course("hsk3", knownVersion = 2))
        assertEquals(2, api.course("hsk3", knownVersion = 1)?.version)
        assertNull(api.lesson("L-3-04", knownVersion = 2))
        assertEquals(2, api.lesson("L-3-04", knownVersion = 1)?.version)
    }

    @Test
    fun items从全部课时和试卷里按id找并保持顺序() = runTest {
        val items = api().items(
            listOf("it-quick-01", "missing-item", "it-3-04-01", "it-quick-01"),
        )
        assertEquals(listOf("it-quick-01", "it-3-04-01"), items.map { it.id })
        assertEquals("W-老师", items.first().primaryPointId)
    }

    @Test
    fun 试卷与离线包清单() = runTest {
        val api = api()
        assertEquals(listOf("mock-hsk3-1"), api.papers(level = 3, kind = "mock").map { it.id })
        // Q-03：分项卷按 HSK 3 的 8 个题型各一套。
        assertEquals(8, api.papers(level = 3, kind = "section").size)
        val quick = api.paper("quick-hsk3")
        assertEquals(5, quick?.parts?.sumOf { part -> part.groups.sumOf { it.items.size } })
        assertEquals(9, api.packageManifest("hsk3")?.lessons?.size)
        assertNull(api.packageManifest("missing-course"))
    }

    private fun api() = MockContentApi()
}
