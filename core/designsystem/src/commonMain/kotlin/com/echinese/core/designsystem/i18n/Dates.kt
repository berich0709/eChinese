package com.echinese.core.designsystem.i18n

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/*
 * 日期工具：一律按设备时区算「日历日」（印尼横跨 WIB / WITA / WIT，不能用 UTC，否则跨零点会差一天）。
 * 界面上的日期、「还有 N 天」「N 天前」都走这里，文案在 DesignStrings（ds.date / ds.month.* / ds.days_*）。
 */

fun localDate(epochMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): LocalDate =
    Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone).date

/** 从 [fromMs] 到 [toMs] 相差的日历日数（to 在 from 之前为负）。 */
fun calendarDaysBetween(fromMs: Long, toMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): Int =
    (localDate(toMs, zone).toEpochDays() - localDate(fromMs, zone).toEpochDays()).toInt()

/** 按界面语言格式化日期：id「12 Mar 2027」/ en「Mar 12, 2027」/ zh「2027年3月12日」。 */
fun Strings.formatDate(epochMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val d = localDate(epochMs, zone)
    return format("ds.date", d.day, this["ds.month.${d.month.number}"], d.year)
}

/** 「还有 N 天」；当天或已过为「今天」。 */
fun Strings.formatDaysLeft(days: Int): String = if (days <= 0) this["ds.today"] else format("ds.days_left", days)

/** 「N 天前」；当天为「今天」。 */
fun Strings.formatDaysAgo(days: Int): String = if (days <= 0) this["ds.today"] else format("ds.days_ago", days)

/** 带星期的短日期：id「Sab, 23 Nov」/ en「Sat, Nov 23」/ zh「11月23日 周六」。 */
fun Strings.formatShortDate(epochMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val d = localDate(epochMs, zone)
    return format("ds.date_short", this["ds.weekday.${d.dayOfWeek.isoDayNumber}"], d.day, this["ds.month.${d.month.number}"])
}

/** 24 小时制时刻「09:00」。 */
fun formatClock(epochMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val t = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone)
    return "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
}

/** 倒计时「2 天 14 小时」：超过一天显示天 + 小时，不到一天显示小时 + 分钟，不到一分钟按 1 分钟。 */
fun Strings.formatCountdown(fromMs: Long, toMs: Long): String {
    val minutes = ((toMs - fromMs).coerceAtLeast(0) / 60_000).coerceAtLeast(1)
    val days = minutes / (24 * 60)
    val hours = (minutes / 60) % 24
    return when {
        days > 0 -> format("ds.countdown_dh", days, hours)
        hours > 0 -> format("ds.countdown_hm", hours, minutes % 60)
        else -> format("ds.countdown_m", minutes)
    }
}
