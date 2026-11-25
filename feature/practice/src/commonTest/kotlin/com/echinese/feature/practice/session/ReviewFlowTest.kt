package com.echinese.feature.practice.session

import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Step
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewFlowTest {
    private val lesson = Lesson(
        id = "practice-due",
        steps = listOf(step("s1"), step("s2")),
    )

    @Test
    fun 没有步骤的课时是空态() {
        assertTrue(reviewIsEmpty(Lesson(id = "practice-empty")))
        assertFalse(reviewIsEmpty(lesson))
    }

    @Test
    fun 完成后进入完成页并保留结果() {
        val flow = ReviewFlow(lesson, "due")
        val result = result(wrong = listOf("s2"))

        val next = flow.onFinished(result)

        assertEquals(ReviewPhase.Done, next.phase)
        assertEquals(result, next.result)
        assertEquals(listOf("s2"), next.retryLesson?.steps?.map { it.id })
    }

    @Test
    fun 有错题时可以再练并从第一题重新开始() {
        val flow = ReviewFlow(lesson, "due")
        flow.onFinished(result(wrong = listOf("s2")))

        val next = flow.startRetry()

        assertEquals(ReviewPhase.Playing, next.phase)
        assertEquals(1, next.key)
        assertEquals("practice-due#retry", next.lesson.id)
        assertEquals(listOf("s2"), next.lesson.steps.map { it.id })
        assertNull(next.result)
        assertNull(next.retryLesson)
        assertEquals("review", next.context.source)
        assertEquals("practice-due", next.context.id)
    }

    @Test
    fun 没有错题时再练入口隐藏且状态不变() {
        val flow = ReviewFlow(lesson, "due")
        val done = flow.onFinished(result(wrong = emptyList()))
        assertNull(done.retryLesson)

        val retried = flow.startRetry()

        assertEquals(ReviewPhase.Done, retried.phase)
        assertEquals(0, retried.key)
    }

    @Test
    fun 完成页重复收到完成事件不会覆盖结果() {
        val flow = ReviewFlow(lesson, "due")
        val first = result(wrong = listOf("s2"))
        flow.onFinished(first)

        val next = flow.onFinished(result(wrong = emptyList()))

        assertEquals(first, next.result)
        assertEquals(listOf("s2"), next.retryLesson?.steps?.map { it.id })
    }

    @Test
    fun 状态里的副标题键跟随来源() {
        assertEquals("practice.review.subtitle.words", ReviewFlow(lesson, "words").state.value.subtitleKey)
    }

    private fun step(id: String) = Step(id = id, type = "single_choice")

    private fun result(wrong: List<String>) = LessonState(
        lessonId = "practice-due",
        index = 1,
        total = 2,
        resolution = Resolution.Unsupported(step("s2"), "test"),
        phase = StepPhase.Checked,
        answered = 2,
        correct = 2 - wrong.size,
        wrongStepIds = wrong,
        finished = true,
        startedAtMs = 0,
        finishedAtMs = 1_000,
    )
}
