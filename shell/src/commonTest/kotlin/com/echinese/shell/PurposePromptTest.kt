package com.echinese.shell

import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * D-1 老用户补问学习目的：登录后、目标里还没有目的、停在 Tab 根页且本机还没问过时才问一次；
 * 选过目的 / 已经问过（跳过也算）/ 未登录 / 在二级页都不打扰。
 */
class PurposePromptTest {
    private val goal = Goal(level = 3, dailyMinutes = 10)

    @Test
    fun 没选目的的老用户首次打开进学习目的页() {
        assertTrue(needsPurposePrompt(goal, sessionUserId = "u-1", top = null, asked = false))
    }

    @Test
    fun 已经问过或选过目的不再问() {
        assertFalse(needsPurposePrompt(goal, sessionUserId = "u-1", top = null, asked = true))
        assertFalse(
            needsPurposePrompt(
                goal.copy(purposes = listOf(Purpose.WORK)),
                sessionUserId = "u-1",
                top = null,
                asked = false,
            ),
            "选过目的（包括服务端新增、客户端不认识的值）不再问",
        )
        assertFalse(
            needsPurposePrompt(
                goal.copy(purposes = listOf("server_new")),
                sessionUserId = "u-1",
                top = null,
                asked = false,
            ),
        )
    }

    @Test
    fun 没登录没目标或不在根页时不打扰() {
        assertFalse(needsPurposePrompt(goal, sessionUserId = null, top = null, asked = false))
        assertFalse(needsPurposePrompt(null, sessionUserId = "u-1", top = null, asked = false))
        assertFalse(
            needsPurposePrompt(goal, sessionUserId = "u-1", top = Route.GoalRoute(), asked = false),
            "正在别的二级页（包括目标页本身）时不再压栈",
        )
    }
}
