package com.echinese.core.data.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 数据库样板测试：内存 SQLite 驱动建表后读写 kv 表。其他表的测试照这个写。 */
class KvTableTest {
    private fun db(): EchineseDb {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        return createDatabase(driver)
    }

    @Test fun 写入读取覆盖删除() {
        val q = db().kvQueries
        assertNull(q.get("ui_lang").executeAsOneOrNull())
        q.put("ui_lang", "id")
        assertEquals("id", q.get("ui_lang").executeAsOne())
        q.put("ui_lang", "zh")
        assertEquals("zh", q.get("ui_lang").executeAsOne())
        q.remove("ui_lang")
        assertNull(q.get("ui_lang").executeAsOneOrNull())
    }
}
