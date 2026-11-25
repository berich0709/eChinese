package com.echinese.feature.account.onboarding

import com.echinese.core.model.route.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** O-01：登录后自动进入目标页（目标页自己串起快速测试卷），每次登录只一次。 */
class OnboardingGateTest {
    @Test
    fun 登录且没有进度时打开目标页() {
        val gate = OnboardingGate()

        assertNull(gate.next(null, hasProgress = false, top = null))
        assertEquals(OnboardingStep.Goal, gate.next("u-demo", hasProgress = false, top = null))
        assertNull(gate.next("u-demo", hasProgress = false, top = Route.GoalRoute(onboarding = true)))
        assertNull(gate.next("u-demo", hasProgress = false, top = null))
    }

    @Test
    fun 有本机进度时直接进学习页() {
        val gate = OnboardingGate()

        assertNull(gate.next("u-demo", hasProgress = true, top = null))
        assertNull(gate.next("u-demo", hasProgress = false, top = null))
    }

    @Test
    fun 启动时已登录但没有进度仍从目标继续() {
        val gate = OnboardingGate(initialUserId = "u-demo")

        assertEquals(OnboardingStep.Goal, gate.next("u-demo", hasProgress = false, top = null))
    }

    @Test
    fun 退出登录后重新登录会重新走目标() {
        val gate = OnboardingGate()

        assertEquals(OnboardingStep.Goal, gate.next("u-demo", hasProgress = false, top = null))
        assertNull(gate.next(null, hasProgress = false, top = null))

        assertEquals(OnboardingStep.Goal, gate.next("u-demo", hasProgress = false, top = null))
    }

    @Test
    fun 关掉目标页后不会在同一次登录里反复弹() {
        val gate = OnboardingGate()

        assertEquals(OnboardingStep.Goal, gate.next("u-demo", hasProgress = false, top = null))
        assertNull(gate.next("u-demo", hasProgress = false, top = null))
        assertNull(gate.next("u-demo", hasProgress = false, top = null))
    }

    @Test
    fun 用户停在其他二级页时不打扰() {
        val gate = OnboardingGate()

        val lesson = Route.LessonRoute("hsk1", "u1l1", "ls-u1l1")
        assertNull(gate.next("u-demo", hasProgress = false, top = lesson))
        assertEquals(OnboardingStep.Goal, gate.next("u-demo", hasProgress = false, top = null))
    }

    @Test
    fun 停在已删除的快速测试页时改为去目标页() {
        val gate = OnboardingGate()

        assertEquals(OnboardingStep.Goal, gate.next("u-demo", hasProgress = false, top = Route.QuickCheckRoute()))
        assertNull(gate.next("u-demo", hasProgress = false, top = null))
    }
}
