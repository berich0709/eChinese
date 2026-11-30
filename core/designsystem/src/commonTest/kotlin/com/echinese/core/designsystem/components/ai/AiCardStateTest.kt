package com.echinese.core.designsystem.components.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiCardStateTest {
    @Test
    fun 入口状态只有入口可点() {
        val clickables = aiCardClickables(AiCardState.Entry("生成本课小结"), closeProvided = false)
        assertTrue(clickables.entry)
        assertEquals(emptyList(), clickables.actionIds)
        assertFalse(clickables.feedback)
        assertFalse(clickables.close)
    }

    @Test
    fun 生成中没有任何操作() {
        val clickables = aiCardClickables(AiCardState.Loading, closeProvided = false)
        assertFalse(clickables.entry)
        assertEquals(emptyList(), clickables.actionIds)
        assertFalse(clickables.feedback)
        assertFalse(clickables.close)
    }

    @Test
    fun 结果状态的动作按原顺序暴露且可反馈() {
        val state = AiCardState.Result(
            text = "「辣」的声调错了 2 次。",
            actions = listOf("notebook" to "查看生词本", "example" to "再来一句"),
        )
        val clickables = aiCardClickables(state, closeProvided = false)
        assertFalse(clickables.entry)
        assertEquals(listOf("notebook", "example"), clickables.actionIds)
        assertTrue(clickables.feedback)
        assertFalse(clickables.close)
    }

    @Test
    fun 结果状态没有动作时仍然可以反馈() {
        val clickables = aiCardClickables(AiCardState.Result("AI 小结", emptyList()), closeProvided = false)
        assertEquals(emptyList(), clickables.actionIds)
        assertTrue(clickables.feedback)
    }

    @Test
    fun 失败状态只有错误文字不能反馈() {
        val clickables = aiCardClickables(AiCardState.Failed("AI 暂时不可用"), closeProvided = false)
        assertFalse(clickables.entry)
        assertEquals(emptyList(), clickables.actionIds)
        assertFalse(clickables.feedback)
        assertFalse(clickables.close)
    }

    @Test
    fun 传了关闭回调时每种状态都能关闭() {
        val states = listOf(
            AiCardState.Entry("生成小结"),
            AiCardState.Loading,
            AiCardState.Result("小结", emptyList()),
            AiCardState.Failed("断网"),
        )
        states.forEach { state ->
            assertTrue(aiCardClickables(state, closeProvided = true).close, "$state 应该可以关闭")
        }
    }
}
