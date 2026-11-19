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
}
