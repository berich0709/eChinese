package com.echinese.core.data.settings

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.createDatabase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AU-4：onboarding/done 落库；退出登录清除后「重启」仍是未完成，App 下次启动还会进欢迎页。 */
class DbOnboardingStoreTest {
    @Test
    fun 完成与清除都持久化() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)

        val store = DbOnboardingStore(db)
        assertFalse(store.done.value)
        store.complete()
        assertTrue(store.done.value)
        assertTrue(DbOnboardingStore(db).done.value, "重启后仍是已完成")

        store.reset()
        assertFalse(store.done.value)
        assertNull(db.kvQueries.get("onboarding/done").executeAsOneOrNull())
        assertFalse(DbOnboardingStore(db).done.value, "退出后重启回到欢迎页")
    }
}
