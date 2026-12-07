package com.echinese.core.data.account

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.createDatabase
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PersistentAccountRepositoryTest {
    @Test fun 重启后仍是登录状态退出后清除() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)
        val first = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope)
        assertNull(first.session.value)
        first.signIn(Session("u-demo", displayName = "Rina"))
        first.saveGoal(LearningGoal(targetLevel = "HSK 1"))

        val second = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope)
        assertEquals("u-demo", second.session.value?.userId)
        assertEquals("HSK 1", second.goal.value?.targetLevel)

        second.signOut()
        val third = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope)
        assertNull(third.session.value)
    }

    /** AU-4：目标键也按 owner 分开；换账号读新账号自己的目标，不串号。 */
    @Test fun 目标按账号分开() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)

        val repo = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope)
        repo.signIn(Session("u-a"))
        repo.saveGoal(LearningGoal(targetLevel = "HSK 1"))
        repo.signIn(Session("u-b"))
        repo.saveGoal(LearningGoal(targetLevel = "HSK 2"))

        // 重启：持久化会话是 B，目标是 B 自己的。
        val restarted = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope)
        assertEquals("u-b", restarted.session.value?.userId)
        assertEquals("HSK 2", restarted.goal.value?.targetLevel)
        assertNotNull(db.kvQueries.get("u/u-a/goal").executeAsOneOrNull())
        assertNotNull(db.kvQueries.get("u/u-b/goal").executeAsOneOrNull())

        // 切回 A：目标跟着 owner 切回 A 自己保存的值。
        restarted.signIn(Session("u-a"))
        assertEquals("HSK 1", restarted.goal.value?.targetLevel)
    }
}
