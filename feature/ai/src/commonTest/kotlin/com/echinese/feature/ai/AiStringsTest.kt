package com.echinese.feature.ai

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AI 老师文案表：三种语言的键完整、都带 ai. 前缀、没有空值。 */
class AiStringsTest {
    @Test
    fun 三种语言的文案键完整() {
        assertEquals(emptyList(), AiStrings.problems())
    }

    @Test
    fun 快捷问题与对话页关键文案都在表里() {
        assertTrue(AiStrings.id.containsKey("ai.quick.meaning"))
        assertTrue(AiStrings.en.containsKey("ai.quick.correction"))
        assertTrue(AiStrings.zh.containsKey("ai.chat.typing"))
        assertTrue(AiStrings.zh.containsKey("ai.offline"))
        assertTrue(AiStrings.zh.containsKey("ai.teacher.initial"))
    }
}
