package com.echinese.feature.profile.me

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.study.DaySummary
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.WeeklyReport
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.math.roundToInt

/*
 * 「我的」与周报的纯计算：学习足迹 14 天日历、本周分钟、学会的词、目标 / 课程显示、分享文本。
 * 不读仓库、不读系统时间，单测直接调用；界面只负责把结果画出来。
 */

internal const val DAYS_PER_WEEK = 7

/** 足迹日历的天数（原型 .heat 是 14 格）。 */
internal const val FOOTPRINT_DAYS = 14

/** 没有目标时「一天学够」的兜底分钟数（UserSettings / Goal 的默认值一致）。 */
internal const val DEFAULT_DAILY_MINUTES = 10

/** 考点 id 前缀（core:model 的考纲约定：W- 词 / C- 字 / G- 语法）。 */
private const val WORD_ID_PREFIX = "W-"

/** 足迹日历一格：日期、分钟数与深浅。 */
internal data class FootprintDay(
    val date: LocalDate,
    val minutes: Int = 0,
    val level: FootprintLevel = FootprintLevel.None,
)

/** 周报分享卡 7 天柱状的一根：分钟数与「是不是今天」。 */
internal data class DayBarUi(val minutes: Int = 0, val today: Boolean = false)

/** 足迹格子深浅：没学 / 学了但没达到每日目标 / 达到每日目标。 */
internal enum class FootprintLevel { None, Light, Full }

/**
 * 最近 [dayCount] 天（含今天）的足迹，按日期从早到晚。
 * 缺失 / 格式不对 / 未来的日期按 0 分钟处理；达到当天目标算 [FootprintLevel.Full]，否则 [FootprintLevel.Light]。
 */
internal fun footprintDays(
    days: List<DaySummary>,
    today: LocalDate,
    goalMinutes: Int,
    dayCount: Int = FOOTPRINT_DAYS,
): List<FootprintDay> {
    val count = dayCount.coerceAtLeast(1)
    val start = today.minus(count - 1, DateTimeUnit.DAY)
    val minutesByDate = days.associate { it.date to it.minutes }
    return List(count) { index ->
        val date = start.plus(index, DateTimeUnit.DAY)
        val minutes = minutesByDate[date.toString()]?.coerceAtLeast(0) ?: 0
        FootprintDay(date = date, minutes = minutes, level = footprintLevel(minutes, goalMinutes))
    }
}

/** 一格的深浅：0 分钟为空，达到每日目标为实心，其余为浅色。 */
internal fun footprintLevel(minutes: Int, goalMinutes: Int): FootprintLevel = when {
    minutes <= 0 -> FootprintLevel.None
    minutes >= goalMinutes.coerceAtLeast(1) -> FootprintLevel.Full
    else -> FootprintLevel.Light
}

/** 本周分钟：足迹里不早于 [weekStart] 的格子相加。 */
internal fun weekMinutes(days: List<FootprintDay>, weekStart: LocalDate): Int =
    days.filter { it.date >= weekStart }.sumOf { it.minutes }

/** 学会的词：已掌握（mastered / familiar）的考点里只看词（id 前缀 W-，core:model 的考纲约定）。 */
internal fun wordsLearned(states: Map<String, KnowledgeState>): Int =
    states.values.count { it.mastered && it.pointId.startsWith(WORD_ID_PREFIX) }

/** 「相当于 HSK x」的 x：最新一次预计分数的等级；没有分数时用目标等级；都没有为 0（不显示）。 */
internal fun equivalentLevel(goal: Goal?, estimate: ScoreEstimate?): Int =
    estimate?.level ?: goal?.level ?: 0

/**
 * 本级完成比例：当前级别考纲里的学习考点（词 / 字 / 语法，与书房考纲口径一致）中已掌握的占比。
 * 考纲还没加载或这一级没有考点时返回 null，头部只显示「相当于 HSK x」，不显示假的 0%。
 */
internal fun levelCompletionPercent(points: List<KnowledgePoint>, states: Map<String, KnowledgeState>): Int? {
    val learning = points.filter {
        it is KnowledgePoint.Word || it is KnowledgePoint.Char || it is KnowledgePoint.Grammar
    }
    if (learning.isEmpty()) return null
    val mastered = learning.count { states[it.id]?.mastered == true }
    return (mastered * 100.0 / learning.size).roundToInt().coerceIn(0, 100)
}

/**
 * 头部第二行：「相当于 HSK 3 · 本级完成 42%」。没有等级时返回空串（界面不渲染这一行）；
 * 考纲未加载时只显示等级，不显示假的完成比例。
 */
internal fun headerLevelLine(level: Int, percent: Int?, strings: Strings): String = when {
    level <= 0 -> ""
    percent == null -> strings.format("profile.me.header.equivalent", level)
    else -> strings.format("profile.me.header.level_percent", level, percent.coerceIn(0, 100))
}

/** 学习目的列表（不带主目的标记），用于「我的学习」行；不认识的目的丢掉。 */
internal fun purposeLabels(purposes: List<String>, strings: Strings): String =
    purposes.filter { it in Purpose.ALL }.distinct().take(ME_MAX_PURPOSES)
        .joinToString(" · ") { strings["profile.me.purpose.$it"] }

/**
 * 当前课程：设置里选过的课程优先；没有时按目标等级 + 主目的挑课程路线（与学习首页口径一致）；
 * 都没有时取第一门课程；列表为空返回 null。
 */
internal fun pickCourse(courses: List<CourseSummary>, settingsCourseId: String?, goal: Goal?): CourseSummary? {
    settingsCourseId?.let { id -> courses.firstOrNull { it.id == id }?.let { return it } }
    if (goal == null) return courses.firstOrNull()
    val sameLevel = courses.filter { it.level == goal.level }
    if (sameLevel.isEmpty()) return courses.firstOrNull()
    val purpose = Purpose.primary(goal.purposes)
    return sameLevel.firstOrNull { it.track == purpose }
        ?: sameLevel.firstOrNull { it.track.isBlank() }
        ?: sameLevel.first()
}

/** 本周第一天（周一）的设备时区日历日。 */
internal fun weekStartDate(today: LocalDate): LocalDate =
    today.minus(today.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)

/** ISO 周字符串（2026-W47）里的周次；格式不对时为 null。 */
internal fun weekNumber(week: String): Int? =
    week.substringAfter("-W", "").toIntOrNull()?.takeIf { it in 1..53 }

/** 目标里的考试日期（yyyy-MM-dd）换算成设备时区的当天 0 点；没有或格式不对时为 null。 */
internal fun examDateMs(examDate: String?, zone: TimeZone): Long? =
    examDate?.takeIf { it.isNotBlank() }?.let { value ->
        parseDate(value)?.atStartOfDayIn(zone)?.toEpochMilliseconds()
    }

/** 周报上的名字：服务端给的 displayName 优先，其次账号昵称，最后是「游客」。 */
internal fun reportName(report: WeeklyReport?, accountName: String, strings: Strings): String {
    val fromReport = report?.displayName?.trim().orEmpty()
    return fromReport.ifBlank { accountName.trim().ifBlank { strings["profile.me.guest"] } }
}

/** 本周预计分数变化（周末减周初，四舍五入）。 */
internal fun reportDelta(report: WeeklyReport): Int = (report.scoreTo - report.scoreFrom).roundToInt()

/** 周报的预计分数一行；没有及格线时省掉「及格约 N」。分数都带「估算」字样。 */
internal fun reportScoreLine(report: WeeklyReport, strings: Strings): String {
    val from = roundedScore(report.scoreFrom)
    val to = roundedScore(report.scoreTo)
    val passLine = report.passLine
    return if (passLine != null) {
        strings.format("profile.me.report.score_line", from, to, roundedScore(passLine))
    } else {
        strings.format("profile.me.report.score_line_no_pass", from, to)
    }
}

/**
 * 分享给家长的文本：名字、本周学习天数 / 分钟、新学词数、HSK 等级与预计分数变化（带「估算」），最后是链接。
 * 模板来自 [MeStrings]（三语各一份）；链接为空时去掉结尾空白。
 */
internal fun buildShareText(report: WeeklyReport, accountName: String, strings: Strings): String {
    val text = strings.format(
        "profile.me.share.text",
        reportName(report, accountName, strings),
        report.studyDays.coerceAtLeast(0),
        report.minutes.coerceAtLeast(0),
        report.newWords.coerceAtLeast(0),
        levelText(report.level),
        roundedScore(report.scoreFrom),
        roundedScore(report.scoreTo),
        report.shareUrl.orEmpty(),
    )
    return text.trimEnd()
}

/** HSK 等级：协议范围 1–9；缺失时只写 HSK，不显示 0。 */
internal fun levelText(level: Int): String = level.takeIf { it in 1..9 }?.toString().orEmpty()

/** 分数显示：四舍五入到整数（分享文本与周报都用它，保证同一数字两处一致）。 */
internal fun roundedScore(value: Double): String = value.roundToInt().toString()

/** 带符号的变化量：+46 / -3 / 0。 */
internal fun signedInt(value: Int): String = if (value > 0) "+$value" else value.toString()

/** 周报的 7 天分钟：不足 7 个补 0，多出来的截掉（协议保证 7 个，异常数据也不崩）。 */
internal fun reportBars(dailyMinutes: List<Int>): List<DayBarUi> = List(DAYS_PER_WEEK) { index ->
    DayBarUi(minutes = dailyMinutes.getOrNull(index)?.coerceAtLeast(0) ?: 0)
}

/** 解析 yyyy-MM-dd；格式不对时返回 null，调用方降级（不崩）。 */
private fun parseDate(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()
