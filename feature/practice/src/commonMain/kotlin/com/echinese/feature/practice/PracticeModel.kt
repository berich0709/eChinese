package com.echinese.feature.practice

import com.echinese.core.data.api.Repositories
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 练习 Tab 的界面状态（不可变）：三个数字都来自仓库，不在这里算业务规则。 */
data class PracticeUiState(
    val dueToday: Int = 0,
    val wrongCount: Int = 0,
    val wordCount: Int = 0,
) {
    /** 今日复习预计用时（每题 25 秒，向上取整到分钟）。 */
    val reviewMinutes: Int get() = estimatedReviewMinutes(dueToday)
}

/**
 * 预计复习分钟数：每题 25 秒，向上取整到分钟；0 项为 0，负数按 0 处理。
 * 用 Long 计算，避免数量异常大时 Int 溢出。
 */
internal fun estimatedReviewMinutes(items: Int): Int {
    val count = items.coerceAtLeast(0)
    if (count == 0) return 0
    return ((count.toLong() * SECONDS_PER_ITEM + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE).toInt()
}

private const val SECONDS_PER_ITEM = 25L
private const val SECONDS_PER_MINUTE = 60L

/**
 * 把三个仓库的数据拼成 [PracticeUiState]：今日复习队列、错题本、生词本。
 * 数量以仓库（服务端）为准，页面只显示，不自行计算复习内容。
 */
class PracticeModel(repos: Repositories) {
    val state: Flow<PracticeUiState> = combine(
        repos.learning.reviewQueue(),
        repos.learning.wrongBook(),
        repos.learning.wordBook(),
    ) { queue, wrong, words ->
        PracticeUiState(
            dueToday = queue.dueToday.size,
            wrongCount = wrong.size,
            wordCount = words.size,
        )
    }
}
