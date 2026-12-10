package com.echinese.feature.learn.study

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.study.LessonStatus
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
 * 学习 Tab 课程表的状态计算：当前课、从当前单元开始的课程表、课行状态 / 副行，以及仓库数据汇总成 UiState。
 * 仓库用 [studyRepositories] 的假数据，不联网。
 */
class StudyHomeModelTest {
    private val idStrings = Strings(Langs.ID, listOf(StudyStrings))

    @Test
    fun 文案三语一致() {
        assertTrue(StudyStrings.problems().isEmpty(), StudyStrings.problems().toString())
    }

    @Test
    fun 今天这一课是第一个没完成的课() {
        val progress = testProgress.associateBy { it.lessonId }
        val lesson = firstUnfinishedLesson(testOutline, progress)
        assertEquals("L-3-05", lesson?.id)
        assertEquals("U-3-2", currentUnit(testOutline, lesson)?.id)
    }

    @Test
    fun 今天这一课从定级起点开始找() {
        assertEquals("L-3-07", firstUnfinishedLesson(testOutline, emptyMap(), startLessonId = "L-3-07")?.id)
        // 起点找不到时从第一课开始。
        assertEquals("L-3-01", firstUnfinishedLesson(testOutline, emptyMap(), startLessonId = "L-x")?.id)
    }

    @Test
    fun 全部完成时当前单元是最后一个单元() {
        val allDone = testOutline.units
            .flatMap { it.lessons }
            .map { doneLesson(it.id) }
            .associateBy { it.lessonId }
        assertNull(firstUnfinishedLesson(testOutline, allDone))
        assertEquals("U-3-3", currentUnit(testOutline, null)?.id)
    }

    @Test
    fun 课程表从当前单元开始并按大纲顺序列课() {
        val current = firstUnfinishedLesson(testOutline, testProgress.associateBy { it.lessonId })
        val units = scheduleUnits(testOutline, testProgress.associateBy { it.lessonId }, current)
        assertEquals(listOf("U-3-2", "U-3-3"), units.map { it.unitId })
        assertEquals(listOf(4, 5, 6), units.first().lessons.map { it.order })
        assertEquals(
            listOf(LessonStatus.DONE, LessonStatus.IN_PROGRESS, LessonStatus.AVAILABLE),
            units.first().lessons.map { it.state },
        )
        // 只有「今天这一课」带 current 标记；完成 / 未开始的不带。
        assertEquals(listOf(false, true, false), units.first().lessons.map { it.current })
        assertEquals(listOf(5, 2, 0), units.first().lessons.map { it.sectionsDone })
        assertEquals(1_795_000_000_000, units.first().lessons.first().completedAtMs)
        // 单元测验未开放（testOutPaperId 为空）。
        assertFalse(units.first().unitTestOpen)
    }

    @Test
    fun 全部学完时课程表列出最后一个单元() {
        val allDone = testOutline.units.flatMap { it.lessons }.map { doneLesson(it.id) }
        val units = scheduleUnits(testOutline, allDone.associateBy { it.lessonId }, current = null)
        assertEquals(listOf("U-3-3"), units.map { it.unitId })
        assertTrue(units.single().lessons.all { it.state == LessonStatus.DONE })
    }

    @Test
    fun 课行副行按完成当前未开始显示() {
        val base = UnitLessonUi(
            lessonId = "L-3-05",
            order = 5,
            title = LocalizedText.Empty,
            state = LessonStatus.IN_PROGRESS,
            current = true,
            sectionsDone = 2,
            estMinutes = 21,
        )
        assertEquals("Sudah sampai bagian 2", lessonSubline(base, idStrings))
        assertEquals("Belum dimulai", lessonSubline(base.copy(sectionsDone = 0), idStrings))
        assertEquals("21 menit", lessonSubline(base.copy(current = false, state = LessonStatus.AVAILABLE), idStrings))
        assertEquals(
            idStrings.format("learn.study.unit.done_on", idStrings.formatDate(1_795_000_000_000)),
            lessonSubline(
                base.copy(state = LessonStatus.DONE, current = false, completedAtMs = 1_795_000_000_000),
                idStrings,
            ),
        )
        assertEquals("Belum terbuka", lessonSubline(base.copy(state = LessonStatus.LOCKED), idStrings))
    }

    @Test
    fun 单元头显示本单元已学课数与单元测验状态() {
        val lessons = listOf(
            UnitLessonUi("L-1", 1, LocalizedText.Empty, LessonStatus.DONE),
            UnitLessonUi("L-2", 2, LocalizedText.Empty, LessonStatus.IN_PROGRESS),
            UnitLessonUi("L-3", 3, LocalizedText.Empty, LessonStatus.AVAILABLE),
        )
        val unit = UnitCardUi(unitId = "U-3-2", order = 2, title = LocalizedText.Empty, lessons = lessons)
        assertEquals(
            "Sudah belajar 1 / 3 pelajaran · Ujian unit belum dibuka",
            unitMeta(unit, strings = idStrings),
        )
        assertEquals("Sudah belajar 1 / 3 pelajaran", unitMeta(unit.copy(unitTestOpen = true), strings = idStrings))
    }

    @Test
    fun 课行环节进度按大纲顺序并标出已完成() {
        val lesson = testOutline.units[1].lessons[1]
        val sections = lessonSections(lesson, testProgress.last())
        assertEquals(SectionKind.ALL, sections.map { it.kind })
        assertEquals(listOf(true, true, false, false, false), sections.map { it.done })
        // 整课完成时 5 段全部点亮。
        assertTrue(lessonSections(lesson, doneLesson(lesson.id)).all { it.done })
        // 没开始过的课全部是灰的。
        assertTrue(lessonSections(lesson, null).none { it.done })
        // 大纲没写环节（旧内容）时退回 5 个固定环节。
        assertEquals(5, lessonSections(lesson.copy(sections = emptyList()), null).size)
    }

    @Test
    fun 后端课程的环节按本课实际列表点亮而不是固定五种() {
        val lesson = testOutline.units[0].lessons[0].copy(
            sections = listOf(
                SectionOutline(kind = "se_h1l1s1000000", summary = LocalizedText.Empty, itemCount = 4),
                SectionOutline(kind = "se_h1l1s2000000", summary = LocalizedText.Empty, itemCount = 2),
            ),
        )
        val sections = lessonSections(lesson, doneLesson(lesson.id))
        assertEquals(listOf("se_h1l1s1000000", "se_h1l1s2000000"), sections.map { it.kind })
        assertTrue(sections.all { it.done })
        // 进行中的课后端环节只点亮已完成的那些。
        val partial = lessonSections(lesson, doneLesson(lesson.id).copy(state = LessonStatus.IN_PROGRESS, sectionsDone = listOf("se_h1l1s1000000")))
        assertEquals(listOf(true, false), partial.map { it.done })
    }

    @Test
    fun 首页状态汇总课程表今天这一课与连续天数() = runTest {
        val model = StudyHomeModel(studyRepositories(), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertEquals(3, state.goal?.level)
        assertEquals(6, state.streakDays)
        assertEquals("hsk3", state.courseId)
        assertEquals("Kursus HSK 3", state.courseTitle[Langs.ID])
        assertEquals(3, state.unitCount)
        assertEquals("L-3-05", state.today?.lessonId)
        assertEquals(5, state.today?.order)
        assertEquals("Memesan makanan", state.today?.title?.get(Langs.ID))
        assertEquals("Melihat menu dan memesan makanan serta minuman.", state.today?.scene?.get(Langs.ID))
        assertEquals(21, state.today?.estMinutes)
        assertEquals(listOf(true, true, false, false, false), state.today?.sections?.map { it.done })
        assertEquals(listOf("U-3-2", "U-3-3"), state.units.map { it.unitId })
    }

    @Test
    fun 全部学完后没有今天这一课() = runTest {
        val allDone = testOutline.units.flatMap { it.lessons }.map { doneLesson(it.id) }
        val model = StudyHomeModel(studyRepositories(progress = allDone), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertNull(state.today)
        assertEquals(listOf("U-3-3"), state.units.map { it.unitId })
    }

    @Test
    fun 没有目标时进入引导状态() = runTest {
        val model = StudyHomeModel(studyRepositories(goal = null), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertNull(state.goal)
        assertEquals("", state.courseId)
        assertTrue(state.units.isEmpty())
        assertNull(state.today)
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
        assertEquals(3, state.goal?.level)
        assertTrue(state.units.isEmpty())
        assertNull(state.today)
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
        // 第一帧是 loaded=false 的框架态（PF-1 ①），随后才是取课失败态。
        assertFalse(states.first().loaded)
        assertTrue(states.last().loadFailed)

        fail = false
        model.retry()
        advanceUntilIdle()

        assertFalse(states.last().loadFailed)
        assertEquals("hsk3", states.last().courseId)
        assertEquals("L-3-05", states.last().today?.lessonId)
        job.cancel()
    }

    @Test
    fun 该级没有课程时标记课程缺失() = runTest {
        val model = StudyHomeModel(studyRepositories(course = null), FakeClock(), JAKARTA)
        val state = model.state.first { it.loaded }
        assertTrue(state.courseMissing)
        assertEquals(3, state.goal?.level)
        assertTrue(state.units.isEmpty())
        assertNull(state.today)
    }
}
