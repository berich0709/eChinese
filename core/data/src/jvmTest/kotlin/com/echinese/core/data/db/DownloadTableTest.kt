package com.echinese.core.data.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** download：增删改查、列表排序、断点续传进度与暂停/固定状态更新。 */
class DownloadTableTest {
    @Test fun 增删改查() = withDatabase { db ->
        val q = db.downloadQueries
        assertNull(q.get("hsk1").executeAsOneOrNull())

        q.put("hsk1", "Queued", 0L, 100L, 2L, 0L, 1_000L, 1L, "course.title")
        val row = q.get("hsk1").executeAsOne()
        assertEquals("Queued", row.state)
        assertEquals(0L, row.bytesDone)
        assertEquals(100L, row.bytesTotal)
        assertEquals(2L, row.priority)
        assertEquals(0L, row.pinned)
        assertEquals(1_000L, row.updatedAt)

        q.put("hsk1", "Done", 100L, 100L, 2L, 1L, 2_000L, 1L, "course.title")
        assertEquals("Done", q.get("hsk1").executeAsOne().state)
        assertEquals(100L, q.get("hsk1").executeAsOne().bytesDone)
        assertEquals(1L, q.get("hsk1").executeAsOne().pinned)

        q.remove("hsk1")
        assertNull(q.get("hsk1").executeAsOneOrNull())
    }

    @Test fun 列表按优先级和更新时间排序() = withDatabase { db ->
        val q = db.downloadQueries
        q.put("p2-later", "Queued", 0L, 100L, 2L, 0L, 3_000L, 1L, "course.title")
        q.put("p0", "Queued", 0L, 100L, 0L, 0L, 4_000L, 1L, "course.title")
        q.put("p2-earlier", "Queued", 0L, 100L, 2L, 0L, 1_000L, 1L, "course.title")

        assertEquals(listOf("p0", "p2-earlier", "p2-later"), q.all().executeAsList().map { it.courseId })
    }

    @Test fun 更新进度状态与固定标记() = withDatabase { db ->
        val q = db.downloadQueries
        q.put("hsk1", "Queued", 0L, 100L, 1L, 0L, 1_000L, 1L, "course.title")

        q.updateProgress(
            bytesDone = 40L,
            bytesTotal = 100L,
            state = "Running",
            updatedAt = 2_000L,
            courseId = "hsk1",
        )
        val running = q.get("hsk1").executeAsOne()
        assertEquals(40L, running.bytesDone)
        assertEquals(100L, running.bytesTotal)
        assertEquals("Running", running.state)
        assertEquals(2_000L, running.updatedAt)

        q.setState(state = "Paused", updatedAt = 3_000L, courseId = "hsk1")
        assertEquals("Paused", q.get("hsk1").executeAsOne().state)
        assertEquals(3_000L, q.get("hsk1").executeAsOne().updatedAt)

        q.setPinned(pinned = 1L, updatedAt = 4_000L, courseId = "hsk1")
        assertEquals(1L, q.get("hsk1").executeAsOne().pinned)
        assertEquals(4_000L, q.get("hsk1").executeAsOne().updatedAt)
    }
}
