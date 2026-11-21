package com.echinese.core.data.study

import com.echinese.core.model.v2.Attempt
import com.echinese.core.model.v2.PaperResult
import com.echinese.core.model.v2.PaperV2

/*
 * 交卷成绩（V-04，纯函数）。
 *
 * 满分按试卷的「部分」平均分（totalMax / 部分数）；每个部分的得分 = 该部分正确率 × 部分满分。
 * 判分结果为 null 的作答不算进正确率分母；不属于试卷任何部分的作答不计分。
 * weakPointIds 取答错次数最多的 3 个考点（同一道题里的重复考点只算一次）。
 */

private const val WEAK_POINT_LIMIT = 3

internal fun computePaperResult(
    paper: PaperV2,
    attempts: List<Attempt>,
    totalMax: Int,
    finishedAt: Long,
): PaperResult {
    val partMax = if (paper.parts.isEmpty()) 0.0 else totalMax.toDouble() / paper.parts.size
    val itemPart = paper.parts
        .flatMap { part -> part.groups.flatMap { group -> group.items }.map { it.id to part.part } }
        .toMap()
    val grouped = attempts.filter { it.correct != null }.groupBy { itemPart[it.itemId] }

    val partScores = LinkedHashMap<String, Double>()
    paper.parts.forEach { part ->
        val judged = grouped[part.part].orEmpty()
        val accuracy = if (judged.isEmpty()) 0.0 else judged.count { it.correct == true }.toDouble() / judged.size
        partScores[part.part] = (partScores[part.part] ?: 0.0) + accuracy * partMax
    }

    return PaperResult(
        paperId = paper.id,
        total = partScores.values.sum(),
        totalMax = totalMax.toDouble(),
        parts = partScores,
        atMs = finishedAt,
        isEstimate = true,
        weakPointIds = weakPointIds(attempts),
    )
}

/** 答错最多的 3 个考点；并列按首次出现的顺序。 */
private fun weakPointIds(attempts: List<Attempt>): List<String> {
    val counts = LinkedHashMap<String, Int>()
    attempts.filter { it.correct == false }.forEach { attempt ->
        attempt.pointIds.distinct().forEach { pointId -> counts[pointId] = (counts[pointId] ?: 0) + 1 }
    }
    return counts.entries.sortedByDescending { it.value }.take(WEAK_POINT_LIMIT).map { it.key }
}
