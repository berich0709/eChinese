package com.echinese.core.data.mock

import com.echinese.core.data.api.RedeemResult
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * W-08：旧容器删除后保留的 Mock（账号 / 设置 / 权益 / 配置 / 事件 / 示例卷）行为不变。
 * 新容器默认值（内存账号 / 设置）由 `RepositoriesV2` 自带，页面与引擎用的是同一套接口。
 */
class MockContainerTest {
    private val clock = FakeClock()

    @Test
    fun 游客会话可创建可退出() = runTest {
        val account = MockAccountRepository(clock)
        assertNull(account.session.value)
        val guest = account.startGuest()
        assertTrue(guest.guest)
        assertEquals(guest, account.session.value)
        account.signOut()
        assertNull(account.session.value)
    }

    @Test
    fun 登录与会话直接注入() = runTest {
        val account = MockAccountRepository(clock, Session("u-demo", displayName = "Rina", orgIds = listOf("org-jaya")))
        assertEquals("Rina", account.session.value?.displayName)
        assertFalse(account.session.value!!.guest)
    }

    @Test
    fun 设置默认当前课程且写回() = runTest {
        val settings = MockSettingsRepository()
        assertEquals("hsk2", settings.settings.value.currentCourseId)
        settings.update { it.copy(uiLang = "zh") }
        assertEquals("zh", settings.settings.value.uiLang)
        assertEquals("hsk2", settings.settings.value.currentCourseId)
    }

    @Test
    fun 兑换码成功与失败() = runTest {
        val entitlements = MockEntitlementRepository()
        assertIs<RedeemResult.Success>(entitlements.redeem("hsk4-mock-2026"))
        assertIs<RedeemResult.Failed>(entitlements.redeem("NOPE"))
        assertEquals(1, entitlements.entitlements.value.size)
        assertTrue(entitlements.offers(listOf("of-hsk2")).isNotEmpty())
    }

    @Test
    fun 演示权益可以整包注入() = runTest {
        val entitlements = MockEntitlementRepository()
        assertTrue(entitlements.entitlements.value.isEmpty())
        assertIs<RedeemResult.Failed>(entitlements.redeem("unknown"))
    }

    @Test
    fun 配置默认值与覆盖() = runTest {
        assertEquals(AppConfig(), MockConfigRepository().config.value)
        val custom = AppConfig(uiLangs = listOf("id", "th"))
        assertEquals(listOf("id", "th"), MockConfigRepository(custom).config.value.uiLangs)
    }

    @Test
    fun 事件出口按顺序记录事件() = runTest {
        val events = MockLearningRepository()
        val first = LearningEvent("ev-1", 1_000, "answer", EventContext("lesson", "ls-1"))
        val second = first.copy(id = "ev-2", atMs = 2_000)
        events.record(first)
        events.record(second)
        assertEquals(listOf("ev-1", "ev-2"), events.events.map { it.id })
    }

    @Test
    fun 示例卷可读且换成任意id() = runTest {
        val paper = samplePaper()
        assertEquals(SAMPLE_PAPER_ID, paper.id)
        assertEquals(3, paper.sections.size)
        assertEquals("custom-paper", samplePaper("custom-paper").id)
        // engine:exam 的夹具仍通过这层兼容壳取示例卷（W-06 迁移后删除）。
        assertEquals(paper.id, mockRepositories(clock).papers.paper(SAMPLE_PAPER_ID).id)
    }

    @Test
    fun 内核默认值与旧值一致() {
        assertEquals(UserSettings(currentCourseId = "hsk2"), MockSettingsRepository().settings.value)
        assertNotNull(MockConfigRepository().config.value)
    }
}
