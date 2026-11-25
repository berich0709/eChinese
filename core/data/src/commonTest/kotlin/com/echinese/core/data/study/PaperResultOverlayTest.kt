package com.echinese.core.data.study

import com.echinese.core.model.study.PaperResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Q-06 ④：备考页试卷列表合并本机交卷成绩（B-9）。 */
class PaperResultOverlayTest {

    private fun paperResult(total: Double, atMs: Long): PaperResult = PaperResult(
        paperId = "mock-hsk3-1",
        total = total,
        totalMax = 300.0,
        atMs = atMs,
    )

    private class FakeHistory(private val results: Map<String, PaperResult>) : PaperHistory {
        override suspend fun results(paperId: String, limit: Int): List<PaperResult> =
            listOfNotNull(results[paperId]).take(limit)
    }

    private fun overlay(
        contentResult: PaperResult? = null,
        localResult: PaperResult? = null,
    ): PaperResultOverlay {
        val fixture = StudyFixture()
        val courses = FakeCourses(
            outlines = mapOf(TEST_COURSE_ID to fixture.outline),
            lessons = fixture.lessons,
            itemList = fixture.items,
            paperList = fixture.papers,
            paperResults = contentResult?.let { mapOf("mock-hsk3-1" to it) }.orEmpty(),
        )
        val history = FakeHistory(localResult?.let { mapOf("mock-hsk3-1" to it) }.orEmpty())
        return PaperResultOverlay(courses, history)
    }

    @Test
    fun papers用本机最近成绩填lastResult() = runTest {
        val papers = overlay(localResult = paperResult(total = 222.0, atMs = 5_000)).papers(level = 3)

        val mock = papers.single { it.id == "mock-hsk3-1" }
        assertEquals(222.0, mock.lastResult?.total)
        // 没有本机成绩的卷保持内容里的 lastResult（这里内容没有成绩）。
        assertNull(papers.single { it.id == "quick-hsk3" }.lastResult)
    }

    @Test
    fun 本机成绩更新时用本机_内容更新时保留内容() = runTest {
        val content = paperResult(total = 240.0, atMs = 9_000)

        val olderLocal = overlay(contentResult = content, localResult = paperResult(222.0, atMs = 5_000))
            .papers(level = 3)
            .single { it.id == "mock-hsk3-1" }
        assertEquals(240.0, olderLocal.lastResult?.total)

        val newerLocal = overlay(contentResult = content, localResult = paperResult(260.0, atMs = 10_000))
            .papers(level = 3)
            .single { it.id == "mock-hsk3-1" }
        assertEquals(260.0, newerLocal.lastResult?.total)
    }

    @Test
    fun 其余方法与内容仓库一致() = runTest {
        val overlay = overlay()

        val paperIds = overlay.papers(level = 3).map { it.id }
        assertEquals(5, paperIds.size)
        assertTrue(paperIds.containsAll(listOf("mock-hsk3-1", "quick-hsk3")))
        assertEquals("mock-hsk3-1", overlay.paper("mock-hsk3-1").id)
        assertEquals(TEST_COURSE_ID, overlay.outline(TEST_COURSE_ID).id)
        assertEquals(3, overlay.courseForLevel(3)?.level)
        assertEquals(listOf("it-w1"), overlay.items(listOf("it-w1")).map { it.id })
        assertEquals("L-3-01", overlay.lesson("L-3-01").id)
        assertEquals(1, overlay.courses().size)
    }
}
