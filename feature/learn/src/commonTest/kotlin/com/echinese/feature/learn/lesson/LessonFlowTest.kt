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
        answered: Int = 2,
        correct: Int = 1,
        progressBefore: Int = 0,
        retry: Boolean = false,
    ) = LessonState(
        lessonId = lessonId,
        index = 1,
        total = 1,
        resolution = Resolution.Unsupported(Step("s1", "single_choice"), "test"),
        phase = StepPhase.Checked,
        answered = answered,
        correct = correct,
        wrongStepIds = wrongStepIds,
        finished = true,
        startedAtMs = 1_000,
        finishedAtMs = 6_000,
        progressBefore = progressBefore,
        retry = retry,
    )

    @Test
    fun 没有错题直接进入保存态再进入完成页() {
        val flow = LessonFlow(lesson)

        assertEquals(LessonPhase.Playing, flow.state.value.phase)
        assertEquals(0, flow.state.value.key)
        assertEquals(EventContext("lesson", lesson.id), flow.state.value.context)

        val saving = flow.onFinished(finished(wrongStepIds = emptyList(), answered = 2, correct = 2))
        assertEquals(LessonPhase.Completing, saving.phase)
        assertTrue(saving.awaitingCompletion)
        assertNull(saving.retryLesson)
        assertEquals(2, saving.result?.answered)

        val next = CourseNextLesson("L-3-02")
        val done = flow.onCompletionSaved(streakDays = 12, isGuest = true, nextCourseLesson = next)
        assertEquals(LessonPhase.Done, done.phase)
        assertFalse(done.awaitingCompletion)
        assertEquals(12, done.streakDays)
        assertTrue(done.isGuest)
        assertEquals(next, done.nextCourseLesson)
    }

    @Test
    fun 有错题先停在过渡屏不写完成() {
        val flow = LessonFlow(lesson)

        val intro = flow.onFinished(finished())

        assertEquals(LessonPhase.RetryIntro, intro.phase)
        assertFalse(intro.awaitingCompletion)
        assertEquals(listOf("s1"), intro.result?.wrongStepIds)
        val retry = assertNotNull(intro.retryLesson)
        assertEquals(listOf("s1"), retry.steps.map { it.id })
        // 重做步骤标 tag = retry：课时页显示「之前的错题」，作答事件也按 retry 上报。
        assertEquals(listOf("retry"), retry.steps.map { it.tag })
    }

    @Test
    fun 过渡屏继续后进入重做并保留首轮结果() {
        val flow = LessonFlow(lesson)
        val intro = flow.onFinished(finished())
        val firstPass = intro.result

        val retrying = flow.startRetry()

        assertEquals(LessonPhase.Retrying, retrying.phase)
        assertEquals("retry", retrying.context.source)
        assertEquals(lesson.id, retrying.context.id)
        assertTrue(retrying.lesson.id.endsWith("#retry"))
        assertEquals(listOf("s1"), retrying.lesson.steps.map { it.id })
        assertEquals(1, retrying.key)
        assertNull(retrying.retryLesson)
        assertFalse(retrying.awaitingCompletion)
        // 重做期间 result 一直是首轮统计，完成页不会混进重做的作答。
        assertEquals(firstPass, retrying.result)
    }

    @Test
    fun 重做完成进入保存态且只写一次完成() {
        val flow = LessonFlow(lesson)
        flow.onFinished(finished())
        val retryLesson = flow.startRetry().lesson
        val next = CourseNextLesson("L-3-02")

        val doneRetry = flow.onFinished(
            finished(
                lessonId = retryLesson.id,
                wrongStepIds = emptyList(),
                answered = 1,
                correct = 1,
                // 宿主播放重做课时传的会话参数：进度条分母按首轮整课 + 重做题数，且不计连对。
                progressBefore = lesson.steps.size,
                retry = true,
            ),
        )
        assertEquals(LessonPhase.Completing, doneRetry.phase)
        assertTrue(doneRetry.awaitingCompletion)
        assertNull(doneRetry.retryLesson)
        // 完成页统计仍是首轮：2 题 1 对，不是重做的 1 题 1 对；首轮会话的进度参数也不被重做覆盖。
        assertEquals(2, doneRetry.result?.answered)
        assertEquals(1, doneRetry.result?.correct)
        assertEquals(0, doneRetry.result?.progressBefore)
        assertFalse(doneRetry.result?.retry == true)

        // 完成回调重复到达不会改变状态，也不会再给一次完成机会。
        assertEquals(doneRetry, flow.onFinished(finished(lessonId = retryLesson.id)))

        val done = flow.onCompletionSaved(streakDays = 7, isGuest = false, nextCourseLesson = next)
        assertEquals(LessonPhase.Done, done.phase)
        assertEquals(2, done.result?.answered)
        assertEquals(next, done.nextCourseLesson)
    }

    @Test
    fun 重做里再答错也不会回到过渡屏或卡住() {
        val flow = LessonFlow(lesson)
        flow.onFinished(finished())
        val retryLesson = flow.startRetry().lesson

        val afterRetry = flow.onFinished(
            finished(lessonId = retryLesson.id, wrongStepIds = listOf("s1"), answered = 1, correct = 0),
        )

        assertEquals(LessonPhase.Completing, afterRetry.phase)
        assertTrue(afterRetry.awaitingCompletion)
        assertNull(afterRetry.retryLesson)
        assertEquals(2, afterRetry.result?.answered)
        assertEquals(1, afterRetry.result?.correct)

        // 再答错不产生第二次重做：过渡屏只在首轮出现。
        assertEquals(afterRetry, flow.startRetry())
    }
}
