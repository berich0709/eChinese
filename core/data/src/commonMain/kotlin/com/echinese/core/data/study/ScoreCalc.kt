package com.echinese.core.data.study

import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.Coverage
import com.echinese.core.model.study.CoverageCount
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.QtypeRate
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.ScoreSuggestion
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlin.math.roundToInt

/*
 * 预计分数（本机估算，V-04）。
 *
 * 纯函数：不读时钟、不碰数据库，输入是考纲、考点、掌握状态与本机作答。
 * 算法照任务卡（docs/tasks/V-04.md「预计分数」、Q-06）实现：
 * - 覆盖率 = 目标级别及以下的词 / 语法 / 字考点里 mastered 的数量，分母用 [SyllabusLevel]
 *   的 wordCount / grammarCount / charCount（累计到目标级，Q-06 ①）；
 * - 先验 prior = 0.25 + 0.65 ×（词覆盖率与语法覆盖率的平均）；
 * - 每个题型 rate = w × 观察正确率 + (1 − w) × prior，w = n / (n + 20) 且 ≤ 0.6，
 *   n 是该题型最近作答数（最多 20）；覆盖率至少占 40%，没学到的考纲不会被高正确率掩盖（Q-06 ①b）；
 * - 每个部分 0–100 = Σ(题型权重 × rate) / Σ 题型权重 × 100；
 * - 总分 = Σ 部分分 / 100 ×（totalMax / 部分数），四舍五入到整数；
 * - 提分建议 = 权重 ×（1 − rate）最大的题型，10 题，提分 = 该题型 rate +0.1 带来的总分增量。
 *
 * 官方分值与及格线未公布前 [ScoreEstimate.isEstimate] 恒为 true；
 * passLine 为 null 时用总分的 60%（与 docs/sop/07-数据模型.md 一致）。
 */

private const val PRIOR_FLOOR = 0.25
private const val PRIOR_SPAN = 0.65
private const val ATTEMPT_WINDOW = 20

/** 平滑项：w = n / (n + 20)，作答再多也只让观察正确率占一半左右。 */
private const val RATE_SMOOTHING = 20.0
private const val RATE_MAX_WEIGHT = 0.6

private const val SUGGESTED_ITEM_COUNT = 10
private const val SUGGESTED_RATE_GAIN = 0.1
private const val PASS_LINE_RATIO = 0.6

/**
 * 算预计分数。
 *
 * [qtypeOfItem] 是题 id → 题型 id（Q-…）；没有题型的题不参与正确率统计。
 * [states] 里没有记录的考点按未掌握算；[familiar] 已在 [KnowledgeState.mastered] 里体现。
 */
fun computeScoreEstimate(
    level: SyllabusLevel,
    points: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
    attempts: List<Attempt>,
    qtypeOfItem: Map<String, String?>,
    at: String,
): ScoreEstimate {
    val coverage = coverageOf(level, points, states)
    val prior = priorOf(coverage)
    val rates = qtypeRates(level, attempts, qtypeOfItem, prior)
    val partScores = partScores(level, rates)
    val total = totalScore(level, partScores)
    val suggestion = suggestionOf(level, rates, partScores.size)

    return ScoreEstimate(
        level = level.level,
        total = total,
        totalMax = level.totalMax.toDouble(),
        passLine = level.passLine?.toDouble() ?: (PASS_LINE_RATIO * level.totalMax),
        isEstimate = true,
        parts = partScores,
        qtypes = level.examStructure.map { QtypeRate(qtypeId = it.id, rate = rates.getValue(it.id)) },
        coverage = coverage,
        suggestion = suggestion,
        at = at,
    )
}

/** 级别及以下的词 / 语法 / 字考点覆盖率：mastered 按考点算，分母用考纲的累计数量。 */
private fun coverageOf(
    level: SyllabusLevel,
    points: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
): Coverage {
    val scoped = points.filter { it.level <= level.level }.distinctBy { it.id }

    fun count(denominator: Int, predicate: (KnowledgePoint) -> Boolean): CoverageCount {
        val mastered = scoped.filter(predicate).count { states[it.id]?.mastered == true }
        val total = denominator.coerceAtLeast(0)
        // 内容里的考点可能比考纲数量多（演示数据、版本差异）：覆盖率先夹到 100%。
        return CoverageCount(mastered = mastered.coerceAtMost(total), total = total)
    }

    return Coverage(
        words = count(level.wordCount) { it is KnowledgePoint.Word },
        grammar = count(level.grammarCount) { it is KnowledgePoint.Grammar },
        chars = count(level.charCount) { it is KnowledgePoint.Char },
    )
}

private fun ratio(count: CoverageCount): Double =
    if (count.total <= 0) 0.0 else count.mastered.toDouble() / count.total

/** 词与语法覆盖率的平均；两类考点都还没有时用 0。 */
private fun priorOf(coverage: Coverage): Double {
    val word = ratio(coverage.words)
    val grammar = ratio(coverage.grammar)
    return PRIOR_FLOOR + PRIOR_SPAN * (word + grammar) / 2.0
}

/**
 * 每个题型的正确率：只取最近 [ATTEMPT_WINDOW] 次有判分结果的作答；
 * 有作答时与先验按 w = n / (n + 20) 混合（w ≤ 0.6），没有作答时退化为先验。
 *
 * Q-06 ①b：不能只看答对率——学了 3 课、答对率 80% 不该被估到接近满分；
 * 覆盖率（先验）始终占 40% 以上，没学到的考纲不会被高正确率掩盖。
 */
private fun qtypeRates(
    level: SyllabusLevel,
    attempts: List<Attempt>,
    qtypeOfItem: Map<String, String?>,
    prior: Double,
): Map<String, Double> {
    val histories = LinkedHashMap<String, MutableList<Boolean>>()
    // 时间升序后用 takeLast(20)；同一时刻保持传入顺序（sortedBy 稳定）。
    attempts.filter { it.correct != null }.sortedBy { it.atMs }.forEach { attempt ->
        val qtypeId = qtypeOfItem[attempt.itemId] ?: return@forEach
        histories.getOrPut(qtypeId) { mutableListOf() }.add(attempt.correct == true)
    }

    val rates = LinkedHashMap<String, Double>()
    for (qtype in level.examStructure) {
        val history = histories[qtype.id].orEmpty().takeLast(ATTEMPT_WINDOW)
        val count = history.size
        val accuracy = if (count == 0) 0.0 else history.count { it }.toDouble() / count
        val weight = minOf(RATE_MAX_WEIGHT, count / (count + RATE_SMOOTHING))
        rates[qtype.id] = (weight * accuracy + (1.0 - weight) * prior).coerceIn(0.0, 1.0)
    }
    return rates
}

/** 按部分（听 / 读 / 写…）加权平均成 0–100 分；同部分多个题型时按 examWeight 加权。 */
private fun partScores(level: SyllabusLevel, rates: Map<String, Double>): Map<String, Double> {
    val parts = LinkedHashMap<String, Double>()
    for (part in level.examStructure.map { it.part }.distinct()) {
        val qtypes = level.examStructure.filter { it.part == part }
        val weight = qtypes.sumOf { it.examWeight }
        val score = if (weight <= 0.0) {
            0.0
        } else {
            qtypes.sumOf { it.examWeight * rates.getValue(it.id) } / weight * 100.0
        }
        parts[part] = score.coerceIn(0.0, 100.0)
    }
    return parts
}

private fun totalScore(level: SyllabusLevel, parts: Map<String, Double>): Double {
    if (parts.isEmpty() || level.totalMax <= 0) return 0.0
    val averagePart = parts.values.sum() / parts.size
    return (averagePart / 100.0 * level.totalMax).roundToInt().toDouble()
}

/**
 * 最弱题型：examWeight × (1 − rate) 最大（并列取考纲里靠前的）。
 * expectedGain 是把该题型 rate 提高 0.1 后的总分增量。
 */
private fun suggestionOf(
    level: SyllabusLevel,
    rates: Map<String, Double>,
    partCount: Int,
): ScoreSuggestion? {
    if (level.examStructure.isEmpty()) return null
    val weakest = level.examStructure.maxByOrNull { qtype ->
        qtype.examWeight * (1.0 - rates.getValue(qtype.id))
    } ?: return null
    val partWeight = level.examStructure
        .filter { it.part == weakest.part }
        .sumOf { it.examWeight }
    val gain = if (partWeight <= 0.0 || partCount == 0 || level.totalMax <= 0) {
        0.0
    } else {
        // 部分分 +0.1×w/W×100，总分再乘 totalMax / 部分数，化简后如下。
        SUGGESTED_RATE_GAIN * weakest.examWeight / partWeight * level.totalMax / partCount
    }
    return ScoreSuggestion(
        qtypeId = weakest.id,
        itemCount = SUGGESTED_ITEM_COUNT,
        expectedGain = gain,
    )
}
