package com.echinese.shell

import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * W-08 / AU-2：AppGraph 直接构造账号 / 设置 / 权益。
 * 登录接入后所有模式都从未登录开始（2026-12-02 产品负责人），这里锁住该默认值。
 */
class AppGraphDefaultsTest {

    @Test
    fun `Mock 模式启动未登录`() = withGraph(AppGraph(fakePlatform())) { graph ->

        assertNull(graph.repos.account.session.value)
        assertEquals("hsk2", graph.repos.settings.settings.value.currentCourseId)
        assertTrue(graph.repos.entitlements.entitlements.value.isEmpty())
    }

    @Test
    fun `演示模式启动也未登录且内容全开`() = withGraph(AppGraph(fakePlatform(), mode = DataSourceMode.Demo)) { graph ->

        assertNull(graph.repos.account.session.value)
        assertNull(graph.repos.demo, "Z-3：演示模式不再内置演示数据工具")
        assertEquals("HSK 1", graph.repos.account.goal.value?.targetLevel)
        assertEquals("hsk1", graph.repos.settings.settings.value.currentCourseId)
        assertEquals(listOf("dev-all"), graph.repos.entitlements.entitlements.value.map { it.id })
    }

    @Test
    fun `P0-2 Real 模式不发放 dev-all 权益也不注入演示目标`() =
        withGraph(AppGraph(fakePlatform(), mode = DataSourceMode.Real)) { graph ->
            assertNull(graph.repos.account.session.value)
            // Demo 分支注入的是 HSK 1 演示目标；Real 不执行该分支（账号仓库自身的默认目标不受影响）。
            assertNotEquals("HSK 1", graph.repos.account.goal.value?.targetLevel, "Real 模式不注入演示考试目标")
            assertTrue(graph.repos.entitlements.entitlements.value.isEmpty(), "Real 模式不发放演示权益")
            assertEquals("hsk2", graph.repos.settings.settings.value.currentCourseId)
        }

    @Test
    fun `新用户没有学习记录`() = runTest {
        withGraph(AppGraph(fakePlatform())) { graph ->

            assertNull(graph.repos.study.goal().value)
            assertFalse(graph.repos.study.hasAttempts().first())
        }
    }

    @Test
    fun `课时断点仓库与 reposresume 是同一实例`() {
        withGraph(AppGraph(fakePlatform())) { graph ->

            // LessonEntry 注入的 graph.resume 与课时详情页读取的 repos.resume 必须共用一个断点库。
            assertSame(graph.resume, graph.repos.resume)
        }
    }
}
