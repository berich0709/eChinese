package com.echinese.core.data.study

import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** V-04 / Q-06：预计分数的先验、覆盖率分母、平滑正确率、及格线、提分建议。 */
class ScoreCalcTest {

    private val points = testPoints()
    private val structure = testExamStructure()
    private val level = testLevel()

    private val qtypes = mapOf(
        "it-listening" to "Q-3-listening",
        "it-reading" to "Q-3-reading",
        "it-writing" to "Q-3-writing",
    )

    private fun estimate(
        attempts: List<Attempt> = emptyList(),
        states: Map<String, KnowledgeState> = emptyMap(),
        syllabusLevel: SyllabusLevel = level,
        at: String = "2026-11-21",
    ): ScoreEstimate = computeScoreEstimate(
        level = syllabusLevel,
        points = points,
        states = states,
        attempts = attempts,
        qtypeOfItem = qtypes,
        at = at,
    )

    @Test
    fun 没有作答时按先验算_及格线为总分的六成() {
        val result = estimate()

        // 覆盖率为 0 → prior 0.25；三个部分都是 25 分；总分 0.25 × 300 = 75。
        assertEquals(0.25, result.qtypes.first().rate, 0.0001)
        assertEquals(25.0, result.parts.getValue("listening"), 0.0001)
        assertEquals(25.0, result.parts.getValue("reading"), 0.0001)
        assertEquals(25.0, result.parts.getValue("writing"), 0.0001)
        assertEquals(75.0, result.total, 0.0001)
        assertEquals(180.0, result.passLine)
        assertTrue(result.isEstimate)
        assertEquals("2026-11-21", result.at)
        assertEquals(3, result.parts.size)
        assertEquals(3, result.qtypes.size)
    }

    @Test
    fun 覆盖率分母用考纲累计数量_mastered仍按考点算() {
        val states = mapOf("W-1" to KnowledgeState(pointId = "W-1", mastery = 1.0, state = "review"))
        val result = estimate(states = states)

        // Q-06 ①：分母是 HSK 3 的 1000 词 / 210 语法 / 655 字，不是演示考点数（3 个）。
        assertEquals(1, result.coverage.words.mastered)
        assertEquals(1000, result.coverage.words.total)
        assertEquals(0, result.coverage.grammar.mastered)
        assertEquals(210, result.coverage.grammar.total)
        assertEquals(0, result.coverage.chars.mastered)
        assertEquals(655, result.coverage.chars.total)
        // 词覆盖 1/1000、语法 0 → 先验 = 0.25 + 0.65 × (1/1000) / 2。
        assertEquals(0.250325, result.qtypes.first().rate, 0.0001)
    }

    @Test
    fun 考纲有及格线时用考纲的_覆盖率越高先验越高() {
        val withPass = estimate(syllabusLevel = testLevel(passLine = 210))
        assertEquals(210.0, withPass.passLine)

        // 词 3/4、语法 0/4（小分母的合成考纲）→ prior 0.25 + 0.65 × 0.375 = 0.49375。
        val smallLevel = testLevel(wordCount = 4, grammarCount = 4, charCount = 4)
        val states = listOf("W-1", "W-2", "W-3").associate { id ->
            id to KnowledgeState(pointId = id, mastery = 1.0, state = "review")
        }
        val covered = estimate(states = states, syllabusLevel = smallLevel)
        assertEquals(0.49375, covered.qtypes.first().rate, 0.0001)
        assertEquals(148.0, covered.total)
    }

    @Test
    fun 答对后分数上升_没作答的题型保持先验() {
        val before = estimate()
        val after = estimate(
            attempts = listOf(attempt("a1", listOf("W-1"), 1_000, true, itemId = "it-listening")),
        )

        // 1 次答对：w = 1/21 → 听力 rate = 1/21 + 20/21 × 0.25 = 0.285714；其余仍 0.25。
        assertEquals(0.2857, after.qtypes.single { it.qtypeId == "Q-3-listening" }.rate, 0.0001)
        assertEquals(0.25, after.qtypes.single { it.qtypeId == "Q-3-reading" }.rate, 0.0001)
        assertEquals(28.5714, after.parts.getValue("listening"), 0.0001)
        assertEquals(25.0, after.parts.getValue("reading"), 0.0001)
        assertTrue(after.total > before.total)
    }

    @Test
    fun 每个题型只取最近二十次作答_平滑后不会接近满分() {
        // 先 20 次答错，再 20 次答对：窗口里全是答对，但覆盖率低，只能到 0.625。
        val attempts = (1..40).map { index ->
            attempt(
                id = "a$index",
                pointIds = listOf("W-1"),
                atMs = index.toLong(),
                correct = index > 20,
                itemId = "it-listening",
            )
        }
        val result = estimate(attempts = attempts)

        // n = 20 → w = 20 / 40 = 0.5；rate = 0.5 × 1 + 0.5 × 0.25 = 0.625（不是 0.85，也不是 1）。
        assertEquals(0.625, result.qtypes.single { it.qtypeId == "Q-3-listening" }.rate, 0.0001)
        assertEquals(62.5, result.parts.getValue("listening"), 0.0001)
    }

    @Test
    fun 高正确率也压不过覆盖率_权重不超过六成() {
        val attempts = (1..20).map { index ->
            attempt(
                id = "h$index",
                pointIds = listOf("W-1"),
                atMs = index.toLong(),
                correct = true,
                itemId = "it-listening",
            )
        }
        val result = estimate(attempts = attempts)
        val rate = result.qtypes.single { it.qtypeId == "Q-3-listening" }.rate

        // Q-06 ①b：rate ≤ 0.6 × 观察正确率 + 0.4 × 先验；覆盖率至少占 40%。
        assertTrue(rate <= 0.6 * 1.0 + 0.4 * 0.25 + 1e-9, "rate=$rate")
        assertTrue(rate < 0.7, "rate=$rate")
    }

    @Test
    fun 提分建议选权重乘失分率最大的题型并给出提分增量() {
        val equalWeights = listOf(
            qtype("Q-3-listening", "listening", 1.0 / 3),
            qtype("Q-3-reading", "reading", 1.0 / 3),
            qtype("Q-3-writing", "writing", 1.0 / 3),
        )
        val attempts = (1..20).map { index ->
            attempt(
                id = "w$index",
                pointIds = listOf("W-3"),
                atMs = index.toLong(),
                correct = false,
                itemId = "it-writing",
            )
        }
        val result = estimate(
            attempts = attempts,
            syllabusLevel = testLevel(examStructure = equalWeights),
        )

        val suggestion = assertNotNull(result.suggestion)
        assertEquals("Q-3-writing", suggestion.qtypeId)
        assertEquals(10, suggestion.itemCount)
        // rate +0.1 → 部分分 +10 → 总分 +10（总 300、3 个部分）。
        assertEquals(10.0, suggestion.expectedGain, 0.0001)
    }

    @Test
    fun 权重最大的题型在失分率相同时优先() {
        // 没有任何作答时三个题型失分率相同，取考纲里第一个（听力权重更高）。
        val result = estimate()
        assertEquals(structure.first().id, result.suggestion?.qtypeId)
    }

    @Test
    fun 总分为整数_部分分在0到100之间() {
        val result = estimate(
            attempts = (1..30).map { index ->
                attempt("r$index", listOf("W-1"), index.toLong(), index % 3 != 0, itemId = "it-reading")
            },
        )
        assertTrue(result.total % 1.0 == 0.0)
        assertTrue(result.parts.values.all { it in 0.0..100.0 })
    }
}
