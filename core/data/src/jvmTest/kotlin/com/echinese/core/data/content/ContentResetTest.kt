package com.echinese.core.data.content

import com.echinese.core.data.db.withDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** 演示内容整包版本变化才清空内容缓存；学习进度不受影响。 */
class ContentResetTest {
    @Test
    fun 版本不变不清空_版本变了只清内容缓存() {
        withDatabase { db ->
        db.contentBlobQueries.put("ls-1", "lesson", 1, "{}", "h", 0, 0)
        db.kvQueries.put("progress/start", "u1l1")

        resetContentCacheIfChanged(db, 7)
        assertEquals(0, db.contentBlobQueries.byKind("lesson").executeAsList().size, "第一次启动没有记录，按变化处理")

        db.contentBlobQueries.put("ls-1", "lesson", 1, "{}", "h", 0, 0)
        resetContentCacheIfChanged(db, 7)
        assertEquals(1, db.contentBlobQueries.byKind("lesson").executeAsList().size, "版本相同不清空")

        resetContentCacheIfChanged(db, 8)
        assertEquals(0, db.contentBlobQueries.byKind("lesson").executeAsList().size, "版本变了清空")
        assertNotNull(db.kvQueries.get("progress/start").executeAsOneOrNull(), "学习进度不受影响")
        }
    }
}
