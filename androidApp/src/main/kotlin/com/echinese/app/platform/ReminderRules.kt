package com.echinese.app.platform

import java.util.Calendar
import java.util.TimeZone

/**
 * 每日提醒的纯规则（不依赖 Android API，便于 JVM 单测）：
 * [nextTriggerAt] 计算下一次触发时刻——今天设定时间还没到就是今天，已到（含正好现在）则明天。
 *
 * 用 [Calendar] 而不是 java.time：minSdk 24，工程没有开启 core library desugaring。
 * 触发时刻按设备时区的日历日计算，跨 DST / 跨月 / 跨年都由 Calendar 处理。
 */

internal const val MINUTES_PER_DAY = 24 * 60

/** 合法范围 0..1439；越界值收敛到最近端点，避免设置损坏时算出非法时刻。 */
internal fun normalizeMinuteOfDay(minuteOfDay: Int): Int = minuteOfDay.coerceIn(0, MINUTES_PER_DAY - 1)

/** 下一次触发时刻（epoch ms）。[minuteOfDay] 是设备时区当天的第几分钟（0 = 00:00）。 */
internal fun nextTriggerAt(
    nowMs: Long,
    minuteOfDay: Int,
    timeZone: TimeZone = TimeZone.getDefault(),
): Long {
    val minute = normalizeMinuteOfDay(minuteOfDay)
    val calendar = Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, minute / 60)
        set(Calendar.MINUTE, minute % 60)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    // 正好等于当前时刻也算「今天已过」：立即响一次没有意义，排到明天。
    if (calendar.timeInMillis <= nowMs) calendar.add(Calendar.DAY_OF_YEAR, 1)
    return calendar.timeInMillis
}
