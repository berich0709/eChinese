package com.echinese.feature.account.demo

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A-06：登录后自动进入快速测试的触发条件与「同一次登录只一次」。 */
class QuickCheckLoginGateTest {
    @Test
    fun 没有进度时登录后触发一次() {
        val gate = QuickCheckLoginGate()

        assertTrue(gate.shouldOpen("u-demo", hasProgress = false))
        assertFalse(gate.shouldOpen("u-demo", hasProgress = false))
        assertFalse(gate.shouldOpen("u-demo", hasProgress = false))
    }

    @Test
    fun 有保存进度时不触发() {
        val gate = QuickCheckLoginGate()

        assertFalse(gate.shouldOpen("u-demo", hasProgress = true))
        assertFalse(gate.shouldOpen("u-demo", hasProgress = false))
    }

    @Test
    fun 启动时已登录不算一次登录() {
        val gate = QuickCheckLoginGate(initialUserId = "u-demo")

        assertFalse(gate.shouldOpen("u-demo", hasProgress = false))
    }

    @Test
    fun 退出后再次登录可以重新触发() {
        val gate = QuickCheckLoginGate()

        assertTrue(gate.shouldOpen("u-demo", hasProgress = false))
        assertFalse(gate.shouldOpen("u-demo", hasProgress = false))
        assertFalse(gate.shouldOpen(null, hasProgress = false))
        assertTrue(gate.shouldOpen("u-demo", hasProgress = false))
    }

    @Test
    fun 换了账号但没有经过空会话不触发() {
        val gate = QuickCheckLoginGate()

        assertTrue(gate.shouldOpen("u-demo", hasProgress = false))
        assertFalse(gate.shouldOpen("u-email", hasProgress = false))
    }
}
