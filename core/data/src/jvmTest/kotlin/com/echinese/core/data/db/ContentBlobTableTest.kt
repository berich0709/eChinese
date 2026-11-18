package com.echinese.core.data.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** content_blob：按 (id, version) 读写、按 kind 列表、按 lastAccess 淘汰未固定内容。 */
class ContentBlobTableTest {
    @Test fun 按主键读写替换和删除() {
        withDatabase { db ->
            val q = db.contentBlobQueries
            assertNull(q.get("lesson-1", 1L).executeAsOneOrNull())

            q.put("lesson-1", "lesson", 1L, """{"id":"lesson-1"}""", "hash-1", 0L, 100L)
            val first = q.get("lesson-1", 1L).executeAsOne()
            assertEquals("lesson", first.kind)
            assertEquals("""{"id":"lesson-1"}""", first.json)
            assertEquals(0L, first.pinned)

            q.put("lesson-1", "lesson", 2L, """{"id":"lesson-1","v":2}""", "hash-2", 0L, 200L)
            assertEquals(2L, q.get("lesson-1", 2L).executeAsOne().version)
            assertEquals(1L, q.get("lesson-1", 1L).executeAsOne().version)

            // 同一 (id, version) 用新内容覆盖
            q.put("lesson-1", "lesson", 2L, """{"id":"lesson-1","v":2,"cached":true}""", "hash-3", 0L, 300L)
            assertEquals("hash-3", q.get("lesson-1", 2L).executeAsOne().hash)

            q.remove("lesson-1", 1L)
            assertNull(q.get("lesson-1", 1L).executeAsOneOrNull())
            assertNotNull(q.get("lesson-1", 2L).executeAsOneOrNull())
        }
    }

    @Test fun 按种类列表并按最近访问排序() {
        withDatabase { db ->
            val q = db.contentBlobQueries
            q.put("lesson-1", "lesson", 1L, "{}", "h1", 0L, 100L)
            q.put("lesson-2", "lesson", 1L, "{}", "h2", 0L, 200L)
            q.put("paper-1", "paper", 1L, "{}", "h3", 0L, 300L)

            assertEquals(listOf("lesson-2", "lesson-1"), q.byKind("lesson").executeAsList().map { it.id })
            assertEquals(listOf("paper-1"), q.byKind("paper").executeAsList().map { it.id })
            assertEquals(0, q.byKind("config").executeAsList().size)

            q.touch(400L, "lesson-1", 1L)
            assertEquals(400L, q.get("lesson-1", 1L).executeAsOne().lastAccess)
            assertEquals(listOf("lesson-1", "lesson-2"), q.byKind("lesson").executeAsList().map { it.id })
        }
    }

    @Test fun 淘汰只删未固定的旧内容() {
        withDatabase { db ->
            val q = db.contentBlobQueries
            q.put("old-pinned", "lesson", 1L, "{}", "h1", 1L, 10L)
            q.put("old", "lesson", 1L, "{}", "h2", 0L, 100L)
            q.put("mid", "lesson", 1L, "{}", "h3", 0L, 200L)
            q.put("new", "lesson", 1L, "{}", "h4", 0L, 300L)

            // 未固定内容按 lastAccess 从旧到新，固定内容不参与淘汰候选
            assertEquals(listOf("old", "mid", "new"), q.oldestUnpinned(10L).executeAsList().map { it.id })
            assertEquals(listOf("old"), q.oldestUnpinned(1L).executeAsList().map { it.id })

            // 严格早于 cutoff 的未固定内容被删；恰好等于 cutoff、以及固定内容保留
            q.evictUnpinnedOlderThan(200L)
            assertNull(q.get("old", 1L).executeAsOneOrNull())
            assertNotNull(q.get("mid", 1L).executeAsOneOrNull())
            assertNotNull(q.get("new", 1L).executeAsOneOrNull())
            assertNotNull(q.get("old-pinned", 1L).executeAsOneOrNull())
        }
    }
}
