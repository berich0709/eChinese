package com.echinese.core.data.account

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.createDatabase
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.model.EJson
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.MemorySecureStore
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PersistentAccountRepositoryTest {
    @Test fun 重启后仍是登录状态退出后清除() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)
        val secureStore = MemorySecureStore()
        val first = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope, secureStore = secureStore)
        assertNull(first.session.value)
        first.signIn(Session("u-demo", displayName = "Rina", accessToken = "secret-bearer-token"))
        first.saveGoal(LearningGoal(targetLevel = "HSK 1"))

        val second = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope, secureStore = secureStore)
        assertEquals("u-demo", second.session.value?.userId)
        assertEquals("secret-bearer-token", second.session.value?.accessToken)
        assertEquals("HSK 1", second.goal.value?.targetLevel)

        second.signOut()
        val third = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope, secureStore = secureStore)
        assertNull(third.session.value)
    }

    /** REQ-001：会话凭证存入 SecureStore，kv 表里不存明文 token，signOut 同步清除。 */
    @Test fun 会话凭证只存SecureStore不落kv明文且退出同步清除() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)
        val secureStore = MemorySecureStore()
        val repo = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope, secureStore = secureStore)

        repo.signIn(Session("u-1", displayName = "Ana", accessToken = "top-secret-tok.sig", refreshToken = "ref-secret"))

        val rawKv = db.kvQueries.get("session").executeAsOneOrNull()
        assertNotNull(rawKv)
        assertFalse(rawKv.contains("top-secret-tok.sig"), "kv 不应含明文 accessToken")
        assertFalse(rawKv.contains("ref-secret"), "kv 不应含明文 refreshToken")
        val decoded = EJson.decodeFromString(Session.serializer(), rawKv)
        assertNull(decoded.accessToken)
        assertNull(decoded.refreshToken)
        assertEquals("top-secret-tok.sig", secureStore.get("session.access_token"))
        assertEquals("ref-secret", secureStore.get("session.refresh_token"))

        repo.signOut()
        assertNull(db.kvQueries.get("session").executeAsOneOrNull())
        assertNull(secureStore.get("session.access_token"))
        assertNull(secureStore.get("session.refresh_token"))
    }

    /** REQ-001：老版本 kv 表里残留明文 token 时自动迁移到 SecureStore 并擦除 kv 明文。 */
    @Test fun 读取老数据明文token自动迁移到SecureStore并擦除kv明文() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)
        val legacy = Session("u-legacy", displayName = "Budi", accessToken = "learn.session_token=old.sig")
        db.kvQueries.put("session", EJson.encodeToString(Session.serializer(), legacy))
        val secureStore = MemorySecureStore()

        val repo = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope, secureStore = secureStore)

        assertEquals("u-legacy", repo.session.value?.userId)
        assertEquals("learn.session_token=old.sig", repo.session.value?.accessToken)
        assertEquals("learn.session_token=old.sig", secureStore.get("session.access_token"))
        val scrubbed = db.kvQueries.get("session").executeAsOneOrNull()
        assertNotNull(scrubbed)
        assertFalse(scrubbed.contains("old.sig"), "迁移后 kv 明文应被擦除")
    }

    /** REQ-002：updateSession 只更新会话与 profile.name，绝不触发 onOwnerChanged 全库重载。 */
    @Test fun updateSession更新昵称与持久化且不触发onOwnerChanged() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)
        val secureStore = MemorySecureStore()
        var ownerChanges = 0
        val repo = PersistentAccountRepository(
            db = db,
            delegate = MockAccountRepository(FakeClock()),
            scope = backgroundScope,
            onOwnerChanged = { ownerChanges++ },
            secureStore = secureStore,
        )

        val initial = Session("u-1", displayName = "Old", accessToken = "tok.1")
        repo.signIn(initial)
        advanceUntilIdle()
        val afterSignIn = ownerChanges
        assertTrue(afterSignIn >= 1)

        repo.updateSession(initial.copy(displayName = "New Name", accessToken = "tok.2"))
        advanceUntilIdle()

        assertEquals(afterSignIn, ownerChanges, "updateSession 不得触发 onOwnerChanged")
        assertEquals("New Name", repo.session.value?.displayName)
        assertEquals("tok.2", secureStore.get("session.access_token"))
        assertEquals("New Name", db.kvQueries.get("u/u-1/profile.name").executeAsOneOrNull())

        val restarted = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope, secureStore = secureStore)
        assertEquals("New Name", restarted.session.value?.displayName)
        assertEquals("tok.2", restarted.session.value?.accessToken)
    }

    /** AU-4：目标键也按 owner 分开；换账号读新账号自己的目标，不串号。 */
    @Test fun 目标按账号分开() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)
        val secureStore = MemorySecureStore()

        val repo = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope, secureStore = secureStore)
        repo.signIn(Session("u-a"))
        repo.saveGoal(LearningGoal(targetLevel = "HSK 1"))
        repo.signIn(Session("u-b"))
        repo.saveGoal(LearningGoal(targetLevel = "HSK 2"))

        val restarted = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope, secureStore = secureStore)
        assertEquals("u-b", restarted.session.value?.userId)
        assertEquals("HSK 2", restarted.goal.value?.targetLevel)
        assertNotNull(db.kvQueries.get("u/u-a/goal").executeAsOneOrNull())
        assertNotNull(db.kvQueries.get("u/u-b/goal").executeAsOneOrNull())

        restarted.signIn(Session("u-a"))
        assertEquals("HSK 1", restarted.goal.value?.targetLevel)
    }

    @Test fun 游客先选目的并定级后登录自动承接目标与定级结果() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)
        val guestGoalJson = """{"level":3,"purposes":["work"],"dailyMinutes":15}"""
        val guestPlacementJson = """{"startLessonId":"L-3-01"}"""
        db.kvQueries.put("study.goal", guestGoalJson)
        db.kvQueries.put("study.placement", guestPlacementJson)

        val repo = PersistentAccountRepository(db, MockAccountRepository(FakeClock()), backgroundScope)
        repo.signIn(Session("u-fresh", displayName = "Ming"))
        assertEquals(guestGoalJson, db.kvQueries.get("u/u-fresh/study.goal").executeAsOneOrNull())
        assertEquals(guestPlacementJson, db.kvQueries.get("u/u-fresh/study.placement").executeAsOneOrNull())

        val existingGoalJson = """{"level":5,"purposes":["exam"],"dailyMinutes":20}"""
        db.kvQueries.put("u/u-old/study.goal", existingGoalJson)
        repo.signIn(Session("u-old", displayName = "Rina"))
        assertEquals(existingGoalJson, db.kvQueries.get("u/u-old/study.goal").executeAsOneOrNull())
    }

    @Test fun MockAuthApi修改昵称改密设备条款与手机OTP跨重启生效() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)
        val clock = FakeClock()

        val firstAuth = MockAuthApi(clock, db, initialConsentsAccepted = false)
        val created = firstAuth.signUpEmail("lin@example.com", "password123456", "Lin")
        val renamed = firstAuth.updateDisplayName(created, "Lin Updated")
        assertEquals("Lin Updated", renamed.displayName)

        // 修改密码 & 校验旧密码失败
        assertFailsWith<AuthException> {
            firstAuth.changePassword(renamed, "wrong-password", "newpassword1234")
        }.also { assertEquals(AuthError.WrongCurrentPassword, it.error) }
        firstAuth.changePassword(renamed, "password123456", "newpassword1234")

        // 设备列表 & 下线 & 登录记录 & 条款同意
        val devices = firstAuth.listSessions(renamed)
        assertEquals(1, devices.size, "改密后其他设备已下线，仅剩当前设备")
        assertTrue(devices.single().current)
        assertTrue(firstAuth.loginHistory(renamed).isNotEmpty())

        val beforeConsent = firstAuth.consents(renamed)
        assertFalse(beforeConsent.upToDate)
        val afterConsent = firstAuth.acceptConsents(renamed, beforeConsent.current, "zh")
        assertTrue(afterConsent.upToDate)

        // 重启后新密码、新昵称、已同意条款全部保留
        val secondAuth = MockAuthApi(clock, db, initialConsentsAccepted = false)
        val signedIn = secondAuth.signInEmail("lin@example.com", "newpassword1234")
        assertEquals("Lin Updated", signedIn.displayName)
        assertTrue(secondAuth.consents(signedIn).upToDate)

        // 手机号 OTP（REQ-005）
        assertTrue(secondAuth.loginOptions().phone)
        secondAuth.sendPhoneOtp("+628123456789")
        val badOtp = assertFailsWith<AuthException> {
            secondAuth.verifyPhoneOtp("+628123456789", "000000")
        }
        assertEquals("INVALID_OTP", badOtp.code)

        val phoneSession = secondAuth.verifyPhoneOtp("+628123456789", "123456")
        assertTrue(phoneSession.userId.startsWith("u-phone-"))
        assertNull(phoneSession.email)
        assertNotNull(phoneSession.accessToken)
    }
}
