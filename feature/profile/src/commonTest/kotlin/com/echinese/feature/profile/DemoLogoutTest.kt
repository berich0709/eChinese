package com.echinese.feature.profile

import com.echinese.core.data.api.DemoDataTools
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.account.Session
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A-06：演示账号退出的两个选项，以及其他账号保持直接退出。 */
class DemoLogoutTest {
    private fun account(session: Session?) = MockAccountRepository(FakeClock(), session)

    @Test
    fun 只有演示账号弹保存面板() {
        assertTrue(isDemoAccount(Session("u-demo")))
        assertFalse(isDemoAccount(Session("u-6281234567890")))
        assertFalse(isDemoAccount(Session("u-email-rina@example.com")))
        assertFalse(isDemoAccount(null))
    }

    @Test
    fun 保存进度退出时不清空学习记录() = runTest {
        val demo = RecordingDemoData()
        val account = account(Session("u-demo"))

        signOutDemo(demo, account, saveProgress = true)

        assertNull(account.session.value)
        assertFalse(demo.cleared)
    }

    @Test
    fun 不保存退出时清空学习记录并退出() = runTest {
        val demo = RecordingDemoData()
        val account = account(Session("u-demo"))

        signOutDemo(demo, account, saveProgress = false)

        assertNull(account.session.value)
        assertTrue(demo.cleared)
    }

    @Test
    fun 演示退出文案三语一致() {
        assertTrue(ProfileStrings.problems().isEmpty(), ProfileStrings.problems().toString())
        val keys = listOf(
            "profile.logout.demo.title",
            "profile.logout.demo.message",
            "profile.logout.demo.save",
            "profile.logout.demo.discard",
            "profile.logout.demo.cancel",
        )
        keys.forEach { key ->
            assertTrue(ProfileStrings.id.containsKey(key), "id 缺少 $key")
            assertTrue(ProfileStrings.en.containsKey(key), "en 缺少 $key")
            assertTrue(ProfileStrings.zh.containsKey(key), "zh 缺少 $key")
        }
    }

    private class RecordingDemoData : DemoDataTools {
        var cleared = false

        override suspend fun loadDemoHistory() = Unit

        override suspend fun clearAll() {
            cleared = true
        }
    }
}
