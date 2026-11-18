package com.echinese.core.data.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** progress_overlay：按 nodeId 读写、按 source 清理。 */
class ProgressOverlayTableTest {
    @Test fun 按节点读写替换和删除() = withDatabase { db ->
        val q = db.progressOverlayQueries
        assertNull(q.get("n1").executeAsOneOrNull())

        q.put("n1", """{"stars":2}""", "optimistic", 100L)
        val row = q.get("n1").executeAsOne()
        assertEquals("""{"stars":2}""", row.state)
        assertEquals("optimistic", row.source)
        assertEquals(100L, row.ts)

        // 同一节点只保留最新一条：服务端状态覆盖乐观记录
        q.put("n1", """{"stars":3}""", "server", 200L)
        assertEquals("""{"stars":3}""", q.get("n1").executeAsOne().state)
        assertEquals("server", q.get("n1").executeAsOne().source)
        assertEquals(1, q.all().executeAsList().size)

        q.remove("n1")
        assertNull(q.get("n1").executeAsOneOrNull())
    }

    @Test fun 按来源清理且按时间排序() = withDatabase { db ->
        val q = db.progressOverlayQueries
        q.put("n2", """{"stars":2}""", "optimistic", 300L)
        q.put("n1", """{"stars":1}""", "optimistic", 100L)
        q.put("n3", """{"stars":3}""", "server", 200L)

        assertEquals(listOf("n1", "n3", "n2"), q.all().executeAsList().map { it.nodeId })

        q.deleteBySource("optimistic")
        assertNull(q.get("n1").executeAsOneOrNull())
        assertNull(q.get("n2").executeAsOneOrNull())
        assertEquals(listOf("n3"), q.all().executeAsList().map { it.nodeId })
    }
}
