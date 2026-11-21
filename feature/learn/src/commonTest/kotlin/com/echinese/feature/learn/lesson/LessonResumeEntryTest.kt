package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.LessonResume
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.mock.MockResumeStore
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Step
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import com.echinese.engine.lesson.LessonResumeStats
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** E-06：课时宿主保存断点、再次进入从同一步继续、完成后清断点并合并统计。 */
class LessonResumeEntryTest {
    private class RecordingStore(private val delegate: LessonResumeStore) : LessonResumeStore {
        var saves = 0
            private set
        var savedId: String? = null
            private set

        override suspend fun save(lessonId: String, stepIndex: Int, statsJson: String) {
            saves += 1
            savedId = lessonId
            delegate.save(lessonId, stepIndex, statsJson)
        }

        override suspend fun load(lessonId: String): LessonResume? = delegate.load(lessonId)
        override suspend fun clear(lessonId: String) = delegate.clear(lessonId)
    }

    private val route = Route.LessonRoute(courseId = "hsk2", nodeId = "u3l3", lessonId = "ls-u3l3")

    private fun state(
        lessonId: String,
        index: Int,
        total: Int,
        answered: Int = 0,
        correct: Int = 0,
        xp: Int = 0,
        wrongStepIds: List<String> = emptyList(),
        finished: Boolean = false,
    ) = LessonState(
        lessonId = lessonId,
        index = index,
        total = total,
        resolution = Resolution.Unsupported(Step("shot", "single_choice"), "test"),
        phase = if (finished) StepPhase.Checked else StepPhase.Answering,
        answered = answered,
        correct = correct,
        xp = xp,
        wrongStepIds = wrongStepIds,
        finished = finished,
        startedAtMs = 0,
        finishedAtMs = if (finished) 8_000 else 0,
    )

    @Test
    fun 退出保存后再次进入从同一步继续() = runTest {
        val repos = mockRepositories(FakeClock())
        val resume = RecordingStore(MockResumeStore())
        val original = repos.courses.lesson(route.lessonId)
        val model = LessonEntryModel(repos, route.courseId, route.nodeId, original, resume = resume)
        assertEquals(LessonPhase.Playing, model.state.value.phase)

        val exitState = state(original.id, index = 4, total = original.steps.size - 4, answered = 3, correct = 2, xp = 20)
        assertFalse(exitState.finished)
        model.saveResume(exitState)

        assertEquals(1, resume.saves)
        assertEquals(original.id, resume.savedId)
        val stored = resume.load(original.id)
        assertEquals(4, stored?.stepIndex)
        assertEquals(LessonResumeStats(answered = 3, correct = 2, xp = 20), LessonResumeStats.fromJson(stored!!.statsJson))

        val data = loadLessonEntry(repos, route, resume)!!
        assertEquals(original.steps[4].id, data.lesson.steps.first().id)
        assertEquals(original.steps.size - 4, data.lesson.steps.size)
        assertEquals(4, data.resumeFrom)
        assertEquals(3, data.resumeStats.answered)
    }

    @Test
    fun 完成整课时清除断点并合并统计() = runTest {
        val repos = mockRepositories(FakeClock())
        val resume = MockResumeStore()
        val original = repos.courses.lesson(route.lessonId)
        resume.save(original.id, 3, LessonResumeStats(answered = 4, correct = 3, xp = 30).toJson())

        val data = loadLessonEntry(repos, route, resume)!!
        val model = LessonEntryModel(
            repos,
            route.courseId,
            route.nodeId,
            data.lesson,
            resume = resume,
            resumeFrom = data.resumeFrom,
            resumeStats = data.resumeStats,
        )
        val lesson = data.lesson
        model.onFinished(
            state(
                lessonId = lesson.id,
                index = lesson.steps.lastIndex,
                total = lesson.steps.size,
                answered = 2,
                correct = 1,
                xp = 10,
                finished = true,
            ),
        )

        assertNull(resume.load(original.id))
        val done = model.state.value.result!!
        assertEquals(6, done.answered)
        assertEquals(4, done.correct)
        assertEquals(40, done.xp)
    }

    @Test
    fun 错题再练不保存断点() = runTest {
        val repos = mockRepositories(FakeClock())
        val resume = MockResumeStore()
        val original = repos.courses.lesson(route.lessonId)
        val model = LessonEntryModel(repos, route.courseId, route.nodeId, original, resume = resume)
        val wrong = original.steps.first().id

        model.onFinished(
            state(
                lessonId = original.id,
                index = original.steps.lastIndex,
                total = original.steps.size,
                answered = 1,
                correct = 0,
                wrongStepIds = listOf(wrong),
                finished = true,
            ),
        )
        model.onStartRetry()
        assertEquals(LessonPhase.Retrying, model.state.value.phase)

        model.saveResume(state(model.state.value.lesson.id, index = 0, total = 1, answered = 1, correct = 0))

        assertNull(resume.load(original.id))
    }

    @Test
    fun 断点下标越界时按从头开始且不合并旧统计() = runTest {
        val repos = mockRepositories(FakeClock())
        val resume = MockResumeStore()
        val original: Lesson = repos.courses.lesson(route.lessonId)
        resume.save(original.id, 99, LessonResumeStats(answered = 9, correct = 9, xp = 90).toJson())

        val data = loadLessonEntry(repos, route, resume)!!

        assertEquals(original.steps.map { it.id }, data.lesson.steps.map { it.id })
        assertEquals(0, data.resumeFrom)
        assertEquals(LessonResumeStats.Empty, data.resumeStats)
    }

    @Test
    fun 已检查的题退出时断点记下一题() = runTest {
        val repos = mockRepositories(FakeClock())
        val resume = MockResumeStore()
        val original = repos.courses.lesson(route.lessonId)
        val model = LessonEntryModel(repos, route.courseId, route.nodeId, original, resume = resume)
        model.saveResume(state(original.id, index = 2, total = original.steps.size, answered = 3, correct = 3).copy(phase = StepPhase.Checked))
        assertEquals(3, resume.load(original.id)?.stepIndex)
    }
}
