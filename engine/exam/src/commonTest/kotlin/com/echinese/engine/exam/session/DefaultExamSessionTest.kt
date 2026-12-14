package com.echinese.engine.exam.session

import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.PaperScoring
import com.echinese.engine.exam.api.ItemMark
import com.echinese.core.model.ext.Position
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.score.ScoreResult
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DefaultExamSessionTest {
    @Test fun 示例试卷答题卡按整卷顺序编号且标记优先于作答() = runTest {
        val harness = harness(examplePaper())
        val session = harness.session

        val sheet = session.sheet()
        assertEquals(listOf("pq1", "pq2", "pq3", "pq4", "pq5"), sheet.map { it.itemId })
        assertEquals(listOf(1, 2, 3, 4, 5), sheet.map { it.number })
        assertEquals(
            listOf(Position(0, 0, 0), Position(0, 0, 1), Position(1, 0, 0), Position(2, 0, 0), Position(2, 0, 1)),
            sheet.map { it.position },
        )
        assertTrue(sheet.all { it.mark == ItemMark.Unanswered })

        session.onResponse("pq1", answer("B"))
        session.onResponse("pq2", answer("A"))
        session.toggleFlag("pq1")
        val marks = session.sheet().associate { it.itemId to it.mark }
        assertEquals(ItemMark.Flagged, marks["pq1"])
        assertEquals(ItemMark.Answered, marks["pq2"])
        assertEquals(ItemMark.Unanswered, marks["pq3"])
    }

    @Test fun 下一题上一题跨题组跨分部() = runTest {
        val session = harness(examplePaper().copy(navigation = "free")).session
        assertEquals(Position(0, 0, 0), session.state.value.position)

        assertTrue(session.next())
        assertEquals(Position(0, 0, 1), session.state.value.position)
        assertTrue(session.next())
        assertEquals(Position(1, 0, 0), session.state.value.position)
        assertTrue(session.next())
        assertEquals(Position(2, 0, 0), session.state.value.position)
        assertTrue(session.next())
        assertEquals(Position(2, 0, 1), session.state.value.position)
        assertFalse(session.next())
        assertEquals(Position(2, 0, 1), session.state.value.position)

        assertTrue(session.prev())
        assertEquals(Position(2, 0, 0), session.state.value.position)
        assertTrue(session.prev())
        assertEquals(Position(1, 0, 0), session.state.value.position)
        assertTrue(session.prev())
        assertEquals(Position(0, 0, 1), session.state.value.position)
        assertTrue(session.prev())
        assertEquals(Position(0, 0, 0), session.state.value.position)
        assertFalse(session.prev())
        assertEquals(Position(0, 0, 0), session.state.value.position)
    }

    @Test fun 分部计时的剩余时间与到时自动进入下一分部() = runTest {
        val harness = harness(examplePaper().copy(navigation = "free"))
        val session = harness.session
        assertEquals("listening", session.state.value.timer.activeKey)
        assertEquals(1800, session.state.value.timer.remaining)

        harness.clock.now += 10_000
        session.tick()
        assertEquals(1790, session.state.value.timer.remaining)
        assertEquals("listening", session.state.value.timer.activeKey)

        harness.clock.now += 1_790_000
        session.tick()
        val state = session.state.value
        assertEquals(Position(1, 0, 0), state.position)
        assertEquals("reading", state.timer.activeKey)
        assertEquals(2400, state.timer.remaining)
        assertTrue(state.submittedSections.isEmpty(), "自由翻页不按分部锁定")
        assertFalse(state.finished)
    }

    @Test fun 最后一个分部到时自动交卷() = runTest {
        val harness = harness(examplePaper())
        val session = harness.session

        harness.clock.now += 1_800_000
        session.tick()
        assertEquals(Position(1, 0, 0), session.state.value.position)
        harness.clock.now += 2_400_000
        session.tick()
        assertEquals(Position(2, 0, 0), session.state.value.position)
        assertFalse(session.state.value.finished)

        harness.clock.now += 1_500_000
        session.tick()
        assertTrue(session.state.value.finished)
        assertEquals(0, session.result.value?.total)
    }

    @Test fun 整卷到时自动交卷且用时来自Clock() = runTest {
        val paper = examplePaper().copy(timing = "paper_total", durationSec = 60, navigation = "free")
        val harness = harness(paper)
        val session = harness.session
        assertEquals(60, session.state.value.timer.remaining)

        harness.clock.now += 10_000
        session.tick()
        assertEquals(50, session.state.value.timer.remaining)
        assertFalse(session.state.value.finished)

        harness.clock.now += 55_000
        session.tick()
        assertTrue(session.state.value.finished)
        val result = session.result.value ?: error("expected result")
        assertEquals(65, result.durationSec)
        assertEquals(0, result.total)
        assertEquals(false, result.passed)
    }

    @Test fun 练习模式可以暂停考试模式不能暂停() = runTest {
        val practice = harness(examplePaper(), practice = true)
        practice.session.pause()
        assertTrue(practice.session.state.value.timer.paused)
        practice.clock.now += 30_000
        practice.session.tick()
        assertEquals(1800, practice.session.state.value.timer.remaining)

        practice.session.resume()
        practice.clock.now += 30_000
        practice.session.tick()
        assertEquals(1770, practice.session.state.value.timer.remaining)

        val exam = harness(examplePaper(), practice = false)
        exam.session.pause()
        assertFalse(exam.session.state.value.timer.paused)
        exam.clock.now += 30_000
        exam.session.tick()
        assertEquals(1770, exam.session.state.value.timer.remaining)
    }

    @Test fun 交卷按分部换算待出分不计入且记录提交事件() = runTest {
        val harness = harness(examplePaper())
        val session = harness.session
        session.onResponse("pq1", answer("B"))
        session.onResponse("pq2", answer("A"))
        session.onResponse("pq3", answer("C"))
        session.onResponse(
            "pq4",
            JsonObject(
                mapOf(
                    "order" to JsonArray(
                        listOf("t2", "t5", "t6", "t3", "t1").map { JsonPrimitive(it) },
                    ),
                ),
            ),
        )
        session.onResponse("pq5", JsonObject(mapOf("text" to JsonPrimitive("essay"))))
        harness.clock.now += 65_000

        session.submit()
        val result = session.result.value ?: error("expected result")
        assertEquals(100, result.sections[0].score)
        assertEquals(100, result.sections[0].max)
        assertEquals(2, result.sections[0].correct)
        assertEquals(2, result.sections[0].count)
        assertEquals(0, result.sections[1].score)
        assertEquals(100, result.sections[2].score)
        assertEquals(2, result.sections[2].count)
        assertEquals(1, result.sections[2].correct)
        assertEquals(200, result.total)
        assertEquals(300, result.totalMax)
        assertEquals(true, result.passed)
        assertEquals(listOf("pq5"), result.pendingItemIds)
        assertIs<ScoreResult.Pending>(result.items["pq5"])
        assertEquals(65, result.durationSec)

        advanceUntilIdle()
        val event = harness.learning.events.single { it.kind == "exam_submit" }
        assertEquals(EventContext("exam", "pp-hsk4-m1"), event.context)
    }

    @Test fun 部分得分按比例换算() = runTest {
        val scoring = ScoringSpec(
            "set",
            JsonObject(
                mapOf(
                    "answer" to JsonArray(listOf("a", "b", "c", "d").map { JsonPrimitive(it) }),
                    "mode" to JsonPrimitive("proportional"),
                ),
            ),
        )
        val paper = testPaper(
            sections = listOf(
                testSection("s1", groups = listOf(testGroup("g1", items = listOf(testStep("i1", type = "set_choice", scoring = scoring))))),
            ),
            scoring = PaperScoring(sectionMax = mapOf("s1" to 100), totalMax = 100, passLine = 60),
        )
        val harness = harness(paper)
        harness.session.onResponse(
            "i1",
            JsonObject(mapOf("answer" to JsonArray(listOf("a", "b", "x").map { JsonPrimitive(it) }))),
        )
        harness.session.submit()

        val result = harness.session.result.value ?: error("expected result")
        assertEquals(25, result.sections[0].score)
        assertEquals(100, result.sections[0].max)
        assertEquals(0, result.sections[0].correct)
        assertEquals(25, result.total)
        assertEquals(false, result.passed)
    }

    @Test fun 未作答按零分计入分母() = runTest {
        val paper = testPaper(
            sections = listOf(
                testSection("s1", groups = listOf(testGroup("g1", items = listOf(exactStep("i1", "A"), exactStep("i2", "B"))))),
            ),
            scoring = PaperScoring(sectionMax = mapOf("s1" to 100), totalMax = 100, passLine = 50),
        )
        val harness = harness(paper)
        harness.session.onResponse("i1", answer("A"))
        harness.session.submit()

        val result = harness.session.result.value ?: error("expected result")
        assertEquals(50, result.sections[0].score)
        assertEquals(1, result.sections[0].correct)
        assertEquals(2, result.sections[0].count)
        assertEquals(50, result.total)
        assertEquals(true, result.passed)
        assertEquals(0.0, assertIs<ScoreResult.Graded>(result.items["i2"]).score)
        assertTrue(result.pendingItemIds.isEmpty())
    }

    @Test fun 未作答的多空题按空数计入分部得分率分母() = runTest {
        val paper = testPaper(
            sections = listOf(
                testSection(
                    "s1",
                    groups = listOf(
                        testGroup("g1", items = listOf(perBlankStep("i1", blanks = 3), exactStep("i2", "A"))),
                    ),
                ),
            ),
            scoring = PaperScoring(sectionMax = mapOf("s1" to 100), totalMax = 100, passLine = 50),
        )
        val harness = harness(paper)
        harness.session.onResponse("i2", answer("A"))
        harness.session.submit()

        val result = harness.session.result.value ?: error("expected result")
        val blank = assertIs<ScoreResult.Graded>(result.items["i1"])
        assertEquals(0.0, blank.score)
        assertEquals(3.0, blank.max, "多空题未作答时按空数计满分")
        // 分母 3（空数）+ 1（答对的单选题）= 4，答对 1 分 → 25%
        assertEquals(25, result.sections[0].score)
        assertEquals(25, result.total)
        assertEquals(1, result.sections[0].correct)
        assertEquals(2, result.sections[0].count)
    }

    @Test fun 未作答的满分优先取规则参数里的max() = runTest {
        val paper = testPaper(
            sections = listOf(
                testSection(
                    "s1",
                    groups = listOf(
                        testGroup(
                            "g1",
                            items = listOf(perBlankStep("i1", blanks = 2, max = 5.0), exactStep("i2", "A")),
                        ),
                    ),
                ),
            ),
            scoring = PaperScoring(sectionMax = mapOf("s1" to 100), totalMax = 100, passLine = 50),
        )
        val harness = harness(paper)
        harness.session.onResponse("i2", answer("A"))
        harness.session.submit()

        val result = harness.session.result.value ?: error("expected result")
        assertEquals(5.0, assertIs<ScoreResult.Graded>(result.items["i1"]).max)
        // 分母 5 + 1 = 6，答对 1 分 → 16.67% 四舍五入 17
        assertEquals(17, result.sections[0].score)
        assertEquals(17, result.total)
    }

    @Test fun `P1-9 多空题答错与留空在分部总分里分母一致`() = runTest {
        fun paper() = testPaper(
            sections = listOf(
                testSection(
                    "s1",
                    groups = listOf(
                        testGroup("g1", items = listOf(perBlankStep("i1", blanks = 3), exactStep("i2", "A"))),
                    ),
                ),
            ),
            scoring = PaperScoring(sectionMax = mapOf("s1" to 100), totalMax = 100, passLine = 50),
        )
        val wrong = harness(paper()).session
        wrong.onResponse(
            "i1",
            JsonObject(mapOf("blanks" to JsonArray(listOf("x", "y", "z").map { JsonPrimitive(it) }))),
        )
        wrong.onResponse("i2", answer("A"))
        wrong.submit()

        val unanswered = harness(paper()).session
        unanswered.onResponse("i2", answer("A"))
        unanswered.submit()

        val wrongResult = wrong.result.value ?: error("expected result")
        val unansweredResult = unanswered.result.value ?: error("expected result")
        val wrongBlank = assertIs<ScoreResult.Graded>(wrongResult.items["i1"])
        val unansweredBlank = assertIs<ScoreResult.Graded>(unansweredResult.items["i1"])
        assertEquals(3.0, wrongBlank.max, "答错的 per_blank 按空数计满分")
        assertEquals(3.0, unansweredBlank.max, "留空的 per_blank 按空数计满分")
        assertEquals(0.0, wrongBlank.score)
        assertEquals(0.0, unansweredBlank.score)
        // 分母 3（空数）+ 1（答对的单选题）= 4，答对 1 分 → 25%。
        assertEquals(25, wrongResult.sections[0].score)
        assertEquals(25, unansweredResult.sections[0].score)
    }

    @Test fun 没有配置分部满分时得分等于答对题数() = runTest {
        val paper = testPaper(
            sections = listOf(
                testSection("s1", groups = listOf(testGroup("g1", items = listOf(exactStep("i1", "A"), exactStep("i2", "B"))))),
            ),
            scoring = PaperScoring(sectionMax = emptyMap(), totalMax = 2, passLine = 1),
        )
        val harness = harness(paper)
        harness.session.onResponse("i1", answer("A"))
        harness.session.submit()

        val result = harness.session.result.value ?: error("expected result")
        assertEquals(1, result.sections[0].score)
        assertEquals(2, result.sections[0].max)
        assertEquals(1, result.total)
        assertEquals(true, result.passed)
    }

    @Test fun 重复交卷不重复记录() = runTest {
        val harness = harness(examplePaper())
        harness.session.submit()
        harness.session.submit()
        advanceUntilIdle()
        assertEquals(1, harness.learning.events.count { it.kind == "exam_submit" })
    }

    @Test fun 及格线为空时passed为空() = runTest {
        val paper = examplePaper()
        val harness = harness(paper.copy(scoring = paper.scoring.copy(passLine = null)))
        harness.session.submit()
        assertNull(harness.session.result.value?.passed)
    }

    @Test fun 交卷后可以回看题目但不能再改答案() = runTest {
        val harness = harness(examplePaper().copy(navigation = "free"))
        harness.session.submit()
        assertTrue(harness.session.go(Position(2, 0, 1)))
        harness.session.onResponse("pq1", answer("B"))
        assertTrue(harness.session.state.value.responses.isEmpty())
    }

    @Test fun 未注册的计时与翻页策略分别降级为不计时和自由翻页() = runTest {
        val paper = examplePaper().copy(timing = "paper_total_content", navigation = "section_locked_content")
        val harness = harness(paper, timing = emptyList(), navigation = emptyList())
        val session = harness.session

        assertEquals("paper", session.state.value.timer.activeKey)
        assertEquals(0, session.state.value.timer.remaining)
        harness.clock.now += 999_999_000L
        session.tick(999_999)
        assertFalse(session.state.value.finished)
        assertTrue(session.go(Position(2, 0, 0)))
        assertEquals(Position(2, 0, 0), session.state.value.position)
    }

    @Test fun 题组音频按配置限制播放次数() = runTest {
        val session = harness(examplePaper().copy(navigation = "free")).session
        assertTrue(session.canPlayAudio("g1"))
        session.onAudioPlayed("g1")
        assertFalse(session.canPlayAudio("g1"))

        assertTrue(session.canPlayAudio("g2"))
        session.onAudioPlayed("g2")
        assertTrue(session.canPlayAudio("g2"), "未配置限制的题组可以重复播放")
        assertFalse(session.canPlayAudio("missing"))
    }

    @Test fun 分部锁定交卷后可以回看所有分部() = runTest {
        val session = harness(examplePaper()).session
        assertFalse(session.go(Position(1, 0, 0)))
        session.submit()
        assertTrue(session.go(Position(0, 0, 0)))
        assertTrue(session.go(Position(2, 0, 1)))
    }
}
