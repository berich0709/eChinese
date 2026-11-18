package com.echinese.feature.exam.result

import com.echinese.core.data.api.PaperRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperScoring
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.model.exam.Section
import com.echinese.core.model.ext.Position
import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.ItemMark
import com.echinese.engine.exam.api.SectionResult
import com.echinese.engine.exam.api.SheetCell
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ResultLogicTest {
    private fun title(zh: String, id: String) = LocalizedText.of(Langs.ZH to zh, Langs.ID to id)

    private fun paper(): Paper = Paper(
        id = "p-test",
        subjectId = "hsk",
        level = "HSK 4",
        title = title("模考 1", "Simulasi 1"),
        sections = listOf(
            Section(id = "listening", title = title("听力", "Mendengar")),
            Section(id = "writing", title = title("书写", "Menulis")),
        ),
        scoring = PaperScoring(
            sectionMax = mapOf("listening" to 100, "writing" to 100),
            totalMax = 200,
            passLine = 120,
        ),
    )

    private fun cell(itemId: String, number: Int, section: Int, item: Int, mark: ItemMark = ItemMark.Answered) =
        SheetCell(itemId = itemId, number = number, position = Position(section, 0, item), mark = mark)

    private val cells = listOf(
        cell("q1", 1, section = 0, item = 0),
        cell("q2", 2, section = 0, item = 1),
        cell("q3", 3, section = 1, item = 0),
    )

    private fun result(
        total: Int = 142,
        passed: Boolean? = true,
        pendingItemIds: List<String> = listOf("q3"),
    ) = ExamResult(
        paperId = "p-test",
        total = total,
        totalMax = 200,
        passed = passed,
        sections = listOf(
            SectionResult(sectionId = "listening", score = 78, max = 100, correct = 39, count = 45),
            SectionResult(sectionId = "writing", score = 64, max = 100, correct = 0, count = 10),
        ),
        items = mapOf(
            "q1" to ScoreResult.Graded(1.0),
            "q2" to ScoreResult.Graded(0.0),
            "q3" to ScoreResult.Pending(Grader.Teacher),
        ),
        pendingItemIds = pendingItemIds,
        durationSec = 5880,
    )

    @Test
    fun 格子状态覆盖对错待评分与未判分() {
        assertEquals(AnswerState.Correct, answerState(ScoreResult.Graded(1.0)))
        assertEquals(AnswerState.Wrong, answerState(ScoreResult.Graded(0.0)))
        assertEquals(AnswerState.Wrong, answerState(ScoreResult.Graded(0.5, max = 1.0)))
        assertEquals(AnswerState.Pending, answerState(ScoreResult.Pending(Grader.Teacher)))
        assertEquals(AnswerState.Wrong, answerState(ScoreResult.Ungraded))
        assertEquals(AnswerState.Wrong, answerState(null))
    }

    @Test
    fun 分部待评分只看本分部的待出分题() {
        val pending = setOf("q3")
        assertFalse(sectionAwaiting(0, cells, pending))
        assertTrue(sectionAwaiting(1, cells, pending))
        assertFalse(sectionAwaiting(2, cells, pending))
        assertFalse(sectionAwaiting(1, cells, emptySet()))
    }

    @Test
    fun 用时分钟不足一分钟按一分钟算() {
        assertEquals(0, durationMinutes(0))
        assertEquals(1, durationMinutes(1))
        assertEquals(1, durationMinutes(59))
        assertEquals(1, durationMinutes(60))
        assertEquals(2, durationMinutes(61))
        assertEquals(98, durationMinutes(5880))
        assertEquals(0, durationMinutes(-10))
    }

    @Test
    fun 分部得分拼出三语标题并标记待评分() {
        val scores = resultSectionScores(paper(), result(), cells, Langs.ID)
        assertEquals(2, scores.size)
        assertEquals("听力 · Mendengar", scores[0].title)
        assertEquals(78, scores[0].score)
        assertEquals(100, scores[0].max)
        assertFalse(scores[0].pending)
        assertEquals(0.78f, scores[0].fraction)
        assertEquals("书写 · Menulis", scores[1].title)
        assertTrue(scores[1].pending)
        assertEquals(0.64f, scores[1].fraction)
    }

    @Test
    fun 作答详情按分部分组并保留整卷题号() {
        val details = answerSections(paper(), cells, result().items, setOf("q3"), Langs.ID)
        assertEquals(2, details.size)
        assertEquals("听力 · Mendengar", details[0].title)
        assertEquals(1, details[0].first)
        assertEquals(2, details[0].last)
        assertEquals(AnswerState.Correct, details[0].cells[0].state)
        assertEquals(AnswerState.Wrong, details[0].cells[1].state)
        assertEquals("书写 · Menulis", details[1].title)
        assertEquals(3, details[1].first)
        assertEquals(AnswerState.Pending, details[1].cells[0].state)
    }

    @Test
    fun 成绩回写同一张试卷只调用一次() = runTest {
        val papers = CountingPapers()
        val recorder = ResultRecorder(papers)
        val examResult = result()
        recorder.record(examResult)
        recorder.record(examResult)
        assertEquals(1, papers.calls)
        assertEquals(142, papers.score)
        assertEquals(true, papers.passed)
    }

    @Test
    fun 没有通过判定时回写为未通过() = runTest {
        val papers = CountingPapers()
        ResultRecorder(papers).record(result(passed = null))
        assertEquals(1, papers.calls)
        assertEquals(false, papers.passed)
    }

    private class CountingPapers : PaperRepository {
        var calls = 0
        var score: Int? = null
        var passed: Boolean? = null

        override fun papers(subjectId: String, level: String?): Flow<List<PaperSummary>> = flowOf(emptyList())
        override suspend fun paper(paperId: String): Paper = error("成绩测试不需要取试卷")
        override fun predictedScore(level: String): Flow<Int?> = flowOf(null)
        override suspend fun placementPaper(): Paper = error("成绩测试不需要取定级卷")
        override suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome =
            error("成绩测试不需要定级结果")

        override suspend fun recordResult(paperId: String, score: Int, passed: Boolean) {
            calls += 1
            this.score = score
            this.passed = passed
        }
    }
}
