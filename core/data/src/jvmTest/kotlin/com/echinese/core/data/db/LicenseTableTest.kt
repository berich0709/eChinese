package com.echinese.core.data.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** license：按 scope 读写、替换、删除，以及按到期时间列出全部离线许可。 */
class LicenseTableTest {
    @Test fun 增删改查() = withDatabase { db ->
        val q = db.licenseQueries
        assertNull(q.get("course:hsk1").executeAsOneOrNull())

        q.put("course:hsk1", """{"courseId":"hsk1"}""", "sig-1", 10_000L)
        val row = q.get("course:hsk1").executeAsOne()
        assertEquals("""{"courseId":"hsk1"}""", row.payload)
        assertEquals("sig-1", row.signature)
        assertEquals(10_000L, row.expiresAt)

        q.put("course:hsk1", """{"courseId":"hsk1","level":2}""", "sig-2", 20_000L)
        assertEquals("sig-2", q.get("course:hsk1").executeAsOne().signature)
        assertEquals(20_000L, q.get("course:hsk1").executeAsOne().expiresAt)

        q.remove("course:hsk1")
        assertNull(q.get("course:hsk1").executeAsOneOrNull())
    }

    @Test fun 全部许可按到期时间排序() = withDatabase { db ->
        val q = db.licenseQueries
        q.put("course:hsk2", "{}", "sig-2", 30_000L)
        q.put("course:hsk1", "{}", "sig-1", 10_000L)
        q.put("exam:mock", "{}", "sig-3", 20_000L)

        assertEquals(
            listOf("course:hsk1", "exam:mock", "course:hsk2"),
            q.all().executeAsList().map { it.scope },
        )
    }
}
