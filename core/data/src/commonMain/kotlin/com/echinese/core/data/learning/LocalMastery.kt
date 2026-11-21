package com.echinese.core.data.learning

import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/*
 * 本机掌握度：知识点（word:你好、grammar:是字句……）从 0 开始，答对加、答错减；
 * 隔天再答对加得更多（间隔复习的正向权重）。只统计有判分的 answer 事件。
 */

private const val KIND_ANSWER = "answer"
private const val CORRECT_GAIN = 0.25f
private const val SPACED_CORRECT_GAIN = 0.35f
private const val WRONG_PENALTY = 0.2f
private const val MIN_MASTERY = 0f
private const val MAX_MASTERY = 1f

/**
 * 从本机事件算知识点掌握度：knowledge 标签 → 0..1。
 *
 * - 每个知识点从 0 开始；
 * - 答对 +0.25；如果这个知识点上次答对是在设备时区的另一个日历日，这次 +0.35
 *   （「隔天再答对加得更多」；第一次答对没有「上次」，按 +0.25 算）；
 * - 答错 -0.2；每次加减后夹在 0..1。
 *
 * 只统计 `kind = answer` 且有判分结果（[ScoreResult.Graded]）的事件，按发生时间从早到晚累加。
 * 日期按 [zone] 的日历日切分（印尼横跨多个时区，不能用 UTC 固定偏移）。
 */
fun computeMastery(events: List<LearningEvent>, zone: TimeZone): Map<String, Float> {
    val mastery = LinkedHashMap<String, Float>()
    val lastCorrectDay = HashMap<String, LocalDate>()
    events.asSequence()
        .filter { it.kind == KIND_ANSWER && it.result is ScoreResult.Graded && it.knowledge.isNotEmpty() }
        .sortedBy { it.atMs }
        .forEach { event ->
            val graded = event.result as ScoreResult.Graded
            val day = localDateOf(event.atMs, zone)
            event.knowledge.distinct().forEach { knowledge ->
                val before = mastery[knowledge] ?: 0f
                if (graded.correct) {
                    val lastDay = lastCorrectDay[knowledge]
                    val gain = if (lastDay != null && lastDay != day) SPACED_CORRECT_GAIN else CORRECT_GAIN
                    mastery[knowledge] = (before + gain).coerceIn(MIN_MASTERY, MAX_MASTERY)
                    lastCorrectDay[knowledge] = day
                } else {
                    mastery[knowledge] = (before - WRONG_PENALTY).coerceIn(MIN_MASTERY, MAX_MASTERY)
                }
            }
        }
    return mastery
}
