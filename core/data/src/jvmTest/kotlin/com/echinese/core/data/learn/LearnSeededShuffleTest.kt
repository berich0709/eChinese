package com.echinese.core.data.learn

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * 显示顺序打乱的 Kotlin 移植（后端 packages/edu/components/src/shuffle.test.ts）：
 * 确定性、length >= 2 不是原顺序、避开指定序列、重试上限后确定性兜底。
 */
class LearnSeededShuffleTest {
    private fun identity(length: Int) = (0 until length).toList()

    @Test
    fun 相同种子与长度结果固定_且不是原顺序() {
        val seeds = listOf("seed-a", "seed-b", "seed-c", "会话-1", "order:question-1") +
            (0 until 20).map { "probe-$it" }
        for (length in listOf(2, 3, 5, 8, 12)) {
            for (seed in seeds) {
                val first = LearnSeededShuffle.permutation(length, seed)
                assertEquals(length, first.size)
                assertEquals(identity(length).toSet(), first.toSet())
                assertEquals(first, LearnSeededShuffle.permutation(length, seed))
                assertNotEquals(identity(length), first, "length=$length seed=$seed 不应是原顺序")
            }
        }
    }

    @Test
    fun 与后端算法一致的固定向量() {
        assertEquals(listOf(0, 2, 1), LearnSeededShuffle.permutation(3, "seed-a"))
        assertEquals(listOf(2, 0, 1), LearnSeededShuffle.permutation(3, "seed-b"))
        assertEquals(listOf(2, 1, 0), LearnSeededShuffle.permutation(3, "seed-c"))
        assertEquals(listOf(1, 2, 0), LearnSeededShuffle.permutation(3, "会话-1"))
        assertEquals(listOf(3, 0, 4, 1, 2), LearnSeededShuffle.permutation(5, "seed-b"))
        assertEquals(listOf(1, 0), LearnSeededShuffle.permutation(2, "q_cc1q30000000"))
    }

    @Test
    fun 长度0和1直接返回原样() {
        assertEquals(emptyList(), LearnSeededShuffle.permutation(0, "s"))
        assertEquals(listOf(0), LearnSeededShuffle.permutation(1, "s"))
        assertEquals(emptyList(), LearnSeededShuffle.shuffle(emptyList<Int>(), "s"))
        assertEquals(listOf("only"), LearnSeededShuffle.shuffle(listOf("only"), "s"))
    }

    @Test
    fun 被拒绝的排列换派生种子重排_结果确定() {
        val base = LearnSeededShuffle.permutation(5, "avoid-seed")
        val forbidden = { candidate: List<Int> -> candidate == base }
        val first = LearnSeededShuffle.permutationAvoiding(5, "avoid-seed", forbidden)
        assertNotEquals(base, first)
        assertEquals(first, LearnSeededShuffle.permutationAvoiding(5, "avoid-seed", forbidden))
    }

    @Test
    fun 重试上限后交换前两位兜底_仍然确定性终止() {
        // length=2 时唯一的非原序排列也算被拒：走确定性兜底，不会无限重排。
        val permutation = LearnSeededShuffle.permutationAvoiding(2, "avoid-seed") { true }
        assertEquals(listOf(0, 1), permutation)
        assertEquals(permutation, LearnSeededShuffle.permutationAvoiding(2, "avoid-seed") { true })
    }

    @Test
    fun shuffle不改入参_并支持避开指定显示序列() {
        val items = listOf("a", "b", "c", "d")
        val shuffled = LearnSeededShuffle.shuffle(items, "array-seed")
        assertEquals(items.toSet(), shuffled.toSet())
        assertNotEquals(items, shuffled)
        assertEquals(listOf("a", "b", "c", "d"), items)

        val base = LearnSeededShuffle.shuffle(items, "forbid-seed")
        val avoided = LearnSeededShuffle.shuffle(items, "forbid-seed") { candidate -> candidate == base }
        assertNotEquals(base, avoided)
        assertEquals(items.toSet(), avoided.toSet())
        assertTrue(avoided.size == items.size)
    }
}
