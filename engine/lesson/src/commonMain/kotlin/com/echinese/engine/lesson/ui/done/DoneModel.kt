package com.echinese.engine.lesson.ui.done

import kotlin.math.roundToInt

private const val WEEK_DAYS = 7

/** 完成页「本课学到的词」最多显示的行数。 */
internal const val MAX_LEARNED_WORDS = 8
private const val MILLIS_PER_SECOND = 1_000L

/**
 * 完成页用时的整秒数。数据异常（finish 早于 start、或没记录时间）时按 0 处理，不把负数画到屏幕上。
 * 完成页的用时从 0 滚到这个秒数，再由 [formatSeconds] 显示成「分:秒」。
 */
internal fun durationSeconds(durationMs: Long): Int =
    (durationMs.coerceAtLeast(0L) / MILLIS_PER_SECOND).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

/**
 * 完成页用时：分:秒。超过一小时也只显示总分钟数，课时一般不会那么长。
 */
internal fun formatDuration(durationMs: Long): String = formatSeconds(durationSeconds(durationMs))

/** 用整秒数格式化成「分:秒」；负数按 0 处理。 */
internal fun formatSeconds(totalSeconds: Int): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

/**
 * 正确率（整数百分比）。没作答时返回 null，完成页据此不显示正确率（原型里只有答过题的课才有这一格）。
 * 百分比四舍五入并夹在 0–100，避免异常计数画出 101%。
 */
internal fun accuracyPercent(correct: Int, answered: Int): Int? {
    if (answered <= 0) return null
    return (correct.coerceAtLeast(0).toFloat() / answered * 100).roundToInt().coerceIn(0, 100)
}

/**
 * 连续天数对应的最近 7 天圆点：最后一天是今天，已有连续天数从右往左点亮。
 * 次数超过 7 时整行点亮（原型里超过一周只显示一周）。
 */
internal fun streakWeek(streakDays: Int): List<Boolean> {
    val filled = streakDays.coerceIn(0, WEEK_DAYS)
    return List(WEEK_DAYS) { index -> index >= WEEK_DAYS - filled }
}
