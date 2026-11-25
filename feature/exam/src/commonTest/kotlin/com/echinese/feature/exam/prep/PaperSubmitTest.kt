package com.echinese.feature.exam.prep

import com.echinese.core.model.play.Step
import com.echinese.core.model.play.Group
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.Section
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.study.AttemptSource
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.ExamState
import com.echinese.engine.exam.api.SectionResult
import com.echinese.engine.step.api.StepCatalog
import com.echinese.feature.exam.run.attemptId
import com.echinese.feature.exam.run.recordedAttempts
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * V-16：交卷结果 → repos 作答（source = paper）。
 *
 * 放在 prep 包的测试目录里（本卡的 commonTest 允许路径），被测函数在 run 包：交卷页把作答转成
 * Attempt 后调用 repos.study.submitPaper。覆盖：已判分 / 待出分、未作答不写、考点快照、插件编码。
 */
class PaperSubmitTest {

    private val catalog = StepCatalog(listOf(FakeChoicePlugin), emptyList(), emptyList())

    private fun step(id: String, points: List<String>): Step = Step(
        id = id,
        type = FakeChoicePlugin.type,
        knowledge = points,
        itemId = id,
        itemVersion = 3,
    )

    private val paper: Paper = Paper(
        id = "mock-hsk3-1",
        subjectId = "hsk",
        kind = "mock",
        title = testTitle("模考 1", "Mock test 1", "Simulasi 1"),
        sections = listOf(
            Section(
                id = "p-listening",
                title = testTitle("听力", "Listening", "Mendengar"),
                groups = listOf(
                    Group(
                        id = "g-1",
                        items = listOf(step("it-1", listOf("W-1", "W-2")), step("it-2", listOf("G-1"))),
                    ),
                ),
            ),
        ),
    )

    private val result: ExamResult = ExamResult(
        paperId = paper.id,
        total = 1,
        totalMax = 2,
        passed = null,
        sections = listOf(SectionResult(sectionId = "p-listening", score = 1, max = 2, correct = 1, count = 2)),
        items = mapOf(
            "it-1" to ScoreResult.Graded(score = 1.0, max = 1.0),
            "it-2" to ScoreResult.Pending(by = Grader.Remote),
        ),
        pendingItemIds = listOf("it-2"),
        durationSec = 60,
    )

    private fun state(responses: Map<String, Any>): ExamState = ExamState(
        paperId = paper.id,
        practice = false,
        position = Position(0, 0, 0),
        responses = responses,
        timer = TimerState(remainingSec = emptyMap(), activeKey = "paper_total"),
        finished = true,
        startedAtMs = 1_000,
        finishedAtMs = 61_000,
    )

    @Test
    fun 作答转成交卷时刻的v2作答() {
        val attempts = paper.recordedAttempts(result, state(mapOf("it-1" to "a", "it-2" to "b")), catalog)

        assertEquals(2, attempts.size)
        val first = attempts[0]
        assertEquals("it-1", first.itemId)
        assertEquals(3, first.itemVersion)
        assertEquals(listOf("W-1", "W-2"), first.pointIds)
        assertEquals(true, first.correct)
        assertEquals(1.0, first.score)
        assertEquals(61_000L, first.atMs)
        assertEquals(AttemptSource.PAPER, first.context.source)
        assertEquals(paper.id, first.context.id)
        assertEquals("a", first.response?.get("choice")?.jsonPrimitive?.content)
        assertEquals(attemptId(paper.id, "it-1", 61_000), first.id)
    }

    @Test
    fun 待出分的题写作答但不判对错() {
        val pending = paper.recordedAttempts(result, state(mapOf("it-2" to "b")), catalog).single()

        assertNull(pending.correct)
        assertNull(pending.score)
        assertEquals("G-1", pending.pointIds.single())
    }

    @Test
    fun 未作答的题不写作答() {
        val attempts = paper.recordedAttempts(result, state(mapOf("it-1" to "a")), catalog)

        assertEquals(listOf("it-1"), attempts.map { it.itemId })
    }

    @Test
    fun 同一张卷同一次交卷的作答id稳定() {
        val first = paper.recordedAttempts(result, state(mapOf("it-1" to "a")), catalog).single()
        val second = paper.recordedAttempts(result, state(mapOf("it-1" to "a")), catalog).single()

        assertEquals(first.id, second.id)
    }
}
