package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.model.account.Session
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.Step
import com.echinese.core.platform.fake.FakeClock
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonEntryModelTest {
    /** 记录 completeNode 的调用次数与星级，验证整条流程（含重做）只写一次进度。 */
    private class CountingCourses(private val delegate: CourseRepository) : CourseRepository by delegate {
        var completions = 0
            private set
        var stars: Int? = null
            private set

        override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) {
            completions += 1
            this.stars = stars
            delegate.completeNode(courseId, nodeId, stars)
        }
    }

    private fun finished(
        lesson: Lesson,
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

    @Test
    fun 完成后乐观刷新当前节点的下一节() = runTest {
        val base = mockRepositories(FakeClock(), joinedClass = false)
        val counting = CountingCourses(base.courses)
        val repos = base.copy(courses = counting)
        val lesson = repos.courses.lesson("ls-u3l3")
        val model = LessonEntryModel(repos, courseId = "hsk2", nodeId = "u3l3", lesson = lesson)

        model.onFinished(finished(lesson))

        assertEquals(1, counting.completions)
        val tree = repos.courses.tree("hsk2").first()
        assertEquals(NodeState.Done(3), tree.stateOf("u3l3"))
        assertEquals(NodeState.Available, tree.stateOf("u3l4"))

        val state = model.state.value
        assertEquals(LessonPhase.Done, state.phase)
        assertEquals(12, state.streakDays)
        assertTrue(state.isGuest)
        assertEquals(NextLesson("u3l4", "ls-u3l4"), state.next)
    }

    @Test
    fun 登录用户完成页不显示注册引导() = runTest {
        val repos = mockRepositories(FakeClock())
        repos.account.signIn(Session(userId = "u1"))
        val lesson = repos.courses.lesson("ls-u3l3")
        val model = LessonEntryModel(repos, courseId = "hsk2", nodeId = "u3l3", lesson = lesson)

        model.onFinished(finished(lesson))

        assertFalse(model.state.value.isGuest)
    }

    @Test
    fun 首轮有错题时先记完成再进过渡屏() = runTest {
        val base = mockRepositories(FakeClock())
        val counting = CountingCourses(base.courses)
        val repos = base.copy(courses = counting)
        val lesson = repos.courses.lesson("ls-u3l3")
        val model = LessonEntryModel(repos, courseId = "hsk2", nodeId = "u3l3", lesson = lesson)

        model.onFinished(finished(lesson, wrongStepIds = listOf(lesson.steps.first().id)))

        val state = model.state.value
        assertEquals(LessonPhase.RetryIntro, state.phase)
        // B-4：首轮最后一题完成就记本课完成，在过渡屏退出也不会丢完成状态。
        assertEquals(1, counting.completions)
        assertNotNull(state.retryLesson)
        assertEquals(listOf(lesson.steps.first().id), state.retryLesson?.steps?.map { it.id })
    }

    @Test
    fun 重做完成后只写一次进度并进入完成页() = runTest {
        val base = mockRepositories(FakeClock())
        val counting = CountingCourses(base.courses)
        val repos = base.copy(courses = counting)
        val lesson = repos.courses.lesson("ls-u3l3")
        val model = LessonEntryModel(repos, courseId = "hsk2", nodeId = "u3l3", lesson = lesson)

        model.onFinished(finished(lesson, wrongStepIds = listOf(lesson.steps.first().id)))
        // 首轮结束就写完成（B-4）；重做不再重复写。
        assertEquals(1, counting.completions)
        model.onStartRetry()
        assertEquals(LessonPhase.Retrying, model.state.value.phase)
        val retryLesson = model.state.value.lesson

        model.onFinished(finished(retryLesson))
        assertEquals(1, counting.completions)
        assertEquals(LessonPhase.Done, model.state.value.phase)

        // 完成回调重复到达，也不会再写一次进度。
        model.onFinished(finished(retryLesson))
        assertEquals(1, counting.completions)
    }

    @Test
    fun 完成页正确率按首轮而不是重做() = runTest {
        val base = mockRepositories(FakeClock())
        val counting = CountingCourses(base.courses)
        val repos = base.copy(courses = counting)
        val lesson = repos.courses.lesson("ls-u3l3")
        val model = LessonEntryModel(repos, courseId = "hsk2", nodeId = "u3l3", lesson = lesson)

        // 首轮：4 题 2 对（50%）→ 一星；重做：1 题 1 对。
        model.onFinished(
            finished(lesson, wrongStepIds = listOf(lesson.steps.first().id), answered = 4, correct = 2),
        )
        model.onStartRetry()
        val retryLesson = model.state.value.lesson
        model.onFinished(finished(retryLesson, answered = 1, correct = 1))

        val state = model.state.value
        assertEquals(LessonPhase.Done, state.phase)
        assertEquals(4, state.result?.answered)
        assertEquals(2, state.result?.correct)
        assertEquals(1, state.result?.stars)
        // completeNode 的星级也用首轮正确率（50% → 一星），不受重做影响。
        assertEquals(1, counting.stars)
    }

    @Test
    fun 重做里再答错也进入完成页且不再重做() = runTest {
        val base = mockRepositories(FakeClock())
        val repos = base.copy(courses = CountingCourses(base.courses))
        val lesson = repos.courses.lesson("ls-u3l3")
        val model = LessonEntryModel(repos, courseId = "hsk2", nodeId = "u3l3", lesson = lesson)

        model.onFinished(
            finished(lesson, wrongStepIds = listOf(lesson.steps.first().id), answered = 3, correct = 2),
        )
        model.onStartRetry()
        val retryLesson = model.state.value.lesson

        model.onFinished(finished(retryLesson, wrongStepIds = listOf(lesson.steps.first().id), answered = 1, correct = 0))

        val state = model.state.value
        assertEquals(LessonPhase.Done, state.phase)
        assertNull(state.retryLesson)
        // 重做再错不覆盖首轮统计，也不进入第二次重做。
        assertEquals(3, state.result?.answered)
        assertEquals(2, state.result?.correct)
    }
}
