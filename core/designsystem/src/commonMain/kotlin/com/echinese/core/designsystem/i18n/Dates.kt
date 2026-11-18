package com.echinese.core.designsystem.i18n

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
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
