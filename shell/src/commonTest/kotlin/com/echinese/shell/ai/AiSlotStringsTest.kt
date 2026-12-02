package com.echinese.shell.ai

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertEquals

/** AI 插槽宿主的三语文案表：键必须齐全、带 ai. 前缀、没有空值。 */
class AiSlotStringsTest {
    @Test
    fun 文案表三语完整() {
        assertEquals(emptyList(), AiSlotStrings.problems())
    }

    @Test
    fun 默认插槽都有标题与入口() {
        listOf(
            "step_after_answer",
            "text_sentence",
            "session_complete",
            "notebook_item",
        ).forEach { slot ->
            assertEquals(false, AiSlotStrings.zh["ai.slot.$slot.title"].isNullOrBlank(), slot)
            assertEquals(false, AiSlotStrings.zh["ai.slot.$slot.entry"].isNullOrBlank(), slot)
        }
    }
}
