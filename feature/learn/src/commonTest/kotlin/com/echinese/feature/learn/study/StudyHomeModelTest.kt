package com.echinese.feature.learn.study

import com.echinese.core.data.api.MemorySettings
import com.echinese.core.data.api.NoResume
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import com.echinese.core.data.mock.MockResumeStore
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 学习页路线图（XLG-CS-6）的状态计算：课程路线过滤与排序、圆钮取字、单元生词合计、
 * 当前课气泡（断点 0 的按钮文案 / 学到哪一环）、整门学完总结、主目的无课程的回退与当前课程设置。
 * 仓库用 [studyRepositories] 的假数据，不联网。
 */
class StudyHomeModelTest {
    private val idStrings = Strings(Langs.ID, listOf(StudyStrings))
    private val zhStrings = Strings(Langs.ZH, listOf(StudyStrings))

    @Test
    fun 文案三语一致() {
        assertTrue(StudyStrings.problems().isEmpty(), StudyStrings.problems().toString())
    }

    @Test
    fun 钮上的字取本课第一个生词的字没有生词取课名第一个字() {
        val points = testLearnPoints.associateBy { it.id }
        val lesson = testOutline.units[1].lessons[1]

        assertEquals("是", firstVocabChar(lesson, points))
        assertNull(firstVocabChar(lesson.copy(newPointIds = listOf("kp_missing")), points))

        val withWord = LessonNodeUi("ls_h1l4", 4, localized("Saya pelajar", "I am a student", "我是学生"), "是")
        assertEquals("是", lessonNodeChar(withWord, Langs.ZH))
        assertEquals("是", lessonNodeChar(withWord, Langs.ID))

        val noWord = LessonNodeUi("ls_h1l4", 4, localized("Halo", "Hello", "你好"))
        assertEquals("你", lessonNodeChar(noWord, Langs.ZH))
        assertEquals("H", lessonNodeChar(noWord, Langs.ID))
    }

    @Test
    fun 单元生词合计按各课去重() {
        assertEquals(4, unitWordCount(testOutline.units[0]))
        assertEquals(12, unitWordCount(testOutline.units[1]))

        val lesson = testOutline.units[0].lessons.first()
        val duplicated = testOutline.units[0].copy(
            lessons = listOf(
                lesson.copy(newPointIds = listOf("a", "b")),
                lesson.copy(newPointIds = listOf("b", "c")),
            ),
        )
        assertEquals(3, unitWordCount(duplicated))
    }

    @Test
    fun 断点在第0题时气泡按钮是开始上课() {
        val lesson = testOutline.units[1].lessons[1]
        val bubble = buildLessonBubble(
            lesson = lesson,
            order = 4,
            progress = null,
            resumeStep = 0,
            points = testLearnPoints.associateBy { it.id },
        )

        assertEquals(LessonBubbleAction.Start, bubble.action)
        assertEquals("Mulai belajar", bubbleActionLabel(bubble.action, idStrings))
        assertEquals("开始上课", bubbleActionLabel(bubble.action, zhStrings))
        assertNull(bubble.currentSection)
        assertEquals("第 4 课 · 学一学 · 练一练 · 读一读", bubbleKicker(bubble, zhStrings))
        assertEquals(listOf("是", "学生", "老师", "中国"), bubble.words)
        assertEquals(2, bubble.moreWords)
    }

    @Test
    fun 有断点时气泡显示学到的环节与继续上课() {
        val lesson = testOutline.units[1].lessons[1]
        val bubble = buildLessonBubble(
            lesson = lesson,
            order = 4,
            progress = LessonProgress(
                lessonId = lesson.id,
                sectionsDone = listOf("se_h1l4s1"),
                state = LessonStatus.IN_PROGRESS,
            ),
            resumeStep = 1,
            points = testLearnPoints.associateBy { it.id },
        )

        assertEquals(LessonBubbleAction.Continue, bubble.action)
        assertEquals("继续上课", bubbleActionLabel(bubble.action, zhStrings))
        assertEquals("练一练", bubble.currentSection?.get(Langs.ZH))
        assertEquals("第 4 课 · 学到「练一练」", bubbleKicker(bubble, zhStrings))
        assertEquals(true, bubble.sections[0].done)
        assertEquals(true, bubble.sections[1].current)
    }

    @Test
    fun 按目的取路线课程并按级别排序() {
        val work3 = CourseSummary(id = "work3", level = 3, track = Purpose.WORK, title = localized("Karier 3", "Work 3", "职场 3"))
        val exam3 = CourseSummary(id = "exam3", level = 3, track = Purpose.EXAM, title = localized("Ujian 3", "Exam 3", "考级 3"))
        val generic1 = CourseSummary(id = "gen1", level = 1, track = "", title = localized("Umum 1", "General 1", "通用 1"))
        val heritage2 = CourseSummary(id = "life2", level = 2, track = Purpose.HERITAGE, title = localized("Harian 2", "Daily 2", "日常 2"))
        val courses = listOf(work3, hsk2Course, exam3, generic1, heritage2, hsk1Course)

        assertEquals(
            listOf("gen1", "work3"),
            routeCoursesForPurpose(courses, Purpose.WORK).map { it.id },
        )
        assertEquals(
            listOf("gen1", "hsk1", "hsk2", "exam3"),
            routeCoursesForPurpose(courses, Purpose.EXAM).map { it.id },
        )
        assertEquals(
            listOf("gen1", "life2"),
            routeCoursesForPurpose(courses, Purpose.DAILY).map { it.id },
        )
    }

    @Test
    fun 当前课程设置只在属于主目的或通用时生效() {
        val work1 = CourseSummary(id = "work1", level = 1, track = Purpose.WORK, title = localized("Karier 1", "Work 1", "职场 1"))
        val generic1 = CourseSummary(id = "gen1", level = 1, track = "", title = localized("Umum 1", "General 1", "通用 1"))
        val courses = listOf(work1, hsk1Course, generic1)

        assertEquals("work1", currentCourseForHome(courses, "work1", Purpose.WORK)?.id)
        assertNull(currentCourseForHome(courses, "hsk1", Purpose.WORK))
        assertEquals("gen1", currentCourseForHome(courses, "gen1", Purpose.EXAM)?.id)
        assertNull(currentCourseForHome(courses, "missing", Purpose.EXAM))
    }

    @Test
    fun 首页状态汇总课程路线与当前课气泡() = runTest {
        val resume = MockResumeStore().apply { save(PlayIds.lesson("ls_h1l4"), 1, "{}") }
        val model = StudyHomeModel(studyRepositories(resume = resume), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded && it.units.size == 2 && it.bubble != null }

        assertEquals("hsk1", state.courseId)
        assertEquals(Purpose.EXAM, state.primaryPurpose)
        assertFalse(state.purposeFallback)
        assertEquals(3, state.streakDays)
        assertEquals(listOf("hsk1", "hsk2"), state.route.map { it.courseId })
        assertEquals(CourseRouteState.Current, state.route[0].state)
        assertEquals(CourseRouteState.Todo, state.route[1].state)
        assertEquals(listOf("un_h1u1", "un_h1u2"), state.units.map { it.unitId })
        assertEquals(listOf("ls_h1l1", "ls_h1l2"), state.units[0].lessons.map { it.lessonId })
        assertEquals(listOf("ls_h1l3", "ls_h1l4"), state.units[1].lessons.map { it.lessonId })
        assertEquals(listOf("你", "谢"), state.units[0].lessons.map { it.wordChar })
        assertEquals(listOf("我", "是"), state.units[1].lessons.map { it.wordChar })
        assertEquals(4, state.units[0].wordCount)
        assertEquals(12, state.units[1].wordCount)
        assertTrue(state.units[0].done)
        assertFalse(state.units[1].done)
        assertEquals(listOf(1, 2, 3, 4), state.units.flatMap { it.lessons }.map { it.order })
        assertEquals(LessonRouteState.Done, state.units[0].lessons[0].state)
        assertEquals(LessonRouteState.Current, state.units[1].lessons[1].state)
        assertEquals(DONE_DEC_15, state.units[0].lessons[0].completedAtMs)
        assertEquals("ls_h1l4", state.currentLessonId)
        assertNull(state.complete)
        val bubble = state.bubble ?: error("bubble missing")
        assertEquals(4, bubble.order)
        assertEquals("是", bubble.words.first())
        assertEquals(listOf("是", "学生", "老师", "中国"), bubble.words)
        assertEquals(2, bubble.moreWords)
        assertEquals(LessonBubbleAction.Continue, bubble.action)
        assertEquals("练一练", bubble.currentSection?.get(Langs.ZH))
        assertEquals(2, bubble.goals.size)
    }

    @Test
    fun 单元学完时当前课是下一单元第一节且按钮开始上课() = runTest {
        val model = StudyHomeModel(studyRepositories(progress = unitDoneProgress, resume = NoResume), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded && it.currentLessonId == "ls_h1l3" && it.bubble != null }

        assertTrue(state.units[0].done)
        assertFalse(state.units[1].done)
        val bubble = state.bubble ?: error("bubble missing")
        assertEquals(3, bubble.order)
        assertEquals(LessonBubbleAction.Start, bubble.action)
        assertNull(bubble.currentSection)
        assertEquals("第 3 课 · 学一学 · 练一练 · 读一读", bubbleKicker(bubble, zhStrings))
    }

    @Test
    fun 整门课学完后给出总结卡与推荐的下一门() = runTest {
        val model = StudyHomeModel(studyRepositories(progress = allDoneProgress), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded && it.complete != null }

        assertNull(state.currentLessonId)
        assertNull(state.bubble)
        assertEquals(CourseRouteState.Done, state.route.first { it.courseId == "hsk1" }.state)
        val complete = state.complete ?: error("complete missing")
        assertEquals(2, complete.unitCount)
        assertEquals(4, complete.lessonCount)
        assertEquals(16, complete.wordCount)
        assertEquals(DONE_DEC_17, complete.completedAtMs)
        assertEquals(2, complete.goals.size)
        assertEquals("hsk2", complete.nextCourseId)
        assertEquals("Kursus HSK 2 · Belanja dan angka", complete.nextCourseTitle[Langs.ID])
    }

    @Test
    fun 主目的没有课程时回退考级路线且不改目标() = runTest {
        val repos = studyRepositories(goal = testWorkGoal)
        val model = StudyHomeModel(repos, FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded && it.courseId == "hsk1" && it.route.isNotEmpty() }

        assertTrue(state.purposeFallback)
        assertEquals(Purpose.WORK, state.primaryPurpose)
        assertEquals(listOf("hsk1", "hsk2"), state.route.map { it.courseId })
        assertEquals("hsk1", state.courseId)
        assertEquals(listOf(Purpose.WORK), repos.study.goal().value?.purposes)
        assertTrue(state.units.isNotEmpty())
    }

    @Test
    fun 当前课程设置指向别的目的时被忽略() = runTest {
        val work1 = CourseSummary(id = "work1", level = 1, track = Purpose.WORK, title = localized("Karier 1", "Work 1", "职场 1"))
        val repos = studyRepositories(
            goal = testExamGoal,
            courses = listOf(work1, hsk1Course),
            settings = MemorySettings(UserSettings(currentCourseId = "work1")),
        )
        val model = StudyHomeModel(repos, FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded && it.courseId.isNotEmpty() }

        assertEquals("hsk1", state.courseId)
        assertEquals(listOf("hsk1"), state.route.map { it.courseId })
    }

    @Test
    fun 路线节点按整门课的完成情况显示绿色() = runTest {
        val repos = studyRepositories(
            progressByCourse = mapOf(
                "hsk1" to testProgress,
                "hsk2" to listOf(doneLesson("ls_h2l1", DONE_DEC_17)),
            ),
        )
        val model = StudyHomeModel(repos, FakeClock(), JAKARTA)
        val state = model.state.first {
            it.loaded && it.route.size == 2 && it.route[1].state == CourseRouteState.Done
        }

        assertEquals(CourseRouteState.Current, state.route[0].state)
        assertEquals(CourseRouteState.Done, state.route[1].state)
    }

    @Test
    fun 点路线节点切课写currentCourseId() = runTest {
        val settings = MemorySettings(UserSettings(currentCourseId = "hsk1"))
        val model = StudyHomeModel(studyRepositories(settings = settings), FakeClock(), JAKARTA)

        model.selectCourse("hsk2")

        assertEquals("hsk2", settings.settings.value.currentCourseId)
        val state = model.state.first { it.loaded && it.courseId == "hsk2" }
        assertEquals("hsk2", state.courseId)
        assertEquals(CourseRouteState.Current, state.route.first { it.courseId == "hsk2" }.state)
    }

    @Test
    fun 没有目标时进入引导状态() = runTest {
        val model = StudyHomeModel(studyRepositories(goal = null), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }

        assertNull(state.goal)
        assertEquals("", state.courseId)
        assertTrue(state.units.isEmpty())
        assertNull(state.bubble)
        assertNull(state.complete)
    }

    @Test
    fun 取课失败时显示错误态而不是抛异常() = runTest {
        val model = StudyHomeModel(
            studyRepositories(outlineFailure = { IllegalStateException("offline") }),
            FakeClock(),
            JAKARTA,
        )

        val state = model.state.first { it.loaded }

        assertTrue(state.loadFailed)
        assertEquals(1, state.goal?.level)
        assertTrue(state.units.isEmpty())
        assertNull(state.bubble)
        assertFalse(state.courseMissing)
    }

    @Test
    fun 取课失败后点重试会重新取课() = runTest {
        var fail = true
        val model = StudyHomeModel(
            studyRepositories(outlineFailure = { if (fail) IllegalStateException("offline") else null }),
            FakeClock(),
            JAKARTA,
        )
        val states = mutableListOf<StudyHomeUiState>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { model.state.collect { states += it } }
        runCurrent()
        assertFalse(states.first().loaded)
        assertTrue(states.last().loadFailed)

        fail = false
        model.retry()
        advanceUntilIdle()

        assertFalse(states.last().loadFailed)
        assertEquals("hsk1", states.last().courseId)
        assertEquals("ls_h1l4", states.last().currentLessonId)
        job.cancel()
    }

    @Test
    fun 该级没有课程时标记课程缺失() = runTest {
        val model = StudyHomeModel(studyRepositories(courses = emptyList(), outlines = emptyMap()), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }

        assertTrue(state.courseMissing)
        assertEquals(1, state.goal?.level)
        assertTrue(state.units.isEmpty())
        assertNull(state.bubble)
    }
}
