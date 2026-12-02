package com.echinese.feature.profile.me

import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.feature.profile.ProfileStrings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 设置页账号操作：注销成功 / 失败映射 / 计划删除日期文案。 */
class AccountSettingsLogicTest {
    private val events = mutableListOf<String>()
    private val session = Session("u-1", accessToken = "learn.session_token=a.b")

    @Test
    fun 注销成功先调后端再清本地会话() = runTest {
        val account = RecordingAccount(session, events)
        val auth = FakeAccountAuthApi(events, dueAt = "2027-01-15T00:00:00.000Z")

        val result = deleteAccountAndSignOut(auth, account, "current-password")

        assertIs<DeleteAccountResult.Done>(result)
        assertEquals("2027-01-15T00:00:00.000Z", result.dueAt)
        assertEquals("current-password", auth.deletedPassword)
        assertEquals(listOf("remoteDelete", "localSignOut"), events)
        assertNull(account.session.value)
    }

    @Test
    fun 密码为空不请求后端() = runTest {
        val account = RecordingAccount(session, events)
        val auth = FakeAccountAuthApi(events)

        val result = deleteAccountAndSignOut(auth, account, "")

        assertEquals(DeleteAccountResult.Failed(ERROR_PASSWORD_REQUIRED), result)
        assertNull(auth.deletedPassword)
        assertEquals(session, account.session.value)
    }

    @Test
    fun 当前密码错误保留本地会话并返回文案() = runTest {
        val account = RecordingAccount(session, events)
        val auth = FakeAccountAuthApi(events, deleteFailure = AuthException(AuthError.WrongCurrentPassword))

        val result = deleteAccountAndSignOut(auth, account, "wrong")

        assertEquals(DeleteAccountResult.Failed(ERROR_WRONG_PASSWORD), result)
        assertEquals(session, account.session.value)
        assertEquals(emptyList(), events)
    }

    @Test
    fun 每种AuthError都映射到三语文案键() {
        AuthError.entries.forEach { error ->
            val key = authErrorKey(error)
            listOf(SettingsStrings.id, SettingsStrings.en, SettingsStrings.zh).forEach { table ->
                assertTrue(table.containsKey(key), "缺少 $key（${error.name}）")
            }
        }
    }

    @Test
    fun 注销成功提示带计划删除日期() {
        val strings = Strings(Langs.ID, listOf(SettingsStrings, ProfileStrings, DesignStrings))

        val text = deleteDoneText(strings, "2027-01-15T00:00:00.000Z")

        assertEquals(strings.format("profile.settings.account.delete_done_date", strings.formatDate(TEST_DUE_MS)), text)
        assertTrue(text.contains("2027"))
    }

    @Test
    fun 删除日期解析失败用不带日期的文案() {
        val strings = Strings(Langs.ID, listOf(SettingsStrings, ProfileStrings, DesignStrings))

        assertEquals(strings["profile.settings.account.delete_done"], deleteDoneText(strings, null))
        assertEquals(strings["profile.settings.account.delete_done"], deleteDoneText(strings, "not-a-date"))
    }

    @Test
    fun 设置页文案三语完整() {
        assertTrue(SettingsStrings.problems().isEmpty(), SettingsStrings.problems().toString())
        assertTrue(ProfileStrings.problems().isEmpty(), ProfileStrings.problems().toString())
    }

    private companion object {
        /** 2027-01-15 00:00:00 UTC 的毫秒值（测试不依赖设备时区；formatDate 自己会换算）。 */
        const val TEST_DUE_MS = 1_800_000_000_000L
    }
}
