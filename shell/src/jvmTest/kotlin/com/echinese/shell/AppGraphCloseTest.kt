package com.echinese.shell

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P0-1 / ②：close() 取消应用级作用域并关闭 SqlDriver；重复调用无副作用。 */
class AppGraphCloseTest {

    @Test
    fun `P0-1 close 取消应用作用域并关闭数据库驱动`() = runTest {
        val driver = RecordingDriver(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY))
        EchineseDb.Schema.create(driver)
        val graph = AppGraph(fakePlatform(), driver = driver, scope = backgroundScope)
        assertTrue(backgroundScope.isActive)
        assertFalse(driver.closed)

        graph.close()

        assertFalse(backgroundScope.isActive, "close 后应用级作用域已取消")
        assertTrue(driver.closed, "close 后 SqlDriver 已关闭")
        graph.close()
    }
}

/** 包一层只为了观察 close() 有没有被调用；其余方法全部委托给 JDBC 驱动。 */
private class RecordingDriver(private val delegate: SqlDriver) : SqlDriver by delegate {
    var closed = false

    override fun close() {
        closed = true
        delegate.close()
    }
}
