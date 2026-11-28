package com.echinese.feature.profile.me

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.DemoDataTools
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import com.echinese.feature.profile.DEMO_USER_ID
import com.echinese.feature.profile.signOutAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Z-15：「我的」页退出登录的入口可见性、面板类型与两条退出链路。 */
class MeLogoutTest {
    @Test
    fun 没有会话时不显示退出入口() {
        assertNull(logoutSheet(null))
    }

    @Test
    fun 演示账号显示保存进度面板() {
        assertEquals(LogoutSheet.Demo, logoutSheet(Session(DEMO_USER_ID)))
    }

    @Test
    fun 其他账号显示确认面板() {
        assertEquals(LogoutSheet.Confirm, logoutSheet(Session("u-6281234567890")))
        assertEquals(LogoutSheet.Confirm, logoutSheet(Session("u-email-rina@example.com")))
        // 游客会话也算有会话：仍然显示入口（只是页面头部同时有「登录」）。
        assertEquals(LogoutSheet.Confirm, logoutSheet(Session("u-guest", guest = true)))
    }

    @Test
    fun 演示账号保存进度时只退出登录() = runTest {
        val events = mutableListOf<String>()
        val account = RecordingAccount(Session(DEMO_USER_ID), events)

        signOutAccount(RecordingDemo(events), account, saveProgress = true)

        assertEquals(listOf("signOut"), events)
        assertNull(account.session.value)
    }

    @Test
    fun 演示账号不保存进度时先清空再退出() = runTest {
        val events = mutableListOf<String>()
        val account = RecordingAccount(Session(DEMO_USER_ID), events)

        signOutAccount(RecordingDemo(events), account, saveProgress = false)

        assertEquals(listOf("clearAll", "signOut"), events)
        assertNull(account.session.value)
    }

    @Test
    fun 普通账号直接退出登录() = runTest {
        val events = mutableListOf<String>()
        val account = RecordingAccount(Session("u-6281234567890"), events)

        signOutAccount(RecordingDemo(events), account, saveProgress = false)

        assertEquals(listOf("signOut"), events)
        assertNull(account.session.value)
    }
}

/** 记录退出顺序的假账号：只实现测试用到的 session / signOut。 */
private class RecordingAccount(initial: Session?, private val events: MutableList<String>) : AccountRepository {
    override val session = MutableStateFlow<Session?>(initial)
    override val goal = MutableStateFlow<LearningGoal?>(null)

    override suspend fun startGuest(): Session = error("unused")
    override suspend fun signIn(session: Session) = error("unused")
    override suspend fun saveGoal(goal: LearningGoal) = error("unused")

    override suspend fun signOut() {
        events += "signOut"
        session.value = null
    }
}

/** 记录清空学习记录顺序的假演示工具。 */
private class RecordingDemo(private val events: MutableList<String>) : DemoDataTools {
    override suspend fun loadDemoHistory() = error("unused")

    override suspend fun clearAll() {
        events += "clearAll"
    }
}
