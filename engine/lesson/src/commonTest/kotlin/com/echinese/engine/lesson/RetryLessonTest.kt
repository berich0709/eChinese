package com.echinese.engine.lesson

import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Step
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RetryLessonTest {
    private fun step(id: String) = Step(id = id, type = "single_choice")

    private val lesson = Lesson(
        id = "ls-retry",
        steps = listOf(step("1"), step("2"), step("3"), step("4")),
    )

    @Test fun 错题按课内原顺序组成再练() {
        val retry = retryLesson(lesson, listOf("4", "2"))
        assertEquals(listOf("2", "4"), retry?.steps?.map { it.id })
        assertEquals("ls-retry#retry", retry?.id)
    }

    @Test fun 重复的错题只出现一次() {
        val retry = retryLesson(lesson, listOf("3", "3", "1"))
        assertEquals(listOf("1", "3"), retry?.steps?.map { it.id })
    }

    @Test fun 没有错题返回null() {
        assertNull(retryLesson(lesson, emptyList()))
    }

    @Test fun 错题都不在本课返回null() {
        assertNull(retryLesson(lesson, listOf("missing")))
    }

    @Test fun 本课没有步骤时返回null() {
        assertNull(retryLesson(Lesson("empty"), listOf("1")))
    }
}
