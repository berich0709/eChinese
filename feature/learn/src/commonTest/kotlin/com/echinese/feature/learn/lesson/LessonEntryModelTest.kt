package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.MemoryAccount
import com.echinese.core.model.account.Session
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Step
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.course.PlayIds
import com.echinese.core.platform.fake.FakeClock
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonEntryModelTest {
    private val lessonId: String = "L-3-01"
    private val playId: String = PlayIds.lesson(lessonId)
    private val courseId: String = "hsk3"
    private val outline: CourseOutline = lessonOutline(
        courseId = courseId,
        lessonId = lessonId,
        nextLessonId = "L-3-02",
    )
    private val lesson: Lesson = Lesson(
        id = playId,
        steps = List(4) { index -> Step(id = "st-$index", type = "single_choice") },
    )

    private fun finished(
        lesson: Lesson = this.lesson,
        wrongStepIds: List<String> = emptyList(),
        answered: Int = 1,
        correct: Int = if (wrongStepIds.isEmpty()) 1 else 0,
    ) = LessonState(
        lessonId = lesson.id,
        index = lesson.steps.lastIndex.coerceAtLeast(0),
        total = lesson.steps.size,
        resolution = Resolution.Unsupported(lesson.steps.firstOrNull() ?: Step("none", "none"), "test"),
        phase = StepPhase.Checked,
        answered = answered,
        correct = correct,
        wrongStepIds = wrongStepIds,
        finished = true,
        startedAtMs = 0,
        finishedAtMs = 8_000,
    )

    private fun study(
        progress: List<LessonProgress> = listOf(lessonProgressDone(lessonId)),
        summaries: DailySummaries = DailySummaries(streakDays = 12),
    ) = FakeLessonStudy(progress = progress, summaries = summaries)

    private fun model(
        study: FakeLessonStudy = study(),
        account: MemoryAccount = MemoryAccount(),
    ) = LessonEntryModel(
        repos = lessonRepositories(lesson, outline, study, account),
        clock = FakeClock(),
        courseId = courseId,
        lesson = lesson,
    )

    @Test
    fun 完成后取大纲下一课并进入完成页() = runTest {
        val study = study()
        val model = model(study)

        model.onFinished(finished())

        val state = model.state.value
        assertEquals(LessonPhase.Done, state.phase)
        assertEquals(12, state.streakDays)
        assertTrue(state.isGuest)
        assertEquals(CourseNextLesson("L-3-02"), state.nextCourseLesson)
        // 完成页数据只取一次（连续天数按学习记录算）。
        assertEquals(1, study.summaryCalls)
    }

    @Test
    fun 登录用户完成页不显示注册引导() = runTest {
        val model = model(account = MemoryAccount(Session(userId = "u1")))

        model.onFinished(finished())

        assertFalse(model.state.value.isGuest)
    }

    @Test
    fun 首轮有错题时先取完成页数据再进过渡屏() = runTest {
        val study = study()
        val model = model(study)

        model.onFinished(finished(wrongStepIds = listOf(lesson.steps.first().id)))

        val state = model.state.value
        assertEquals(LessonPhase.RetryIntro, state.phase)
        assertNotNull(state.retryLesson)
        assertEquals(listOf(lesson.steps.first().id), state.retryLesson?.steps?.map { it.id })
        // 首轮结束就取好完成页数据，在过渡屏退出也不会丢连续天数与下一课。
        assertEquals(1, study.summaryCalls)
    }

    @Test
    fun 重做完成后复用首轮完成页数据() = runTest {
        val study = study()
        val model = model(study)

        model.onFinished(finished(wrongStepIds = listOf(lesson.steps.first().id)))
        model.onStartRetry()
        assertEquals(LessonPhase.Retrying, model.state.value.phase)
        val retryLesson = model.state.value.lesson

        model.onFinished(finished(retryLesson))
        assertEquals(LessonPhase.Done, model.state.value.phase)

        // 完成回调重复到达，也不会再取一次完成页数据。
        model.onFinished(finished(retryLesson))
        assertEquals(LessonPhase.Done, model.state.value.phase)
        assertEquals(1, study.summaryCalls)
    }

    @Test
    fun 完成页正确率按首轮而不是重做() = runTest {
        val model = model()

        // 首轮：4 题 2 对（50%）→ 一星；重做：1 题 1 对。
        model.onFinished(
            finished(wrongStepIds = listOf(lesson.steps.first().id), answered = 4, correct = 2),
        )
        model.onStartRetry()
        val retryLesson = model.state.value.lesson
        model.onFinished(finished(retryLesson, answered = 1, correct = 1))

        val state = model.state.value
        assertEquals(LessonPhase.Done, state.phase)
        assertEquals(4, state.result?.answered)
        assertEquals(2, state.result?.correct)
        assertEquals(1, state.result?.stars)
    }

    @Test
    fun 重做里再答错也进入完成页且不再重做() = runTest {
        val model = model()

        model.onFinished(
            finished(wrongStepIds = listOf(lesson.steps.first().id), answered = 3, correct = 2),
        )
        model.onStartRetry()
        val retryLesson = model.state.value.lesson

        model.onFinished(
            finished(retryLesson, wrongStepIds = listOf(lesson.steps.first().id), answered = 1, correct = 0),
        )

        val state = model.state.value
        assertEquals(LessonPhase.Done, state.phase)
        assertNull(state.retryLesson)
        // 重做再错不覆盖首轮统计，也不进入第二次重做。
        assertEquals(3, state.result?.answered)
        assertEquals(2, state.result?.correct)
    }

    @Test
    fun 没有学习记录时连续天数为零() = runTest {
        val model = model(study = FakeLessonStudy(progress = listOf(lessonProgressDone(lessonId)), summaries = DailySummaries()))

        model.onFinished(finished())

        assertEquals(0, model.state.value.streakDays)
    }
}
