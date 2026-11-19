package com.echinese.feature.learn.lesson

import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Step
import com.echinese.core.model.learning.EventContext
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonFlowTest {
    private val lesson = Lesson(
        id = "ls-flow",
        steps = listOf(
            Step(id = "s1", type = "single_choice"),
            Step(id = "s2", type = "single_choice"),
        ),
    )

    private fun finished(
        lessonId: String = lesson.id,
        wrongStepIds: List<String> = listOf("s1"),
    ) = LessonState(
        lessonId = lessonId,
        index = 1,
        total = 1,
        resolution = Resolution.Unsupported(Step("s1", "single_choice"), "test"),
        phase = StepPhase.Checked,
        answered = 1,
        correct = if (wrongStepIds.isEmpty()) 1 else 0,
        wrongStepIds = wrongStepIds,
        finished = true,
        startedAtMs = 1_000,
        finishedAtMs = 6_000,
    )

    @Test
    fun 第一次完成先进入保存态再进入完成页() {
        val flow = LessonFlow(lesson)

        assertEquals(LessonPhase.Playing, flow.state.value.phase)
        assertEquals(0, flow.state.value.key)
        assertEquals(EventContext("lesson", lesson.id), flow.state.value.context)

        val saving = flow.onFinished(finished())
        assertEquals(LessonPhase.Completing, saving.phase)
        assertTrue(saving.awaitingCompletion)
        assertEquals(listOf("s1"), saving.result?.wrongStepIds)
        assertNotNull(saving.retryLesson)

        val next = NextLesson("next-node", "ls-next")
        val done = flow.onCompletionSaved(streakDays = 12, isGuest = true, next = next)
        assertEquals(LessonPhase.Done, done.phase)
        assertFalse(done.awaitingCompletion)
        assertEquals(12, done.streakDays)
        assertTrue(done.isGuest)
        assertEquals(next, done.next)
    }

    @Test
    fun 没有错题时再练入口为空() {
        val flow = LessonFlow(lesson)
        val saving = flow.onFinished(finished(wrongStepIds = emptyList()))
        assertNull(saving.retryLesson)

        flow.onCompletionSaved(streakDays = 3, isGuest = false)
        val after = flow.startRetry()
        assertEquals(LessonPhase.Done, after.phase)
        assertEquals(0, after.key)
    }

    @Test
    fun 错题再练换课时换上下文并重置() {
        val flow = LessonFlow(lesson)
        flow.onFinished(finished())
        val next = NextLesson("next-node", "ls-next")
        flow.onCompletionSaved(streakDays = 12, isGuest = false, next = next)

        val retrying = flow.startRetry()
        assertEquals(LessonPhase.Retrying, retrying.phase)
        assertEquals("retry", retrying.context.source)
        assertEquals(lesson.id, retrying.context.id)
        assertTrue(retrying.lesson.id.endsWith("#retry"))
        assertEquals(listOf("s1"), retrying.lesson.steps.map { it.id })
        assertEquals(1, retrying.key)
        assertNull(retrying.result)
        assertNull(retrying.retryLesson)

        val done = flow.onFinished(finished(lessonId = retrying.lesson.id, wrongStepIds = emptyList()))
        assertEquals(LessonPhase.Done, done.phase)
        assertFalse(done.awaitingCompletion)
        assertEquals(next, done.next)
        assertEquals("retry", done.context.source)
        assertEquals(1, done.key)
    }

    @Test
    fun 重复完成事件不会回到保存态() {
        val flow = LessonFlow(lesson)
        val first = flow.onFinished(finished())
        val second = flow.onFinished(finished())

        assertEquals(LessonPhase.Completing, second.phase)
        assertEquals(first, second)
    }
}
