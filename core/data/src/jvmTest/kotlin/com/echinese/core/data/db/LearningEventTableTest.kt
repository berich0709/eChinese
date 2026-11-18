package com.echinese.core.data.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** learning_event：增删改查，以及待上传列表（按 ts 排序限条数）和批量标记已同步。 */
class LearningEventTableTest {
    @Test fun 增删改查() = withDatabase { db ->
        val q = db.learningEventQueries
        assertNull(q.get("e1").executeAsOneOrNull())

        q.put(
            id = "e1",
            ts = 1_000L,
            kind = "answer",
            itemId = "item-1",
            itemVersion = 3L,
            contextJson = """{"source":"lesson","id":"ls-1"}""",
            responseJson = """{"choice":"A"}""",
            resultJson = null,
            synced = 0L,
        )
        val row = q.get("e1").executeAsOne()
        assertEquals(1_000L, row.ts)
        assertEquals("answer", row.kind)
        assertEquals("item-1", row.itemId)
        assertEquals(3L, row.itemVersion)
        assertEquals("""{"source":"lesson","id":"ls-1"}""", row.contextJson)
        assertEquals("""{"choice":"A"}""", row.responseJson)
        assertNull(row.resultJson)
        assertEquals(0L, row.synced)

        q.put(
            id = "e1",
            ts = 1_000L,
            kind = "answer",
            itemId = "item-1",
            itemVersion = 3L,
            contextJson = """{"source":"lesson","id":"ls-1"}""",
            responseJson = """{"choice":"B"}""",
            resultJson = """{"score":1.0}""",
            synced = 0L,
        )
        assertEquals("""{"choice":"B"}""", q.get("e1").executeAsOne().responseJson)
        assertEquals("""{"score":1.0}""", q.get("e1").executeAsOne().resultJson)

        q.remove("e1")
        assertNull(q.get("e1").executeAsOneOrNull())
    }

    @Test fun 待上传按时间排序并批量标记已同步() = withDatabase { db ->
        val q = db.learningEventQueries
        fun add(id: String, ts: Long, synced: Long = 0L) {
            q.put(id, ts, "answer", null, null, "{}", null, null, synced)
        }

        add("e-late", 300L)
        add("e-early", 100L)
        add("e-mid", 200L)
        add("e-synced", 50L, synced = 1L)

        assertEquals(3L, q.pendingCount().executeAsOne())
        assertEquals(listOf("e-early", "e-mid", "e-late"), q.pending(10L).executeAsList().map { it.id })
        assertEquals(listOf("e-early", "e-mid"), q.pending(2L).executeAsList().map { it.id })

        q.markSynced(listOf("e-early", "e-mid"))
        assertEquals(1L, q.pendingCount().executeAsOne())
        assertEquals(listOf("e-late"), q.pending(10L).executeAsList().map { it.id })
        assertEquals(1L, q.get("e-early").executeAsOne().synced)
        assertEquals(0L, q.get("e-late").executeAsOne().synced)

        // 重复标记幂等
        q.markSynced(listOf("e-early"))
        assertEquals(1L, q.get("e-early").executeAsOne().synced)
        assertEquals(1L, q.pendingCount().executeAsOne())
    }
}
