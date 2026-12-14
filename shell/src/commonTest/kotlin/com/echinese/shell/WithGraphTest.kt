package com.echinese.shell

import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** FX-3：测试用完的 AppGraph 必须关闭，避免 appScope 的后台协程跨测试累积。 */
class WithGraphTest {

    @Test
    fun `FX-3 withGraph 正常结束时关闭 AppGraph`() = runTest {
        assertTrue(backgroundScope.isActive)
        withGraph(AppGraph(fakePlatform(), scope = backgroundScope)) { graph ->
            assertTrue(graph.appScope.isActive, "测试体内 AppGraph 仍然可用")
        }
        assertFalse(backgroundScope.isActive, "withGraph 结束时取消 appScope")
    }

    @Test
    fun `FX-3 withGraph 抛异常时也关闭 AppGraph`() = runTest {
        assertFailsWith<IllegalStateException> {
            withGraph(AppGraph(fakePlatform(), scope = backgroundScope)) {
                error("测试体失败")
            }
        }
        assertFalse(backgroundScope.isActive, "测试体失败时也必须取消 appScope")
    }
}
