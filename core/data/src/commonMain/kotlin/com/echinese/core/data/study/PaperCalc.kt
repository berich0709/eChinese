package com.echinese.core.data.study

import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperContent

/*
 * 交卷成绩（V-04，纯函数）。
 *
 * 满分按试卷的「部分」平均分（totalMax / 部分数）；每个部分的得分 = 该部分正确率 × 部分满分。
 * 判分结果为 null 的作答不算进正确率分母；不属于试卷任何部分的作答不计分。
 * weakPointIds 取答错次数最多的 3 个考点（同一道题里的重复考点只算一次）。
 *
 * Q-06 ⑤：交卷前先给没作答的题补一条 correct = false 的 Attempt（见 [completePaperAttempts]），
 * 模考漏答不再因为「没进分母」而虚高。
 */

private const val WEAK_POINT_LIMIT = 3

internal fun computePaperResult(
    paper: PaperContent,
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

/**
 * Q-06 ⑤：交卷时把试卷里没作答的题补成 correct = false 的 Attempt。
 *
 * 引擎交卷只给「作答过」的题写 Attempt（见 feature:exam 的 PaperSubmit），
 * 漏答的题原本既不进分子也不进分母，成绩会虚高；这里按卷面题数补齐，
 * 考点取题目自己的 allPointIds，来源 = paper、id = 试卷 id，交卷时刻与其它作答一致。
 */
internal fun completePaperAttempts(
    paper: PaperContent,
    attempts: List<Attempt>,
    finishedAt: Long,
): List<Attempt> {
    val answered = attempts.mapTo(HashSet()) { it.itemId }
    val missing = paper.parts
        .flatMap { part -> part.groups.flatMap { group -> group.items } }
        .filter { it.id !in answered }
        .distinctBy { it.id }
        .map { item ->
            Attempt(
                id = "$paper.id:${item.id}:$finishedAt:unanswered",
                atMs = finishedAt,
                itemId = item.id,
                itemVersion = item.version,
                pointIds = item.allPointIds,
                correct = false,
                durationMs = 0,
                context = AttemptContext(source = AttemptSource.PAPER, id = paper.id),
            )
        }
    return attempts + missing
}
