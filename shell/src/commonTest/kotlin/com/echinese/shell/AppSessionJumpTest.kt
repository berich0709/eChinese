package com.echinese.shell

import com.echinese.core.model.account.Session
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P1-14：登录后切学习 Tab 只在「无 / 游客 → 已登录」时发生，首次组合与账号切换不跳。 */
class AppSessionJumpTest {

    @Test
    fun `P1-14 只有从未登录变为已登录才跳学习 Tab`() {
        assertTrue(shouldJumpToLearnTab(wasSignedIn = false, nowSignedIn = true))
        assertFalse(shouldJumpToLearnTab(wasSignedIn = false, nowSignedIn = false))
        assertFalse(shouldJumpToLearnTab(wasSignedIn = true, nowSignedIn = true), "首次组合 / 账号切换不跳")
        assertFalse(shouldJumpToLearnTab(wasSignedIn = true, nowSignedIn = false))
    }

    @Test
    fun `P1-14 游客会话不算已登录`() {
        assertFalse(isSignedIn(null))
        assertFalse(isSignedIn(Session("guest-1", guest = true)))
        assertTrue(isSignedIn(Session("u-1")))
    }
}
