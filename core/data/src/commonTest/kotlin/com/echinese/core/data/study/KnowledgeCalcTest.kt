package com.echinese.core.data.study

import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.MemoryState
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-03：从作答重放算掌握状态。
 * 覆盖任务卡列出的分支：首答对、连对、答错降级、relearning、familiar、due，以及上限 / 下限和「一条作答对全部考点生效」。
 */
class KnowledgeCalcTest {

    private val t = 1_000_000_000_000L

    private fun single(attempts: List<Attempt>, familiar: Set<String> = emptySet()): KnowledgeState =
        knowledgeStates(attempts, familiar, now = t + 100).getValue("W-1")

    @Test
    fun 首答对_stability为一天_due为一天后() {
        val state = single(listOf(attempt("a", listOf("W-1"), t, true)))

        assertEquals(1.0, state.stability, EPS)
        assertEquals(4.7, state.difficulty, EPS)
        assertEquals(1, state.reps)
        assertEquals(0, state.lapses)
        assertEquals(MemoryState.LEARNING, state.state)
        // mastery = 0.7 × 1 + 0.3 × min(1, 1 / 7)
        assertEquals(0.7 + 0.3 / 7.0, state.mastery, EPS)
        assertEquals(t, state.lastReview)
        assertEquals(t + DAY, state.due)
        assertEquals(t + 100, state.updatedAt)
        assertNull(state.lastWrongItemId)
        assertEquals(false, state.familiar)
    }

    @Test
    fun 连对_稳定度乘2点5_达到review() {
        val state = single(
            listOf(
                attempt("a", listOf("W-1"), t, true),
                attempt("b", listOf("W-1"), t + 1, true),
                attempt("c", listOf("W-1"), t + 2, true),
            ),
        )

        // 1 → 2.5 → 6.25；difficulty 5 → 4.1。
        assertEquals(6.25, state.stability, EPS)
        assertEquals(4.1, state.difficulty, EPS)
        assertEquals(3, state.reps)
        assertEquals(MemoryState.REVIEW, state.state)
        assertEquals(0.7 + 0.3 * (6.25 / 7.0), state.mastery, EPS)
        assertEquals(t + 2, state.lastReview)
        assertEquals(t + 2 + (6.25 * DAY).toLong(), state.due)
    }

    @Test
    fun 答错降级_稳定度乘0点3_难度加1_记lapses和最近错题() {
        val state = single(
            listOf(
                attempt("a", listOf("W-1"), t, true),
                attempt("b", listOf("W-1"), t + 1, false, itemId = "item-wrong"),
            ),
        )

        assertEquals(0.3, state.stability, EPS)
        assertEquals(5.7, state.difficulty, EPS)
        assertEquals(2, state.reps)
        assertEquals(1, state.lapses)
        // 只到过 learning（第二次就答错），还不是 relearning。
        assertEquals(MemoryState.LEARNING, state.state)
        assertEquals(0.7 * 0.5 + 0.3 * (0.3 / 7.0), state.mastery, EPS)
        assertEquals("item-wrong", state.lastWrongItemId)
        assertEquals(t + 1, state.lastReview)
        assertDueWithin(state.due, t + 1 + 0.3 * DAY)
    }

    @Test
    fun 到过review后答错是relearning() {
        val state = single(
            listOf(
                attempt("a", listOf("W-1"), t, true),
                attempt("b", listOf("W-1"), t + 1, true),
                attempt("c", listOf("W-1"), t + 2, false, itemId = "item-c"),
            ),
        )

        assertEquals(MemoryState.RELEARNING, state.state)
        assertEquals(0.75, state.stability, EPS) // 2.5 × 0.3
        assertEquals(5.4, state.difficulty, EPS)
        assertEquals(3, state.reps)
        assertEquals(1, state.lapses)
        assertEquals(0.7 * (2.0 / 3.0) + 0.3 * (0.75 / 7.0), state.mastery, EPS)
        assertEquals("item-c", state.lastWrongItemId)
    }

    @Test
    fun familiar_掌握度为1且不再安排复习() {
        val state = single(
            listOf(
                attempt("a", listOf("W-1"), t, true),
                attempt("b", listOf("W-1"), t + 1, true),
            ),
            familiar = setOf("W-1"),
        )

        assertEquals(true, state.familiar)
        assertEquals(1.0, state.mastery, EPS)
        assertNull(state.due)
        // 熟悉不改变复习状态本身。
        assertEquals(MemoryState.REVIEW, state.state)
    }

    @Test
    fun 没作答过但标记熟悉的考点也在表里() {
        val states = knowledgeStates(emptyList(), familiar = setOf("W-9"), now = t)

        val state = states.getValue("W-9")
        assertEquals(MemoryState.NEW, state.state)
        assertEquals(0, state.reps)
        assertEquals(1.0, state.mastery, EPS)
        assertEquals(true, state.familiar)
        assertNull(state.due)
        assertNull(state.lastReview)
        assertEquals(t, state.updatedAt)
    }

    @Test
    fun 一条作答对全部考点生效_未判分的不算() {
        val states = knowledgeStates(
            listOf(
                attempt("a", listOf("W-1", "G-1"), t, true),
                attempt("b", listOf("W-9"), t + 1, null),
            ),
            familiar = emptySet(),
            now = t + 2,
        )

        assertEquals(setOf("W-1", "G-1"), states.keys)
        assertEquals(1.0, states.getValue("W-1").stability, EPS)
        assertEquals(1.0, states.getValue("G-1").stability, EPS)
        assertEquals(t + DAY, states.getValue("G-1").due)
        assertNull(states["W-9"])
    }

    @Test
    fun 稳定度上限365天_难度上限10和下限1() {
        val manyCorrect = (0 until 8).map { attempt("c$it", listOf("W-1"), t + it, true) }
        val high = single(manyCorrect)
        assertEquals(365.0, high.stability, EPS, "答对 8 次后稳定度封顶 365 天")
        assertEquals(2.6, high.difficulty, EPS)

        val manyMoreCorrect = (0 until 15).map { attempt("c$it", listOf("W-1"), t + it, true) }
        assertEquals(1.0, single(manyMoreCorrect).difficulty, EPS, "难度封底 1")

        val manyWrong = (0 until 6).map { attempt("w$it", listOf("W-1"), t + it, false) }
        val low = single(manyWrong)
        assertEquals(0.2, low.stability, EPS, "从未答对时稳定度下限 0.2 天")
        assertEquals(10.0, low.difficulty, EPS)
        assertEquals(6, low.lapses)
        assertEquals(MemoryState.LEARNING, low.state)
    }

    @Test
    fun 掌握度只看最近5次正确率() {
        // 第一次答对，之后 5 次答错：最近 5 次命中 0 次，前面的答对不进分子。
        val attempts = listOf(attempt("a", listOf("W-1"), t, true)) +
            (1..5).map { attempt("w$it", listOf("W-1"), t + it, false) }
        val state = single(attempts)

        // 稳定度：1 → 0.3 → 0.2 → 0.2 …；mastery = 0.7 × 0 + 0.3 × 0.2 / 7。
        assertEquals(0.2, state.stability, EPS)
        assertEquals(0.3 * (0.2 / 7.0), state.mastery, EPS)
    }

    private fun assertDueWithin(actual: Long?, expected: Double) {
        assertTrue(actual != null, "due 不应为 null")
        assertTrue(abs(actual - expected) < 2.0, "due=$actual 与 $expected 相差超过 1ms")
    }

    private companion object {
        const val DAY = 86_400_000L
        const val EPS = 1e-9
    }
}
