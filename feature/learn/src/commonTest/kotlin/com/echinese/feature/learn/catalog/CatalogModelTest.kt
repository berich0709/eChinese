package com.echinese.feature.learn.catalog

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.course.SectionKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * P06 课程目录：掌握 x / y、5 个环节点、课状态、总进度，以及仓库数据汇总成 UiState。
 * 数据用 [catalogRepositories] 的内存假仓库，不联网。
 */
class CatalogModelTest {
    @Test
    fun 文案三语一致() {
        assertTrue(CatalogStrings.problems().isEmpty(), CatalogStrings.problems().toString())
    }

    @Test
    fun 掌握数只数已掌握的考点且每个考点只算一次() {
        val states = mapOf(
            "W-a" to knowledge("W-a", 0.9),
            "W-b" to knowledge("W-b", 0.5),
            "C-c" to knowledge("C-c", 0.0, familiar = true),
        )
        assertEquals(2, masteredCount(listOf("W-a", "W-b", "C-c", "W-a"), states))
        assertEquals(0, masteredCount(emptyList(), states))
        assertEquals(0, masteredCount(listOf("W-missing"), states))
    }

    @Test
    fun 没有进度时五个环节点全灰() {
        assertEquals(
            List(SectionKind.ALL.size) { CatalogSegmentState.Todo },
            catalogSegments(null),
        )
    }

    @Test
    fun 环节点按完成进行中未做区分() {
        val progress = LessonProgress(
            lessonId = "L-3-04",
            sectionsDone = listOf(SectionKind.DIALOGUE, SectionKind.WORDS),
            state = LessonStatus.IN_PROGRESS,
        )
        assertEquals(
            listOf(
                CatalogSegmentState.Done,
                CatalogSegmentState.Done,
                CatalogSegmentState.Current,
                CatalogSegmentState.Todo,
                CatalogSegmentState.Todo,
            ),
            catalogSegments(progress),
        )
        assertEquals(
            List(SectionKind.ALL.size) { CatalogSegmentState.Done },
            catalogSegments(LessonProgress(lessonId = "L", sectionsDone = SectionKind.ALL, state = LessonStatus.DONE)),
        )
    }

    @Test
    fun 不认识的环节不算完成() {
        val progress = LessonProgress(lessonId = "L", sectionsDone = listOf("unknown"), state = LessonStatus.AVAILABLE)
        assertEquals(List(SectionKind.ALL.size) { CatalogSegmentState.Todo }, catalogSegments(progress))
    }

    @Test
    fun 课状态完成进行中未开始() {
        assertEquals(CatalogLessonStatus.None, catalogLessonStatus(null))
        assertEquals(
            CatalogLessonStatus.Done,
            catalogLessonStatus(LessonProgress(lessonId = "L", state = LessonStatus.DONE)),
        )
        assertEquals(
            CatalogLessonStatus.InProgress,
            catalogLessonStatus(LessonProgress(lessonId = "L", state = LessonStatus.IN_PROGRESS)),
        )
        // 老进度可能只写了 sectionsDone，没把 state 改成 in_progress。
        assertEquals(
            CatalogLessonStatus.InProgress,
            catalogLessonStatus(LessonProgress(lessonId = "L", sectionsDone = listOf(SectionKind.WORDS))),
        )
        assertEquals(CatalogLessonStatus.None, catalogLessonStatus(LessonProgress(lessonId = "L")))
    }

    @Test
    fun 目录汇总完成课数与每课掌握数() {
        val state = catalogState(catalogCourse.title, catalogCourse.level, catalogOutline, catalogProgress, catalogKnowledge)
        assertTrue(state.loaded)
        assertEquals(3, state.level)
        assertEquals("Kursus HSK 3", state.title[Langs.ID])
        assertEquals(3, state.doneLessons)
        assertEquals(6, state.totalLessons)
        assertEquals(listOf(1, 2), state.units.map { it.order })
        assertEquals(listOf(1, 2, 3), state.units.first().lessons.map { it.order })
        assertEquals(0.5f, completionFraction(state.doneLessons, state.totalLessons))
        assertEquals(0f, completionFraction(0, 0))

        val lessons = state.units.flatMap { it.lessons }
        val first = lessons.first { it.lessonId == "L-3-01" }
        assertEquals(CatalogLessonStatus.Done, first.status)
        assertEquals(3, first.mastered)
        assertEquals(3, first.pointCount)
        assertEquals(List(SectionKind.ALL.size) { CatalogSegmentState.Done }, first.segments)

        val current = lessons.first { it.lessonId == "L-3-04" }
        assertEquals(CatalogLessonStatus.InProgress, current.status)
        assertEquals(2, current.mastered)
        assertEquals(4, current.pointCount)
        assertEquals(CatalogSegmentState.Current, current.segments[2])

        val todo = lessons.first { it.lessonId == "L-3-05" }
        assertEquals(CatalogLessonStatus.None, todo.status)
        assertEquals(0, todo.mastered)
        assertEquals(2, todo.pointCount)
    }

    @Test
    fun 顶栏标题没有课程标题时退回级别() {
        val noTitle = catalogState(
            title = com.echinese.core.model.LocalizedText.Empty,
            level = 3,
            outline = catalogOutline,
            progress = catalogProgress,
            states = catalogKnowledge,
        )
        val strings = Strings(Langs.ID, listOf(CatalogStrings))
        assertEquals("HSK 3", catalogTitle(noTitle, strings))
        assertEquals("Kursus", catalogTitle(noTitle.copy(level = 0), strings))
    }

    @Test
    fun 目录模型订阅进度与掌握度() = runTest {
        val model = CatalogModel(catalogRepositories(), "hsk3")
        val state = model.state.first { it.loaded }
        assertEquals(3, state.doneLessons)
        assertEquals("L-3-04", state.units.last().lessons.first().lessonId)
    }

    @Test
    fun 大纲取不到时标记缺失() = runTest {
        val model = CatalogModel(catalogRepositories(outline = null), "hsk3")
        val state = model.state.first { it.loaded }
        assertTrue(state.missing)
        assertEquals("Kursus HSK 3", state.title[Langs.ID])
    }
}
