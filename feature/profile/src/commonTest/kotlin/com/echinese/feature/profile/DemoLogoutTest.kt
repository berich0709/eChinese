package com.echinese.feature.profile

import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockCourseRepository
import com.echinese.core.data.mock.MockLocalProgress
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.account.Session
import com.echinese.core.model.content.NodeState
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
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
    fun 保存进度退出时进度仍然存在() = runTest {
        val courses = MockCourseRepository(demo = true)
        val progress = MockLocalProgress(courses)
        val account = account(Session("u-demo"))
        progress.startFrom("hsk1", "u1l1")

        signOutDemo(progress, account, saveProgress = true)

        assertNull(account.session.value)
        assertTrue(progress.hasProgress.value)
        assertEquals(NodeState.Available, courses.tree("hsk1").first().stateOf("u1l1"))
    }

    @Test
    fun 不保存退出时清空进度并回到初始状态() = runTest {
        val courses = MockCourseRepository(demo = true)
        val progress = MockLocalProgress(courses)
        val account = account(Session("u-demo"))
        progress.startFrom("hsk1", "u1l1")

        signOutDemo(progress, account, saveProgress = false)

        assertNull(account.session.value)
        assertFalse(progress.hasProgress.value)
        assertEquals(NodeState.Available, courses.tree("hsk1").first().stateOf("u1l1"))
        assertEquals(
            NodeState.Locked(com.echinese.core.model.content.LockReason.Prerequisite),
            courses.tree("hsk1").first().stateOf("u1l2"),
        )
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
}
