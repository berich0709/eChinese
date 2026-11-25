package com.echinese.feature.profile.me

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.study.DaySummary
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.WeeklyReport
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.math.roundToInt

/*
 * P24 / P25 的纯计算：7 天柱状、8 周曲线、周次、分享文本。
 * 不读仓库、不读系统时间，单测直接调用；界面只负责把结果画出来。
 */

internal const val DAYS_PER_WEEK = 7

/**
 * 本周 7 根柱：把 [DailySummaries.days]（周一到今天）按日期放进 7 格，未来 / 缺失的天为 0。
 * [todayIndex] 是今天的下标（0 = 周一）；不在 0–6 时没有「今天」。
 */
internal fun weekBars(days: List<DaySummary>, weekStart: LocalDate, todayIndex: Int?): List<DayBarUi> {
    val minutes = IntArray(DAYS_PER_WEEK)
    days.forEach { day ->
        val date = parseDate(day.date) ?: return@forEach
        val index = (date.toEpochDays() - weekStart.toEpochDays()).toInt()
        if (index in 0 until DAYS_PER_WEEK) minutes[index] = day.minutes.coerceAtLeast(0)
    }
    val highlight = todayIndex?.takeIf { it in 0 until DAYS_PER_WEEK }
    return List(DAYS_PER_WEEK) { index ->
        DayBarUi(minutes = minutes[index], today = index == highlight)
    }
}

/** 周报的 7 天分钟：不足 7 个补 0，多出来的截掉（协议保证 7 个，异常数据也不崩）。 */
internal fun reportBars(dailyMinutes: List<Int>): List<DayBarUi> = List(DAYS_PER_WEEK) { index ->
    DayBarUi(minutes = dailyMinutes.getOrNull(index)?.coerceAtLeast(0) ?: 0)
}

/**
 * 近 8 周曲线：日期映射到 0–1 的横轴，预计分数映射到 0–totalMax 的纵轴（与 P21 详情页一致）。
 * 不在 [from, to] 内的快照跳过；[totalMax] 非法时用序列里的最高分兜底，避免除零。
 * 及格线取最后一个带及格线的快照；首尾差不足两个点时为空。
 */
internal fun curveUi(history: List<ScoreEstimate>, from: LocalDate, to: LocalDate): ScoreCurveUi {
    val span = (to.toEpochDays() - from.toEpochDays()).toInt().coerceAtLeast(1)
    val fallbackMax = history.maxOfOrNull { it.total }?.takeIf { it > 0.0 } ?: 1.0
    val max = history.maxOfOrNull { it.totalMax }?.takeIf { it > 0.0 } ?: fallbackMax
    val points = history.mapNotNull { estimate ->
        val date = parseDate(estimate.at) ?: return@mapNotNull null
        if (date < from || date > to) return@mapNotNull null
        val x = ((date.toEpochDays() - from.toEpochDays()).toFloat() / span).coerceIn(0f, 1f)
        val y = (estimate.total / max).toFloat().coerceIn(0f, 1f)
        CurvePoint(x = x, y = y, total = estimate.total)
    }.sortedBy { it.x }
    val passLine = history.lastOrNull { it.passLine != null }?.passLine
    val passFraction = passLine?.let { pass -> (pass / max).toFloat().coerceIn(0f, 1f) }
    val delta = if (points.size >= 2) (points.last().total - points.first().total).roundToInt() else null
    return ScoreCurveUi(
        points = points,
        passFraction = passFraction,
        passLine = passLine?.roundToInt(),
        delta = delta,
    )
}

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

private fun parseDate(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()
