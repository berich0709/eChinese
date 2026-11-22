package com.echinese.feature.profile.me

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 「我的」演示专区：正式包不显示；数据操作成功 / 失败 / 取消的返回值。 */
class DemoSectionTest {
    @Test
    fun `demo 为 null 时不显示演示专区`() {
        assertFalse(demoSectionVisible(null))
        assertTrue(demoSectionVisible(FakeDemoTools()))
    }

    @Test
    fun `演示操作成功返回 true 失败返回 false`() = runTest {
        var ran = false
        assertTrue(runDemoAction { ran = true })
        assertTrue(ran)
        assertFalse(runDemoAction { error("boom") })
    }

    @Test
    fun `演示操作用户离开页面时照常抛出取消`() = runTest {
        assertFailsWith<CancellationException> {
            runDemoAction { throw CancellationException("cancelled") }
        }
    }
}
