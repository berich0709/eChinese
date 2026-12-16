package com.echinese.core.data.learn

/**
 * 显示顺序打乱：后端 packages/edu/components/src/shuffle.ts 的 Kotlin 移植（F1）。
 *
 * - 同一个种子与长度结果固定（跨设备 / 跨运行稳定），只影响显示顺序，作答仍按内容 id 记录；
 * - 长度 >= 2 时排列不是原顺序；被 [forbidden] 拒绝时换派生种子重排，超过重试上限用确定性兜底；
 * - 配对候选用 题 id 做题目的固定种子（CC-5），因此同一道题每次展示顺序一致。
 */
internal object LearnSeededShuffle {
    /** 重试上限：超过后改用确定性兜底，避免无限重排。 */
    private const val RETRY_LIMIT = 8

    /** 0..length-1 的一个排列；length >= 2 时必然不是原顺序。 */
    fun permutation(length: Int, seed: String): List<Int> {
        if (length <= 1) return List(length) { it }
        for (attempt in 0 until RETRY_LIMIT) {
            val candidate = fisherYates(length, if (attempt == 0) seed else "$seed#permutation-$attempt")
            if (candidate.indices.any { candidate[it] != it }) return candidate
        }
        return List(length) { (it + 1) % length }
    }

    /** 避开 [forbidden] 判定的显示序列；重试上限后交换前两位兜底。 */
    fun permutationAvoiding(length: Int, seed: String, forbidden: (List<Int>) -> Boolean): List<Int> {
        for (attempt in 0 until RETRY_LIMIT) {
            val candidate = permutation(length, if (attempt == 0) seed else "$seed#avoid-$attempt")
            if (!forbidden(candidate)) return candidate
        }
        return swapFirstTwo(permutation(length, "$seed#avoid-fallback"))
    }

    /** 按种子返回数组的显示顺序副本（不修改入参）；[forbidden] 用于避开某种显示序列。 */
    fun <T> shuffle(items: List<T>, seed: String, forbidden: ((List<T>) -> Boolean)? = null): List<T> {
        if (items.size <= 1) return items.toList()
        val order = if (forbidden == null) {
            permutation(items.size, seed)
        } else {
            permutationAvoiding(items.size, seed) { candidate -> forbidden(candidate.map { items[it] }) }
        }
        return order.map { items[it] }
    }

    /** Fisher–Yates：用种子 PRNG 生成 0..length-1 的一个排列。 */
    private fun fisherYates(length: Int, seed: String): List<Int> {
        val permutation = MutableList(length) { it }
        val random = randomOf(seed)
        for (index in length - 1 downTo 1) {
            val swapIndex = (random() * (index + 1)).toInt()
            val current = permutation[index]
            permutation[index] = permutation[swapIndex]
            permutation[swapIndex] = current
        }
        return permutation
    }

    /** 交换前两位：用于「不等于某个固定序列」类条件的确定性兜底。 */
    private fun swapFirstTwo(values: List<Int>): List<Int> {
        if (values.size < 2) return values
        val result = values.toMutableList()
        val first = result[0]
        result[0] = result[1]
        result[1] = first
        return result
    }

    /** FNV-1a 32 位字符串哈希：种子 → PRNG 初始状态。 */
    private fun hashSeed(seed: String): Int {
        var hash = 0x811c9dc5.toInt()
        for (char in seed) {
            hash = hash xor char.code
            hash *= 0x01000193
        }
        return hash
    }

    /** mulberry32：小而确定的 32 位 PRNG，返回 [0, 1)。 */
    private fun randomOf(seed: String): () -> Double {
        var state = hashSeed(seed)
        return {
            state += 0x6D2B79F5
            val first = state
            var value = (first xor (first ushr 15)) * (first or 1)
            value = value xor (value + ((value xor (value ushr 7)) * (value or 61)))
            ((value xor (value ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0
        }
    }
}
