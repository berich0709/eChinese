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
 * W-08：旧容器删除后，AppGraph 直接构造账号 / 设置 / 权益。
 * 这里锁住 Mock 与演示两套默认值（行为与删除前一致），以及新手引导依赖的学习记录判断。
 */
class AppGraphDefaultsTest {

    @Test
    fun `Mock 模式已登录原型用户`() {
        val graph = AppGraph(fakePlatform())

        assertEquals("Rina", graph.v2.account.session.value?.displayName)
        assertFalse(graph.v2.account.session.value!!.guest)
        assertEquals("hsk2", graph.v2.settings.settings.value.currentCourseId)
        assertTrue(graph.v2.entitlements.entitlements.value.isEmpty())
    }

    @Test
    fun `演示模式未登录且内容全开`() {
        val graph = AppGraph(fakePlatform(), mode = DataSourceMode.Demo)

        assertNull(graph.v2.account.session.value)
        assertEquals("HSK 1", graph.v2.account.goal.value?.targetLevel)
        assertEquals("hsk1", graph.v2.settings.settings.value.currentCourseId)
        assertEquals(listOf("dev-all"), graph.v2.entitlements.entitlements.value.map { it.id })
    }

    @Test
    fun `新用户没有学习记录`() = runTest {
        val graph = AppGraph(fakePlatform())

        assertNull(graph.v2.study.goal().value)
        assertFalse(graph.v2.study.hasAttempts().first())
    }
}
