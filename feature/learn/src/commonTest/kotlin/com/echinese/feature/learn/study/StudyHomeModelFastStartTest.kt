package com.echinese.feature.learn.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * PF-1 ②③⑥：学习页快速出内容。
 *
 * 假远端每个请求延迟 10 秒（虚拟时间）；仓库有本地缓存时立即返回、网络在后台。
 * - 有缓存：StudyHomeModel 在 100ms 内给出含课程 / 今天这一课的状态；
 * - 无缓存：先发 loaded=false 的框架态，数据到了再发内容；
 * - 切走再收集：模型先发上一次的状态（StudyTab 的模型随 Tab 实例存活）。
 */
class StudyHomeModelFastStartTest {

    @Test
    fun 有缓存时百毫秒内给出课程() = runTest {
        val courses = CachedSlowCourses(testCourse, testOutline, backgroundScope)
        val model = StudyHomeModel(studyRepositories().copy(courses = courses), FakeClock(), JAKARTA)

        val states = mutableListOf<StudyHomeUiState>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect { states += it } }
        advanceTimeBy(100)
        runCurrent()

        val state = states.last()
        assertTrue(state.loaded)
        assertEquals("hsk1", state.courseId)
        assertEquals("ls_h1l4", state.currentLessonId)
        assertEquals(listOf("un_h1u1", "un_h1u2"), state.units.map { it.unitId })
        assertTrue(courses.requests.isEmpty(), "10 秒的网络请求在后台，没有挡住 100ms 内的状态")
        job.cancel()
    }

    /**
     * 真机场景（PF-1 追修）：本机缓存已有、后台校验正挂在 10 秒的远端请求上时，
     * StudyHomeModel 仍要在 100ms 内给出含课程的状态，不能排在后台校验后面。
     */
    @Test
    fun 本机缓存加后台校验进行中时百毫秒内给出课程() = runTest {
        val courses = CachedSlowCourses(testCourse, testOutline, backgroundScope)
        val model = StudyHomeModel(studyRepositories().copy(courses = courses), FakeClock(), JAKARTA)

        val states = mutableListOf<StudyHomeUiState>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect { states += it } }
        advanceTimeBy(100)
        runCurrent()

        assertTrue(courses.activeValidations > 0, "后台校验已经发出，仍挂在 10 秒网络上")
        val state = states.last()
        assertTrue(state.loaded, "有本机缓存时 100ms 内就要 loaded")
        assertEquals("hsk1", state.courseId)
        assertEquals("ls_h1l4", state.currentLessonId)
        assertTrue(courses.requests.isEmpty(), "没有等后台校验完成")
        job.cancel()
    }

    @Test
    fun 无缓存时先给框架态再给内容() = runTest {
        val gate = CompletableDeferred<List<CourseSummary>>()
        val model = StudyHomeModel(studyRepositories().copy(courses = GatedCourses(gate)), FakeClock(), JAKARTA)

        val states = mutableListOf<StudyHomeUiState>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect { states += it } }
        runCurrent()

        assertFalse(states.first().loaded, "数据没回来时先发 loaded=false 的框架态")
        assertFalse(states.last().loaded)

        gate.complete(listOf(testCourse))
        advanceUntilIdle()

        assertTrue(states.last().loaded)
        assertEquals("hsk1", states.last().courseId)
        assertEquals("ls_h1l4", states.last().currentLessonId)
        job.cancel()
    }

    @Test
    fun 切走再收集时先发上一次的状态() = runTest {
        val model = StudyHomeModel(studyRepositories(), FakeClock(), JAKARTA)
        val first = model.state.first { it.loaded }
        assertEquals("hsk1", first.courseId)

        // 模拟切走（取消收集）后切回：新的收集立刻拿到上一次的内容，再静默刷新。
        val again = model.state.first()
        assertTrue(again.loaded)
        assertEquals("hsk1", again.courseId)
        assertEquals("ls_h1l4", again.currentLessonId)
        assertEquals(listOf("un_h1u1", "un_h1u2"), again.units.map { it.unitId })
    }

    /** 缓存优先的假仓库：前台立即返回本地数据，10 秒的「远端请求」在后台协程里跑。 */
    private class CachedSlowCourses(
        private val course: CourseSummary,
        private val outline: CourseOutline,
        private val scope: CoroutineScope,
        private val delayMs: Long = 10_000,
    ) : CourseRepository {
        val requests = mutableListOf<String>()

        /** 正在挂起的后台校验数；真机上对应还没回来的 catalogCourse / outline 校验。 */
        var activeValidations: Int = 0
            private set

        override suspend fun courses(): List<CourseSummary> {
            remote("courses")
            return listOf(course)
        }

        override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? {
            remote("courseForLevel")
            return course.takeIf { it.level == level }
        }

        override suspend fun outline(courseId: String): CourseOutline {
            remote("outline")
            return outline
        }

        override suspend fun lesson(lessonId: String): CourseLesson = error("lesson is not used by the study home")
        override suspend fun items(ids: List<String>): List<Item> = emptyList()
        override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()
        override suspend fun paper(paperId: String): PaperContent = error("paper is not used by the study home")

        private fun remote(name: String) {
            scope.launch {
                activeValidations++
                try {
                    delay(delayMs)
                    requests += name
                } finally {
                    activeValidations--
                }
            }
        }
    }

    /** 没有缓存：课程列表挂起，直到测试放行。 */
    private class GatedCourses(private val gate: CompletableDeferred<List<CourseSummary>>) : CourseRepository {
        override suspend fun courses(): List<CourseSummary> = gate.await()
        override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? =
            gate.await().firstOrNull { it.level == level }

        override suspend fun outline(courseId: String): CourseOutline = testOutline
        override suspend fun lesson(lessonId: String): CourseLesson = error("lesson is not used by the study home")
        override suspend fun items(ids: List<String>): List<Item> = emptyList()
        override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()
        override suspend fun paper(paperId: String): PaperContent = error("paper is not used by the study home")
    }
}
