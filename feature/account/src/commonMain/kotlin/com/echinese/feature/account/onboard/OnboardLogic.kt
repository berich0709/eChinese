package com.echinese.feature.account.onboard

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.syllabus.Skill
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.WeeklyPlan
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlin.math.roundToInt

/*
 * 首次使用流程的纯逻辑：P02 目标页与 P04 结果页的不可变状态、日期排期、分数差值、每周计划显示数据。
 * 不依赖 Compose、不读仓库、不读系统时钟：日期一律由调用方传入（设备时区），便于用固定日期做单测。
 */

/** 目标页默认等级（原型 P02 默认 3 级）。 */
internal const val DEFAULT_LEVEL = 3

/** 和契约 Goal.dailyMinutes 的默认值一致。 */
internal const val DEFAULT_DAILY_MINUTES = 10

/**
 * 目标页的每天分钟快捷项（P02）：5–60 共七档。
 * 默认值 10 也在其中；结果页「改成每天 Y 分钟」可能写入 25 这类不在快捷项里的值，
 * 由 [GoalPlanUiState.minuteOptions] 补成选中项，不能回退成 10。
 */
internal val DAILY_MINUTES_OPTIONS: List<Int> = listOf(5, 10, 15, 20, 30, 45, 60)
internal val LEVEL_OPTIONS: List<Int> = (1..9).toList()

/** 目标页「继续」之后跳转的学习 Tab。 */
internal const val LEARN_TAB = "learn"

/** 快速测试播放 id 的来源前缀（AttemptRecorder 据此把作答标成 placement）。 */
internal const val PLACEMENT_PREFIX = "placement:"

/** 结果页分项按考试部分固定顺序显示；考纲里出现未知部分时排在后面。 */
internal val PART_ORDER: List<String> = listOf(
    Skill.LISTENING,
    Skill.READING,
    Skill.WRITING,
    Skill.SPEAKING,
    Skill.TRANSLATION,
)

/** 日期面板里可步进的字段。 */
internal enum class DateField { Year, Month, Day }

/**
 * 目标页的不可变状态（P02）。
 *
 * [levels] 是 repos 考纲的各级概况（词数 / 语法数 / canDo），[examDateMs] 为空表示「还不确定」，
 * [dateDraft] 非空表示日期面板打开。[nowMs] 是进入页面时的时钟快照，用于「还有 N 天」。
 */
internal data class GoalPlanUiState(
    val loaded: Boolean = false,
    val levels: List<SyllabusLevel> = emptyList(),
    val level: Int = DEFAULT_LEVEL,
    val examDateMs: Long? = null,
    val dailyMinutes: Int = DEFAULT_DAILY_MINUTES,
    val nowMs: Long = 0L,
    val dateDraft: LocalDate? = null,
) {
    /** 当前等级在考纲里的概况；考纲还没加载或没有这一级时为 null。 */
    val selectedLevel: SyllabusLevel? get() = levels.firstOrNull { it.level == level }
    val dateSheetOpen: Boolean get() = dateDraft != null

    /**
     * 目标页要显示的分钟选项：七个快捷项；已保存的分钟不在快捷项里（结果页可能写入 25）时
     * 按大小插进去并保持选中，而不是改回默认值。
     */
    val minuteOptions: List<Int>
        get() = if (dailyMinutes > 0 && dailyMinutes !in DAILY_MINUTES_OPTIONS) {
            (DAILY_MINUTES_OPTIONS + dailyMinutes).sorted()
        } else {
            DAILY_MINUTES_OPTIONS
        }
}

/**
 * 考纲与已有目标 → 目标页状态。目标为空（首次使用）时用默认等级 / 10 分钟 / 不选日期；
 * 目标里的日期是 yyyy-MM-dd，按设备时区还原成当天 00:00 的毫秒值，显示交给 i18n/Dates.kt。
 * 已保存的分钟只要为正就保留（可能是结果页写入的 25），由 [GoalPlanUiState.minuteOptions] 补选项。
 */
internal fun goalPlanUiState(
    levels: List<SyllabusLevel>,
    goal: Goal?,
    nowMs: Long,
    zone: TimeZone,
): GoalPlanUiState = GoalPlanUiState(
    loaded = true,
    levels = levels,
    level = goal?.level?.takeIf { it in LEVEL_OPTIONS } ?: DEFAULT_LEVEL,
    examDateMs = goal?.examDate?.let { examDateMsOf(it, zone) },
    dailyMinutes = goal?.dailyMinutes?.takeIf { it > 0 } ?: DEFAULT_DAILY_MINUTES,
    nowMs = nowMs,
)

/** yyyy-MM-dd → 设备时区当天 00:00 的毫秒值；格式不对（旧数据）按没有考试日期处理。 */
internal fun examDateMsOf(value: String, zone: TimeZone): Long? =
    runCatching { LocalDate.parse(value) }.getOrNull()?.atStartOfDayIn(zone)?.toEpochMilliseconds()

internal fun GoalPlanUiState.withLevel(value: Int): GoalPlanUiState =
    if (value == level) this else copy(level = value)

internal fun GoalPlanUiState.withDailyMinutes(value: Int): GoalPlanUiState =
    if (value == dailyMinutes) this else copy(dailyMinutes = value)

/** 点快捷项选日期：把日期写成设备时区当天 00:00 的毫秒值，并关掉日期面板。 */
internal fun GoalPlanUiState.withExamDate(date: LocalDate, zone: TimeZone): GoalPlanUiState =
    copy(examDateMs = date.atStartOfDayIn(zone).toEpochMilliseconds(), dateDraft = null)

/** 打开日期面板：已选日期优先，否则从「今天」开始。 */
internal fun GoalPlanUiState.openDateSheet(nowMs: Long, zone: TimeZone): GoalPlanUiState = copy(
    nowMs = nowMs,
    dateDraft = examDateMs?.let { localDate(it, zone) } ?: localDate(nowMs, zone),
)

internal fun GoalPlanUiState.closeDateSheet(): GoalPlanUiState = copy(dateDraft = null)

internal fun GoalPlanUiState.stepDate(field: DateField, delta: Int): GoalPlanUiState =
    copy(dateDraft = dateDraft?.let { stepDate(it, field, delta) })

/** 确定：把面板里的日期写成当天 00:00（设备时区）的毫秒值，并关闭面板。 */
internal fun GoalPlanUiState.confirmDate(zone: TimeZone): GoalPlanUiState {
    val draft = dateDraft ?: return this
    return copy(examDateMs = draft.atStartOfDayIn(zone).toEpochMilliseconds(), dateDraft = null)
}

/** 「还不确定」：考试日期可选，清掉毫秒值并关闭面板。 */
internal fun GoalPlanUiState.clearDate(): GoalPlanUiState = copy(examDateMs = null, dateDraft = null)

/**
 * 日历步进：月 / 年按日历单位加减，非法日期夹到当月最后一天（1 月 31 日 +1 月 = 2 月 28/29 日）。
 * 每次只走一步，跨月 / 跨年由 LocalDate 处理。
 */
internal fun stepDate(date: LocalDate, field: DateField, delta: Int): LocalDate = when (field) {
    DateField.Year -> date.plus(delta, DateTimeUnit.YEAR)
    DateField.Month -> date.plus(delta, DateTimeUnit.MONTH)
    DateField.Day -> date.plus(delta, DateTimeUnit.DAY)
}

/**
 * 保存用的目标：只改本页的三个字段，保留已有目标里的 startLessonId（做过快速测试后改目标不丢起点）。
 */
internal fun GoalPlanUiState.toGoal(existing: Goal?, zone: TimeZone): Goal {
    val base = existing ?: Goal(level = level, dailyMinutes = dailyMinutes)
    return base.copy(
        level = level,
        examDate = examDateMs?.let { localDate(it, zone).toString() },
        dailyMinutes = dailyMinutes,
    )
}

/** 新版 HSK 全球首考日（docs/research/hsk/HSK考纲结构.md）。 */
internal val FIRST_HSK_EXAM: LocalDate = LocalDate(2026, 12, 13)

/** 之后每年的考试月份（3 / 6 / 9 / 12 月各一场）。 */
internal val HSK_EXAM_MONTHS: List<Int> = listOf(3, 6, 9, 12)

/**
 * 近期 HSK 考试日（P02 的两个快捷项）。
 *
 * 官方考场日历还没接入：首考按 2026-12-13，之后按每年 3 / 6 / 9 / 12 月的第二个周六排期。
 * 这是占位排期，真实日历由内容接口下发后只替换这个函数；界面只依赖「最近两场」。
 */
internal fun upcomingExamDates(today: LocalDate, count: Int = 2): List<LocalDate> {
    if (count <= 0) return emptyList()
    val dates = mutableListOf<LocalDate>()
    if (FIRST_HSK_EXAM > today) dates += FIRST_HSK_EXAM
    var year = maxOf(today.year, FIRST_HSK_EXAM.year + 1)
    while (dates.size < count && year <= today.year + 5) {
        for (month in HSK_EXAM_MONTHS) {
            val date = secondSaturday(year, month)
            if (date > today) dates += date
            if (dates.size >= count) break
        }
        year += 1
    }
    return dates.sorted().take(count)
}

/** 某年某月的第二个周六。 */
internal fun secondSaturday(year: Int, month: Int): LocalDate {
    val first = LocalDate(year, month, 1)
    val offset = (DayOfWeek.SATURDAY.isoDayNumber - first.dayOfWeek.isoDayNumber + DAYS_PER_WEEK) % DAYS_PER_WEEK
    return first.plus(offset + DAYS_PER_WEEK, DateTimeUnit.DAY)
}

private const val DAYS_PER_WEEK = 7

// ── P04 结果与计划 ──

/** 一个考试部分的分数卡：部分（listening / reading …）与 0–100 分。 */
internal data class PartScoreUi(val part: String, val score: Double)

/** 本周计划的显示数据：n 课、分项练习组数、考前预计分数、达不到及格线时需要的每天分钟。 */
internal data class WeekPlanUi(
    val lessons: Int = 0,
    val drills: Int = 0,
    val projectedScore: Int? = null,
    val behind: Boolean = false,
    val requiredDailyMinutes: Int? = null,
)

/** 计划提示里允许的每天分钟上限（契约 WeeklyPlan.requiredDailyMinutes 也是 ≤ 60）。 */
internal const val MAX_PLAN_DAILY_MINUTES = 60

/**
 * 结果页的不可变状态（P04）。[startUnitTitle] / [startLessonTitle] 是起点课所在单元与课名（内容多语言），
 * [gap] 是离及格线还差多少分（已过线为 0，没有及格线为 null）；[dailyMinutes] 是当前目标里的每天分钟，
 * 用于「按每天 n 分钟……」的计划提示。
 */
internal data class PlanResultUiState(
    val loaded: Boolean = false,
    val hasResult: Boolean = false,
    val level: Int = 0,
    val courseId: String = "",
    val startLessonId: String = "",
    val startUnitTitle: LocalizedText = LocalizedText.Empty,
    val startLessonTitle: LocalizedText = LocalizedText.Empty,
    val total: Double = 0.0,
    val totalMax: Double = 0.0,
    val passLine: Double? = null,
    val isEstimate: Boolean = true,
    val parts: List<PartScoreUi> = emptyList(),
    val coverMastered: Int = 0,
    val coverTotal: Int = 0,
    val plan: WeekPlanUi = WeekPlanUi(),
    val dailyMinutes: Int? = null,
) {
    /** 还差多少分及格；已过线 0，没有及格线 null。 */
    val gap: Int? get() = pointsToPass(total, passLine)

    /** 起点课已知（能拼出 CourseLessonRoute）时才让主按钮直接进课。 */
    val hasStartLesson: Boolean get() = courseId.isNotEmpty() && startLessonId.isNotEmpty()
}

/**
 * 计划提示的三个数字：当前每天分钟、考前预计分数、为到及格线需要的每天分钟（已夹到 ≤ 60）。
 * 只有计划明确「到不了及格线」（契约给出 requiredDailyMinutes）且数字齐全时才非空。
 */
internal data class PlanMinutesHint(val dailyMinutes: Int, val projectedScore: Int, val requiredDailyMinutes: Int)

/** 计划到不了及格线时的提示数据；能达到、无法估算或数字缺失时为 null（不编造提示）。 */
internal fun PlanResultUiState.minutesHint(): PlanMinutesHint? {
    val projected = plan.projectedScore ?: return null
    val current = dailyMinutes?.takeIf { it > 0 } ?: return null
    val required = plan.requiredDailyMinutes
        ?.takeIf { it > 0 }
        ?.coerceAtMost(MAX_PLAN_DAILY_MINUTES)
        ?: return null
    return PlanMinutesHint(dailyMinutes = current, projectedScore = projected, requiredDailyMinutes = required)
}

/** 计划提示一行：「按每天 15 分钟，考前约 137 分；每天 20 分钟可到及格线」。 */
internal fun planBehindLine(state: PlanResultUiState, strings: Strings): String? =
    state.minutesHint()?.let {
        strings.format(
            "account.onboard.plan_behind",
            it.dailyMinutes,
            it.projectedScore,
            it.requiredDailyMinutes,
        )
    }

/** 改成需要的每天分钟：「改成每天 20 分钟」；没有提示时为 null。 */
internal fun planChangeMinutesLabel(state: PlanResultUiState, strings: Strings): String? =
    state.minutesHint()?.let {
        strings.format("account.onboard.plan_change_minutes", it.requiredDailyMinutes)
    }

/** 还差分数：及格线 − 当前预计分数，向下取整到 0；及格线未知返回 null。 */
internal fun pointsToPass(total: Double, passLine: Double?): Int? =
    passLine?.let { (it - total).roundToInt().coerceAtLeast(0) }

/** 每周课数 / 分项练习 / 考前预计分数从 WeeklyPlan 取；没有计划时全为 0。 */
internal fun weekPlanUi(plan: WeeklyPlan?): WeekPlanUi = WeekPlanUi(
    lessons = plan?.lessonIds?.size ?: 0,
    drills = plan?.drills?.size ?: 0,
    projectedScore = plan?.projectedScoreAtExam,
    behind = plan?.behind == true,
    requiredDailyMinutes = plan?.requiredDailyMinutes,
)

/** 本周计划一行：「每周 3 课 + 1 组提分练习」；没有排课时提示先复习。 */
internal fun weekLine(plan: WeekPlanUi, strings: Strings): String = when {
    plan.lessons <= 0 -> strings["account.onboard.plan_week_none"]
    plan.drills > 0 -> strings.format("account.onboard.plan_week_drills", plan.lessons, plan.drills)
    else -> strings.format("account.onboard.plan_week", plan.lessons)
}

/** 起点一行：「从 自我介绍 · 你好 开始」；没有课名时隐藏（返回 null）。 */
internal fun planStartLine(state: PlanResultUiState, strings: Strings): String? {
    val lesson = state.startLessonTitle[strings.lang].trim()
    if (lesson.isEmpty()) return null
    val unit = state.startUnitTitle[strings.lang].trim().ifEmpty {
        strings.format("account.onboard.hsk_level", state.level)
    }
    return strings.format("account.onboard.plan_start", unit, lesson)
}

/** 及格线一行：「及格约 180」；考纲还没有及格线时为 null（结果页不显示）。 */
internal fun passLineLine(state: PlanResultUiState, strings: Strings): String? {
    val pass = state.passLine ?: return null
    return strings.format("account.onboard.result_passing", scoreText(pass))
}

/**
 * 差距一行：「还差 84 分 · 估算（官方分值未公布）」。官方分值公布前（[PlanResultUiState.isEstimate]）
 * 必须带「估算」；已过线改为「已达及格线」。没有及格线时只显示估算说明。
 */
internal fun gapLine(state: PlanResultUiState, strings: Strings): String? {
    val gap = state.gap
    if (gap == null) {
        return if (state.isEstimate) strings["account.onboard.result_estimate_note"] else null
    }
    return when {
        gap > 0 && state.isEstimate -> strings.format("account.onboard.result_gap", gap)
        gap > 0 -> strings.format("account.onboard.result_gap_plain", gap)
        state.isEstimate -> strings["account.onboard.result_passed"]
        else -> strings["account.onboard.result_passed_plain"]
    }
}

/** 分数显示：四舍五入到整数（估算分数不展示小数）。 */
internal fun scoreText(value: Double): String = value.roundToInt().toString()

/** 部分名称走文案表；考纲里出现未知部分时退回部分 id，不显示空文本。 */
internal fun partLabel(part: String, strings: Strings): String {
    val key = "account.onboard.part.$part"
    val text = strings[key]
    return if (text == key) part else text
}

/**
 * 快速测试结果 + 起点课信息 → 结果页状态（纯函数，单测直接调用）。
 * [courseId] 是起点课所属的 repos 课程；[dailyMinutes] 是当前目标的每天分钟；
 * [plan] 默认用定级结果里的本周计划，改过每天分钟后由调用方传入重新取到的计划。
 * 考试部分按听 / 读 / 写 / 说 / 译的固定顺序显示，未知部分排在后面。
 */
internal fun planResultState(
    result: PlacementResult,
    courseId: String = "",
    unitTitle: LocalizedText = LocalizedText.Empty,
    lessonTitle: LocalizedText = LocalizedText.Empty,
    dailyMinutes: Int? = null,
    plan: WeeklyPlan? = result.plan,
): PlanResultUiState {
    val estimate = result.estimate
    val parts = estimate.parts
    val ordered = PART_ORDER.filter { it in parts } + parts.keys.filter { it !in PART_ORDER }
    return PlanResultUiState(
        loaded = true,
        hasResult = true,
        level = estimate.level,
        courseId = courseId,
        startLessonId = result.startLessonId,
        startUnitTitle = unitTitle,
        startLessonTitle = lessonTitle,
        total = estimate.total,
        totalMax = estimate.totalMax,
        passLine = estimate.passLine,
        isEstimate = estimate.isEstimate,
        parts = ordered.map { PartScoreUi(part = it, score = parts.getValue(it)) },
        coverMastered = estimate.coverage.words.mastered,
        coverTotal = estimate.coverage.words.total,
        plan = weekPlanUi(plan),
        dailyMinutes = dailyMinutes,
    )
}
