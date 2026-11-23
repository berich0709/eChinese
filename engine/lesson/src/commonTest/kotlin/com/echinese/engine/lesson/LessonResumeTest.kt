package com.echinese.engine.lesson

import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Step
import com.echinese.engine.lesson.ui.lessonProgress
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** E-06：断点续播的纯逻辑（切片、统计 JSON、进度条偏移）。 */
class LessonResumeTest {
    private val lesson = Lesson(
        id = "ls-resume",
        steps = listOf(
            Step("s1", "single_choice"),
            Step("s2", "single_choice"),
            Step("s3", "single_choice"),
            Step("s4", "single_choice"),
        ),
    )

    private fun state(
        index: Int,
        total: Int,
        phase: StepPhase = StepPhase.Answering,
        answered: Int = 0,
        correct: Int = 0,
        xp: Int = 0,
        finished: Boolean = false,
        progressBefore: Int = 0,
        retry: Boolean = false,
    ) = LessonState(
        lessonId = lesson.id,
        index = index,
        total = total,
        resolution = Resolution.Unsupported(Step("s1", "single_choice"), "test"),
        phase = phase,
        answered = answered,
        correct = correct,
        xp = xp,
        finished = finished,
        progressBefore = progressBefore,
        retry = retry,
    )

    @Test
    fun 从指定步骤续播且课时id不变() {
        val resumed = resumeLesson(lesson, 2)

        assertEquals("ls-resume", resumed.id)
        assertEquals(listOf("s3", "s4"), resumed.steps.map { it.id })
    }

    @Test
    fun 下标小于等于零时返回整节课() {
        assertEquals(lesson, resumeLesson(lesson, 0))
        assertEquals(lesson, resumeLesson(lesson, -1))
    }

    @Test
    fun 下标越界时步骤为空() {
        assertTrue(resumeLesson(lesson, 99).steps.isEmpty())
    }

    @Test
    fun 统计JSON编码解码往返() {
        val stats = LessonResumeStats(answered = 4, correct = 3, xp = 30)
        assertEquals(stats, LessonResumeStats.fromJson(stats.toJson()))
    }

    @Test
    fun 坏JSON与负数字段降级为零() {
        assertEquals(LessonResumeStats.Empty, LessonResumeStats.fromJson("not json"))
        assertEquals(LessonResumeStats.Empty, LessonResumeStats.fromJson("{}"))
        assertEquals(
            LessonResumeStats(answered = 0, correct = 0, xp = 0),
            LessonResumeStats.fromJson("""{"answered":-2,"correct":-1,"xp":-3}"""),
        )
    }

    @Test
    fun 完成页统计等于断点统计加本次统计() {
        val merged = LessonResumeStats(answered = 4, correct = 3, xp = 30)
            .merge(state(index = 1, total = 6, answered = 2, correct = 1, xp = 10))

        assertEquals(6, merged.answered)
        assertEquals(4, merged.correct)
        assertEquals(40, merged.xp)
    }

    @Test
    fun 再次退出时统计继续累加() {
        val saved = LessonResumeStats(answered = 4, correct = 3, xp = 30)
            .plus(state(index = 1, total = 6, answered = 2, correct = 1, xp = 10))

        assertEquals(LessonResumeStats(answered = 6, correct = 4, xp = 40), saved)
    }

    @Test
    fun 进度条把断点前的步骤算进总步数() {
        // 续播时宿主把断点前的步数放进 state.progressBefore，lessonProgress 以它为准。
        val answering = state(index = 1, total = 6, progressBefore = 3)
        assertEquals(4f / 9f, lessonProgress(answering, resumeFrom = 0), 0.0001f)
        assertEquals(answering.progress, lessonProgress(answering, resumeFrom = 0), 0.0001f)

        val checked = answering.copy(phase = StepPhase.Checked)
        assertEquals(5f / 9f, lessonProgress(checked, resumeFrom = 0), 0.0001f)

        // 兼容旧的 CompositionLocal 偏移：会话没带 progressBefore 时仍按传入的偏移算；
        // 带了 progressBefore 时以会话为准（宿主不再提供 LocalLessonProgressOffset）。
        val legacy = state(index = 1, total = 6)
        assertEquals(4f / 9f, lessonProgress(legacy, resumeFrom = 3), 0.0001f)
        assertEquals(4f / 9f, lessonProgress(answering, resumeFrom = 99), 0.0001f)
    }

    @Test
    fun 重做课进度条分母是首轮步数加重做题数() {
        // 首轮 4 步、重做 2 步：重做第一题作答中 4/6，检查后 5/6。
        val answering = state(index = 0, total = 2, progressBefore = lesson.steps.size, retry = true)
        assertEquals(4f / 6f, lessonProgress(answering, resumeFrom = 0), 0.0001f)
        assertEquals(5f / 6f, lessonProgress(answering.copy(phase = StepPhase.Checked), resumeFrom = 0), 0.0001f)
    }
}
