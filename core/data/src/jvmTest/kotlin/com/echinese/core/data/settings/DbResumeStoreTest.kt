package com.echinese.core.data.settings

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.createDatabase
import com.echinese.core.model.account.LocalOwner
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

    @Test fun 断点按账号分开() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)
        var owner = "u-a"
        val store = DbResumeStore(db, owner = { owner })

        store.save("ls-1", 3, """{"answered":4}""")
        owner = "u-b"
        assertNull(store.load("ls-1"), "B 看不到 A 的断点")
        store.save("ls-1", 7, """{"answered":9}""")

        owner = "u-a"
        assertEquals(3, store.load("ls-1")?.stepIndex, "切回 A 断点还在")
        owner = LocalOwner.GUEST
        assertNull(store.load("ls-1"), "游客与账号的断点互相隔离")
    }
}
