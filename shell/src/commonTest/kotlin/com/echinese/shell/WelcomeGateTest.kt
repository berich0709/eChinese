package com.echinese.shell

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AU-4：欢迎页门的纯判断 —— 退出登录清掉 onboarding/done 后，App 回到欢迎页。 */
class WelcomeGateTest {
    @Test
    fun 退出登录清掉引导标记后显示欢迎页() {
        assertTrue(showWelcomeGate(welcomeEnabled = true, hasWelcomeScreen = true, onboardingDone = false))
        assertFalse(
            showWelcomeGate(welcomeEnabled = true, hasWelcomeScreen = true, onboardingDone = true),
            "已经离开过引导就不再显示欢迎页",
        )
        assertFalse(
            showWelcomeGate(welcomeEnabled = false, hasWelcomeScreen = true, onboardingDone = false),
            "Mock 模式（单测 / 截图）直接进 Tab",
        )
        assertFalse(
            showWelcomeGate(welcomeEnabled = true, hasWelcomeScreen = false, onboardingDone = false),
            "没有注册欢迎页时退回 Tab",
        )
    }
}
