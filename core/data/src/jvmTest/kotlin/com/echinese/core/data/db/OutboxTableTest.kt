package com.echinese.core.data.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** outbox：增删改查、按 nextAt 取到期任务、attempts 自增与失败后重新排期。 */
class OutboxTableTest {
    @Test fun 增删改查() = withDatabase { db ->
        val q = db.outboxQueries
        assertNull(q.get("o1").executeAsOneOrNull())

        q.put("o1", "recording", """{"itemId":"item-1"}""", "file:///a.m4a", 0L, 100L)
        val row = q.get("o1").executeAsOne()
        assertEquals("recording", row.kind)
        assertEquals("""{"itemId":"item-1"}""", row.payloadJson)
        assertEquals("file:///a.m4a", row.fileRef)
        assertEquals(0L, row.attempts)
        assertEquals(100L, row.nextAt)

        // 没有附件的请求 fileRef 为空
        q.put("o2", "redeem", """{"code":"ABC"}""", null, 0L, 200L)
        assertNull(q.get("o2").executeAsOne().fileRef)

        q.put("o1", "recording", """{"itemId":"item-1"}""", "file:///b.m4a", 2L, 300L)
        assertEquals("file:///b.m4a", q.get("o1").executeAsOne().fileRef)
        assertEquals(2L, q.get("o1").executeAsOne().attempts)

        q.remove("o1")
        assertNull(q.get("o1").executeAsOneOrNull())
    }

    @Test fun 到期任务取数重试与重新排期() = withDatabase { db ->
        val q = db.outboxQueries
        q.put("later", "recording", "{}", null, 0L, 500L)
        q.put("due-early", "redeem", "{}", null, 0L, 50L)
        q.put("due-exact", "assignment", "{}", null, 0L, 100L)

        // nextAt <= now 都算到期，按 nextAt 从早到晚
        assertEquals(listOf("due-early", "due-exact"), q.due(100L, 10L).executeAsList().map { it.id })
        assertEquals(listOf("due-early"), q.due(100L, 1L).executeAsList().map { it.id })
        assertEquals(emptyList(), q.due(49L, 10L).executeAsList())

        q.bumpAttempts("due-exact")
        q.bumpAttempts("due-exact")
        assertEquals(2L, q.get("due-exact").executeAsOne().attempts)
        assertEquals(0L, q.get("due-early").executeAsOne().attempts)

        q.reschedule(nextAt = 900L, id = "due-exact")
        assertEquals(900L, q.get("due-exact").executeAsOne().nextAt)
        assertEquals(listOf("due-early"), q.due(100L, 10L).executeAsList().map { it.id })
    }
}
