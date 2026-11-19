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
import kotlin.test.assertTrue

class LessonEntryModelTest {
    /** 记录 completeNode 调用次数，验证错题再练不会重复写进度。 */
    private class CountingCourses(private val delegate: CourseRepository) : CourseRepository by delegate {
        var completions = 0
            private set

        override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) {
            completions += 1
            delegate.completeNode(courseId, nodeId, stars)
        }
    }

    private fun finished(lesson: Lesson, wrongStepIds: List<String> = emptyList()) = LessonState(
        lessonId = lesson.id,
        index = lesson.steps.lastIndex.coerceAtLeast(0),
        total = lesson.steps.size,
        resolution = Resolution.Unsupported(lesson.steps.firstOrNull() ?: Step("none", "none"), "test"),
        phase = StepPhase.Checked,
        answered = 1,
        correct = if (wrongStepIds.isEmpty()) 1 else 0,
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
    fun 错题再练完成不重复调用completeNode() = runTest {
        val base = mockRepositories(FakeClock())
        val counting = CountingCourses(base.courses)
        val repos = base.copy(courses = counting)
        val lesson = repos.courses.lesson("ls-u3l3")
        val model = LessonEntryModel(repos, courseId = "hsk2", nodeId = "u3l3", lesson = lesson)

        val wrong = listOf(lesson.steps.first().id)
        model.onFinished(finished(lesson, wrongStepIds = wrong))
        assertEquals(1, counting.completions)
        assertNotNull(model.state.value.retryLesson)

        model.onRetry()
        assertEquals(LessonPhase.Retrying, model.state.value.phase)
        val retryLesson = model.state.value.lesson

        model.onFinished(finished(retryLesson))
        assertEquals(1, counting.completions)
        assertEquals(LessonPhase.Done, model.state.value.phase)

        // 即使完成回调重复到达，也不会再写一次进度
        model.onFinished(finished(retryLesson))
        assertEquals(1, counting.completions)
    }
}
