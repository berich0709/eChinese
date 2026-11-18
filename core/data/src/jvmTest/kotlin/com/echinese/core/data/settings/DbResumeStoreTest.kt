package com.echinese.core.data.settings

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.createDatabase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DbResumeStoreTest {
    @Test fun 保存读取清除() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val store = DbResumeStore(createDatabase(driver))
        assertNull(store.load("ls-1"))
        store.save("ls-1", 5, """{"correct":3}""")
        assertEquals(5, store.load("ls-1")?.stepIndex)
        assertEquals("""{"correct":3}""", store.load("ls-1")?.statsJson)
        store.clear("ls-1")
        assertNull(store.load("ls-1"))
    }
}
