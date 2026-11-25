package com.echinese.core.data.study

import com.echinese.core.model.study.Attempt
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.DaySummary
import com.echinese.core.model.study.Goal
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.time.Instant

/*
 * 日期、每日汇总、周计划、周报的纯逻辑（V-04）。
 *
 * 日期一律是设备时区的日历日（印尼横跨 WIB / WITA / WIT，不能用 UTC 固定偏移）；
 * 周用 ISO 周（周一开头，2026-W47）。所有函数接收 [TimeZone] / 时间戳，不读系统时钟，
 * 便于用固定时区做跨零点测试；数据库与 Flow 在 LocalStudyRepository 里。
 */

internal const val SHARE_URL_PREFIX = "https://echinese.app/share/weekly/"
internal const val DEFAULT_PASS_RATE = 0.6

private const val MS_PER_MINUTE = 60_000L
private const val MAX_RANGE_DAYS = 3_660

/** 计划倒推（Q-06 ③）。 */
private const val PROJECTED_SCORE_RATIO = 0.85
private const val DAILY_MINUTE_SHARE = 0.6
private const val MINUTES_PER_WEEK = 7
private const val DAILY_MINUTES_STEP = 5
private const val MAX_REQUIRED_DAILY_MINUTES = 60
private const val DEFAULT_LESSON_MINUTES = 20
private const val DEFAULT_DAILY_MINUTES = 10

/** 一次环节完成（用于每日汇总里的「当天完成的环节所属的课数」）。 */
@Serializable
internal data class SectionCompletion(
    val lessonId: String,
    val sectionKind: String,
    val atMs: Long,
)

internal fun localDateOf(epochMs: Long, zone: TimeZone): LocalDate =
    Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone).date

internal fun localDateString(epochMs: Long, zone: TimeZone): String =
    localDateOf(epochMs, zone).toString()

/** 日历日序列，含两端；from 在 to 之后时为空。 */
internal fun dateRange(from: LocalDate, to: LocalDate): List<LocalDate> {
    val days = (to.toEpochDays() - from.toEpochDays()).toInt()
    if (days < 0) return emptyList()
    // 防御异常入参导致一次分配过大的列表；正常界面最多取一年。
    if (days > MAX_RANGE_DAYS) return emptyList()
    return (0..days).map { from.plus(it, DateTimeUnit.DAY) }
}

/** ISO 周字符串，如 2026-W47；跨年时用 ISO 的周所属年（2027-01-01 是 2026-W53）。 */
internal fun isoWeekOf(date: LocalDate): String {
    // ISO 周按「这一周的周四属于哪一年、第几周」编号。
    val thursday = date.plus(4 - date.dayOfWeek.isoDayNumber, DateTimeUnit.DAY)
    val week = (thursday.dayOfYear - 1) / 7 + 1
    return "${thursday.year}-W${week.toString().padStart(2, '0')}"
}

/** ISO 周的周一；格式不对或该周不存在时返回 null。 */
internal fun isoWeekStart(week: String): LocalDate? {
    val year = week.substringBefore("-W", "").toIntOrNull() ?: return null
    val weekNo = week.substringAfter("-W", "").toIntOrNull() ?: return null
    if (year !in 1..9999 || weekNo !in 1..53) return null
    val jan4 = LocalDate(year, 1, 4)
    val firstMonday = jan4.minus(jan4.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
    val start = firstMonday.plus((weekNo - 1) * 7, DateTimeUnit.DAY)
    val actual = isoWeekOf(start)
    return start.takeIf {
        actual.substringBefore("-W").toIntOrNull() == year &&
            actual.substringAfter("-W").toIntOrNull() == weekNo
    }
}

internal fun weekContains(week: String, date: LocalDate): Boolean =
    isoWeekStart(week)?.let { start -> date in start..start.plus(6, DateTimeUnit.DAY) } == true

internal fun passLineOf(level: SyllabusLevel?): Double? =
    level?.let { it.passLine?.toDouble() ?: DEFAULT_PASS_RATE * it.totalMax }

/** 当日分钟：当天 durationMs 之和向上取整；没有作答为 0。 */
internal fun minutesFor(attempts: List<Attempt>): Int {
    val totalMs = attempts.sumOf { it.durationMs.coerceAtLeast(0L) }
    return ((totalMs + MS_PER_MINUTE - 1) / MS_PER_MINUTE).toInt()
}

/**
 * 每日汇总：按设备时区的日历日聚合作答与环节完成，含两端日期（没有活动的日子也返回 0）。
 * streakDays 从今天（今天没学则从昨天）往前数「有作答或完成环节」的连续天数。
 */
internal fun buildDailySummaries(
    from: LocalDate,
    to: LocalDate,
    attempts: List<Attempt>,
    completions: List<SectionCompletion>,
    today: LocalDate,
    zone: TimeZone,
): DailySummaries {
    val attemptsByDay = attempts.groupBy { localDateOf(it.atMs, zone) }
    val lessonsByDay = completions
        .groupBy { localDateOf(it.atMs, zone) }
        .mapValues { (_, values) -> values.map { it.lessonId }.toSet() }
    val activeDays = attemptsByDay.keys + lessonsByDay.keys

    val days = dateRange(from, to).map { date ->
        val dayAttempts = attemptsByDay[date].orEmpty()
        DaySummary(
            date = date.toString(),
            minutes = minutesFor(dayAttempts),
            lessons = lessonsByDay[date]?.size ?: 0,
            attempts = dayAttempts.size,
            streakExtended = date in activeDays,
        )
    }
    return DailySummaries(streakDays = streakLength(activeDays, today), days = days)
}

/** 从今天（今天没学则从昨天）往前数连续有活动的天数。 */
private fun streakLength(activeDays: Set<LocalDate>, today: LocalDate): Int {
    var day = if (today in activeDays) today else today.minus(1, DateTimeUnit.DAY)
    var streak = 0
    while (day in activeDays) {
        streak += 1
        day = day.minus(1, DateTimeUnit.DAY)
    }
    return streak
}

/**
 * 本周计划（Q-06 ③ 按及格线倒推）：
 * - 考试日期到今天的周数（至少 1）→ 剩余课数 / 周数向上取整 = 本周课数，
 *   但不超过每天可支配时间带来的上限：floor(dailyMinutes × 7 × 0.6 / 平均每课分钟)（至少 1）；
 * - lessonIds 取从 startLessonId 开始、还没完成的课里本周该学的前几课；
 * - 完成比例 f = min(1, 本周课数 × 周数 / 剩余课数)；
 *   projectedScoreAtExam = 当前 + (0.85 × totalMax − 当前) × f，取整且不超过 totalMax；
 * - projected 到不了及格线时，requiredDailyMinutes = 每天需要学多少分钟（5 的倍数，最多 60），
 *   否则为 null；没有考纲及格线时用 totalMax 的 60%；
 * - behind = 本周已完成课数 < 本周课数 × 已过天数 / 7。
 *
 * [currentScore] 为 null（没有目标 / 没有考纲）时 projectedScoreAtExam 为 null。
 */
internal fun buildWeeklyPlan(
    today: LocalDate,
    goal: Goal?,
    outline: CourseOutline?,
    progress: Map<String, LessonProgress>,
    currentScore: Int?,
    totalMax: Int,
    passLine: Double? = null,
    zone: TimeZone,
): WeeklyPlan {
    val allLessons = outline?.units.orEmpty()
        .sortedBy { it.order }
        .flatMap { unit -> unit.lessons.sortedBy { it.order } }
    val startIndex = goal?.startLessonId
        ?.let { id -> allLessons.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
        ?: 0
    val remaining = allLessons.drop(startIndex)
        .filter { progress[it.id]?.state != LessonStatus.DONE }

    val examDate = goal?.examDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val daysToExam = examDate?.let { it.toEpochDays() - today.toEpochDays() }
    val weeks = if (daysToExam == null) 1 else maxOf(1, ceil(daysToExam / 7.0).toInt())
    val dailyMinutes = goal?.dailyMinutes?.takeIf { it > 0 } ?: DEFAULT_DAILY_MINUTES
    val lessonMinutes = averageLessonMinutes(remaining)
    val weeklyTimeCap = maxOf(
        1,
        (dailyMinutes * MINUTES_PER_WEEK * DAILY_MINUTE_SHARE / lessonMinutes).toInt(),
    )
    val targetThisWeek = if (remaining.isEmpty()) {
        0
    } else {
        minOf(ceil(remaining.size.toDouble() / weeks).toInt(), weeklyTimeCap)
    }

    val weekStart = isoWeekStart(isoWeekOf(today)) ?: today
    val weekEnd = weekStart.plus(6, DateTimeUnit.DAY)
    val completedThisWeek = allLessons.count { lesson ->
        val completedAt = progress[lesson.id]?.completedAt ?: return@count false
        localDateOf(completedAt, zone) in weekStart..weekEnd
    }
    val elapsedDays = today.dayOfWeek.isoDayNumber
    val behind = completedThisWeek.toDouble() < targetThisWeek.toDouble() * elapsedDays / 7.0
    val projected = currentScore?.let { score ->
        val fraction = if (remaining.isEmpty()) {
            1.0
        } else {
            minOf(1.0, targetThisWeek.toDouble() * weeks / remaining.size)
        }
        val fullScore = PROJECTED_SCORE_RATIO * totalMax
        (score + (fullScore - score) * fraction)
            .roundToInt()
            .coerceIn(0, totalMax.coerceAtLeast(0))
    }
    val pass = passLine ?: (DEFAULT_PASS_RATE * totalMax)
    val requiredDailyMinutes = if (projected != null && projected < pass) {
        requiredMinutesToPass(
            current = currentScore ?: 0,
            totalMax = totalMax,
            passLine = pass,
            remainingLessons = remaining.size,
            weeks = weeks,
            lessonMinutes = lessonMinutes,
        )
    } else {
        null
    }

    return WeeklyPlan(
        week = isoWeekOf(today),
        lessonIds = remaining.take(targetThisWeek).map { it.id },
        projectedScoreAtExam = projected,
        behind = behind,
        requiredDailyMinutes = requiredDailyMinutes,
    )
}

/** 剩余课的平均每课分钟：先用课时的 estMinutes，缺失时用各环节 estMinutes 之和，再缺失给默认值。 */
private fun averageLessonMinutes(lessons: List<LessonOutline>): Double {
    val minutes = lessons.map { lesson ->
        lesson.estMinutes.takeIf { it > 0 }
            ?: lesson.sections.sumOf { it.estMinutes }
    }.filter { it > 0 }
    return if (minutes.isEmpty()) DEFAULT_LESSON_MINUTES.toDouble() else minutes.average()
}

/**
 * 到及格线还差多少：f 是 projected 要走的完成比例（0–1），需要的每周课数
 * = ceil(f × 剩余课数 / 周数)，再反推每天分钟（上限 60，取 5 的倍数）。
 * 连 0.85 × totalMax 都追不上及格线时直接给上限 60；没有剩余课时无法靠计划提分，返回 null。
 */
private fun requiredMinutesToPass(
    current: Int,
    totalMax: Int,
    passLine: Double,
    remainingLessons: Int,
    weeks: Int,
    lessonMinutes: Double,
): Int? {
    if (remainingLessons <= 0 || totalMax <= 0) return null
    val fullScore = PROJECTED_SCORE_RATIO * totalMax
    if (fullScore <= current) return MAX_REQUIRED_DAILY_MINUTES
    val fraction = (passLine - current) / (fullScore - current)
    if (fraction > 1.0) return MAX_REQUIRED_DAILY_MINUTES
    val lessonsNeeded = ceil(fraction * remainingLessons / weeks).toInt().coerceAtLeast(1)
    val minutes = ceil(lessonsNeeded * lessonMinutes / (MINUTES_PER_WEEK * DAILY_MINUTE_SHARE)).toInt()
    val stepped = ((minutes + DAILY_MINUTES_STEP - 1) / DAILY_MINUTES_STEP) * DAILY_MINUTES_STEP
    return stepped.coerceIn(DAILY_MINUTES_STEP, MAX_REQUIRED_DAILY_MINUTES)
}

/**
 * 周报：学习天数、分钟、本周首次掌握的词、周初 / 周末预计分数快照、7 天分钟。
 * [snapshots] 是本周内（外加周一前一天）的预计分数快照（yyyy-MM-dd → ScoreEstimate）；
 * scoreFrom 优先取周一前一天的快照（B-22），scoreTo 只取本周最后一天。
 * newWords 用「周初状态未掌握、周末状态已掌握」的词数；familiar 的词周初就掌握，不算新学。
 */
internal fun buildWeeklyReport(
    week: String,
    goal: Goal?,
    level: SyllabusLevel?,
    points: List<KnowledgePoint>,
    attempts: List<Attempt>,
    completions: List<SectionCompletion>,
    familiar: Set<String>,
    snapshots: Map<String, ScoreEstimate>,
    nowMs: Long,
    zone: TimeZone,
): WeeklyReport {
    val targetLevel = goal?.level ?: level?.level ?: 0
    val start = isoWeekStart(week)
        ?: return WeeklyReport(
            week = week,
            level = targetLevel,
            passLine = passLineOf(level),
            shareUrl = SHARE_URL_PREFIX + week,
        )
    val end = start.plus(6, DateTimeUnit.DAY)
    val dates = dateRange(start, end)
    val attemptsByDay = attempts.groupBy { localDateOf(it.atMs, zone) }
    val completionDays = completions.map { localDateOf(it.atMs, zone) }.toSet()
    val dailyMinutes = dates.map { minutesFor(attemptsByDay[it].orEmpty()) }
    val studyDays = dates.count { day ->
        attemptsByDay[day].orEmpty().isNotEmpty() || day in completionDays
    }

    val startMs = start.atStartOfDayIn(zone).toEpochMilliseconds()
    val endExclusiveMs = end.plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone).toEpochMilliseconds()
    val startStates = knowledgeStates(attempts.filter { it.atMs < startMs }, familiar, nowMs)
    val endStates = knowledgeStates(attempts.filter { it.atMs < endExclusiveMs }, familiar, nowMs)
    val newWords = points
        .filterIsInstance<KnowledgePoint.Word>()
        .filter { it.level <= targetLevel }
        .distinctBy { it.id }
        .count { word ->
            endStates[word.id]?.mastered == true && startStates[word.id]?.mastered != true
        }

    val weekDates = dates.map { it.toString() }
    val weekSnapshots = snapshots.filterKeys { it in weekDates }.toSortedMap()
    // B-22：周一当天的快照就是今天的，不能当基线；优先用周一前一天（周日）的快照。
    // 没有前一天快照时退回周一快照，再退回本周第一条；scoreTo 仍只从本周取。
    val scoreFrom = snapshots[start.minus(1, DateTimeUnit.DAY).toString()]?.total
        ?: weekSnapshots[start.toString()]?.total
        ?: weekSnapshots.values.firstOrNull()?.total
        ?: 0.0
    // Q-06 ②：scoreTo 用本周最后一天（最新）的快照，而不是只认周日那一天。
    val scoreTo = weekSnapshots.values.lastOrNull()?.total ?: 0.0

    return WeeklyReport(
        week = week,
        level = targetLevel,
        studyDays = studyDays,
        minutes = dailyMinutes.sum(),
        newWords = newWords,
        scoreFrom = scoreFrom,
        scoreTo = scoreTo,
        passLine = passLineOf(level),
        dailyMinutes = dailyMinutes,
        shareUrl = SHARE_URL_PREFIX + week,
    )
}
