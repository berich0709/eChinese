package com.echinese.shell

import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * W-08 / AU-2：AppGraph 直接构造账号 / 设置 / 权益。
 * 登录接入后所有模式都从未登录开始（2026-12-02 产品负责人），这里锁住该默认值。
 */
class AppGraphDefaultsTest {

    @Test
    fun `Mock 模式启动未登录`() {
        val graph = AppGraph(fakePlatform())

        assertNull(graph.repos.account.session.value)
        assertEquals("hsk2", graph.repos.settings.settings.value.currentCourseId)
        assertTrue(graph.repos.entitlements.entitlements.value.isEmpty())
    }

    @Test
    fun `演示模式启动也未登录且内容全开`() {
        val graph = AppGraph(fakePlatform(), mode = DataSourceMode.Demo)

        assertNull(graph.repos.account.session.value)
        assertNull(graph.repos.demo, "Z-3：演示模式不再内置演示数据工具")
        assertEquals("HSK 1", graph.repos.account.goal.value?.targetLevel)
        assertEquals("hsk1", graph.repos.settings.settings.value.currentCourseId)
        assertEquals(listOf("dev-all"), graph.repos.entitlements.entitlements.value.map { it.id })
    }

    @Test
    fun `新用户没有学习记录`() = runTest {
        val graph = AppGraph(fakePlatform())

        assertNull(graph.repos.study.goal().value)
        assertFalse(graph.repos.study.hasAttempts().first())
    }
}
