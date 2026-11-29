package com.echinese.feature.account.onboard

import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** RV-01：问卷规则（最多 3 项、第一项为主、老用户不强制）与 Purpose.primary。 */
class PurposeLogicTest {
    @Test
    fun 主目的取第一个认识的目的() {
        assertEquals(Purpose.EXAM, Purpose.primary(emptyList()))
        assertEquals(Purpose.WORK, Purpose.primary(listOf(Purpose.WORK)))
        assertEquals(Purpose.WORK, Purpose.primary(listOf(Purpose.WORK, Purpose.HERITAGE)))
        assertEquals(Purpose.HERITAGE, Purpose.primary(listOf("server_new", Purpose.HERITAGE)))
        assertEquals(Purpose.WORK, Purpose.primary(listOf("server_new", Purpose.WORK)))
    }

    @Test
    fun 问卷最多选三项第四项只提示不改变选择() {
        val state = PurposeUiState(selected = listOf("a", "b", "c"))
        val next = state.toggle("d")

        assertEquals(listOf("a", "b", "c"), next.selected)
        assertTrue(next.limitHit)
        assertTrue(next.atLimit)
    }

    @Test
    fun 再点已选项取消并重置上限提示() {
        val state = PurposeUiState(selected = listOf(Purpose.EXAM, Purpose.WORK), limitHit = true)
        val next = state.toggle(Purpose.EXAM)

        assertEquals(listOf(Purpose.WORK), next.selected)
        assertFalse(next.limitHit)
        assertEquals(1, next.orderOf(Purpose.WORK))
        assertEquals(0, next.orderOf(Purpose.EXAM))
    }

    @Test
    fun 选择顺序就是主目的顺序() {
        var state = PurposeUiState()
        state = state.toggle(Purpose.WORK)
        state = state.toggle(Purpose.EXAM)

        assertEquals(listOf(Purpose.WORK, Purpose.EXAM), state.selected)
        assertEquals(1, state.orderOf(Purpose.WORK))
        assertEquals(2, state.orderOf(Purpose.EXAM))
        assertTrue(state.canContinue)
    }

    @Test
    fun 没有目的时不能继续() {
        assertFalse(PurposeUiState().canContinue)
        assertTrue(PurposeUiState(selected = listOf(Purpose.EXAM)).canContinue)
    }

    @Test
    fun 已有目标的目的初始化草稿并保持主目的顺序() {
        val goal = Goal(
            level = 3,
            purposes = listOf(Purpose.WORK, "server_new", Purpose.EXAM),
        )
        val state = purposeUiState(goal)

        assertEquals(listOf(Purpose.WORK, Purpose.EXAM), state.selected)
        assertEquals(1, state.orderOf(Purpose.WORK))
    }

    @Test
    fun 新用户先进问卷老用户直接进目标页() {
        assertEquals(OnboardStep.Purpose, initialOnboardStep(null))
        assertEquals(OnboardStep.Purpose, initialOnboardStep(Goal(level = 3)))
        assertEquals(OnboardStep.Goal, initialOnboardStep(Goal(level = 3, purposes = listOf(Purpose.WORK))))
        // 服务端新增、客户端不认识的值也算已选过，不强制补问卷。
        assertEquals(OnboardStep.Goal, initialOnboardStep(Goal(level = 3, purposes = listOf("server_new"))))
    }
}
