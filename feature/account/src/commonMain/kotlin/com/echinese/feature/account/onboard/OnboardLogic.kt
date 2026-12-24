package com.echinese.feature.account.onboard

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.LevelProfiles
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

/*
 * 首次使用流程的纯逻辑：学习目的 → 目标页 → 定级测试 → 结果与推荐课程。
 * 不依赖 Compose、不读仓库、不读系统时钟：日期一律由调用方传入（设备时区），便于用固定日期做单测。
 */

/** 目标页默认等级（原型 P02 默认 3 级）。 */
internal const val DEFAULT_LEVEL = 3

/** 和契约 Goal.dailyMinutes 的默认值一致。 */
internal const val DEFAULT_DAILY_MINUTES = 10

/** 跳过定级测试时写入的当前级别（非考级目的）：按初学者处理。 */
internal const val SKIPPED_PLACEMENT_LEVEL = 1

/** 定级测试的预计用时（分钟）：封面与说明页都显示这一个数字。 */
internal const val PLACEMENT_MINUTES = 8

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

/** 结果页分项按听 / 读 / 写 / 说四条显示；考纲里出现未知部分时排在后面（暂不显示）。 */
internal val PART_ORDER: List<String> = listOf(
    Skill.LISTENING,
    Skill.READING,
    Skill.WRITING,
    Skill.SPEAKING,
    Skill.TRANSLATION,
)

/** 定级结果页固定显示的四项（原型 .four：听 / 读 / 写 / 说）。 */
internal val RESULT_PARTS: List<String> = PART_ORDER.take(4)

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
 * 保存用的目标：只有主目的是考级时才写用户选的级别与考试日期；
 * 职场的 / 日常生活的级别由定级测试决定（这里保留已有级别，新用户先写初学者级别 [SKIPPED_PLACEMENT_LEVEL]），
 * examDate 一律为 null。保留已有目标里的起点课（做过定级后改目标不丢起点）。
 *
 * [zeroBasis] 为 true 时是「完全零基础」分流：跳过定级，级别固定写 [SKIPPED_PLACEMENT_LEVEL]（HSK 1），
 * 也不写考试日期（零基础先看拼音表，不急着定考试目标）。
 */
internal fun GoalPlanUiState.toGoal(
    existing: Goal?,
    zone: TimeZone,
    purposes: List<String>,
    zeroBasis: Boolean = false,
): Goal {
    val needsExam = Purpose.needsHskGoal(purposes)
    val base = existing ?: Goal(level = SKIPPED_PLACEMENT_LEVEL, dailyMinutes = dailyMinutes)
    val targetLevel = when {
        zeroBasis -> SKIPPED_PLACEMENT_LEVEL
        needsExam -> level
        else -> base.level.takeIf { it in LEVEL_OPTIONS } ?: SKIPPED_PLACEMENT_LEVEL
    }
    return base.copy(
        level = targetLevel,
        purposes = purposes.ifEmpty { base.purposes },
        examDate = if (needsExam && !zeroBasis) examDateMs?.let { localDate(it, zone).toString() } else null,
        dailyMinutes = dailyMinutes,
    )
}

/**
 * 定级测试之后写回目标：考级目的的级别是用户选的目标级，不能被测试结果覆盖；
 * 其他目的的级别表示当前水平，按定级结果写；跳过定级（[result] 为 null）按初学者 [SKIPPED_PLACEMENT_LEVEL] 写。
 */
internal fun goalAfterPlacement(goal: Goal, result: PlacementResult?): Goal {
    if (Purpose.needsHskGoal(goal.purposes)) return goal
    val level = result?.estimate?.level?.takeIf { it in LEVEL_OPTIONS } ?: SKIPPED_PLACEMENT_LEVEL
    return if (level == goal.level) goal else goal.copy(level = level)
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

// ── 定级结果与推荐课程 ──

/** 一个考试部分的分数卡：部分（listening / reading …）与 0–100 分。 */
internal data class PartScoreUi(val part: String, val score: Double)

/** 本周计划的显示数据：n 课、分项练习组数。 */
internal data class WeekPlanUi(
    val lessons: Int = 0,
    val drills: Int = 0,
)

/** 分项满分为 100 分（契约 ScoreEstimate.parts）。 */
internal const val FULL_PART_SCORE = 100.0

/**
 * 定级结果页的不可变状态：印章里的级别、听读写说四条、推荐课程（课程名 + 起点课 + 本周计划）。
 * [startUnitTitle] / [startLessonTitle] 是起点课所在单元与课名（内容多语言），[dailyMinutes] 是当前目标里的每天分钟。
 */
internal data class PlacementResultUiState(
    val loaded: Boolean = false,
    val hasResult: Boolean = false,
    /** 「完全零基础」分流：没有定级结果，结果页推荐先看拼音表再上第一课。 */
    val zeroBasis: Boolean = false,
    val primaryPurpose: String = Purpose.EXAM,
    val level: Int = 0,
    /** 这一级能做什么（LevelProfiles 的 canDo）；没有这一级时为空。 */
    val canDo: LocalizedText = LocalizedText.Empty,
    val courseId: String = "",
    val courseTitle: LocalizedText = LocalizedText.Empty,
    val startLessonId: String = "",
    val startUnitTitle: LocalizedText = LocalizedText.Empty,
    val startLessonTitle: LocalizedText = LocalizedText.Empty,
    val parts: List<PartScoreUi> = emptyList(),
    val plan: WeekPlanUi = WeekPlanUi(),
    val dailyMinutes: Int? = null,
) {
    /** 起点课已知（能拼出 CourseLessonRoute）时才让主按钮直接进课。 */
    val hasStartLesson: Boolean get() = courseId.isNotEmpty() && startLessonId.isNotEmpty()

    /** 某一项的 0–100 分；没有这一项时为 0（四条仍然显示）。 */
    fun scoreOf(part: String): Double = parts.firstOrNull { it.part == part }?.score ?: 0.0
}

/** 四条进度条的填充比例（0–1）：百分制 → 0..1。 */
internal fun partFraction(score: Double): Float =
    (score / FULL_PART_SCORE).coerceIn(0.0, 1.0).toFloat()

/** 定级结果里的分项 → 固定四条（听 / 读 / 写 / 说），缺的部分按 0 分显示。 */
internal fun resultParts(scores: Map<String, Double>): List<PartScoreUi> =
    RESULT_PARTS.map { part -> PartScoreUi(part = part, score = scores[part] ?: 0.0) }

/** 每周课数 / 分项练习从 WeeklyPlan 取；没有计划时全为 0。 */
internal fun weekPlanUi(plan: WeeklyPlan?): WeekPlanUi = WeekPlanUi(
    lessons = plan?.lessonIds?.size ?: 0,
    drills = plan?.drills?.size ?: 0,
)

/** 本周计划一行：「每周 3 课 + 1 组提分练习」；没有排课时提示先复习。 */
internal fun weekLine(plan: WeekPlanUi, strings: Strings): String = when {
    plan.lessons <= 0 -> strings["account.onboard.plan_week_none"]
    plan.drills > 0 -> strings.format("account.onboard.plan_week_drills", plan.lessons, plan.drills)
    else -> strings.format("account.onboard.plan_week", plan.lessons)
}

/** 起点一行：「从 自我介绍 · 你好 开始」；没有课名时隐藏（返回 null）。 */
internal fun planStartLine(state: PlacementResultUiState, strings: Strings): String? {
    val lesson = state.startLessonTitle[strings.lang].trim()
    if (lesson.isEmpty()) return null
    val unit = state.startUnitTitle[strings.lang].trim().ifEmpty {
        strings.format("account.onboard.hsk_level", state.level)
    }
    return strings.format("account.onboard.plan_start", unit, lesson)
}

/** 每天分钟一行：「每天 15 分钟」；目标里没有时间时为 null。 */
internal fun planDailyLine(state: PlacementResultUiState, strings: Strings): String? =
    state.dailyMinutes?.takeIf { it > 0 }?.let { strings.format("account.onboard.plan_daily", it) }

/** 四条的短名称（听 / 读 / 写 / 说）：1/4 列宽也放得下；未知部分退回部分 id，不显示空文本。 */
internal fun fourPartLabel(part: String, strings: Strings): String {
    val key = "account.onboard.four.$part"
    val text = strings[key]
    return if (text == key) part else text
}

/**
 * 定级结果 + 推荐课程信息 → 结果页状态（纯函数，单测直接调用）。
 * [courseId] / [courseTitle] 是按目的挑出的推荐课程；[dailyMinutes] 是当前目标的每天分钟；
 * [plan] 默认用定级结果里的本周计划。
 */
internal fun placementResultState(
    result: PlacementResult,
    courseId: String = "",
    courseTitle: LocalizedText = LocalizedText.Empty,
    unitTitle: LocalizedText = LocalizedText.Empty,
    lessonTitle: LocalizedText = LocalizedText.Empty,
    dailyMinutes: Int? = null,
    plan: WeeklyPlan? = result.plan,
    primaryPurpose: String = Purpose.EXAM,
): PlacementResultUiState {
    val estimate = result.estimate
    return PlacementResultUiState(
        loaded = true,
        hasResult = true,
        primaryPurpose = Purpose.normalize(primaryPurpose).ifBlank { Purpose.EXAM },
        level = estimate.level,
        canDo = LevelProfiles.of(estimate.level)?.canDo ?: LocalizedText.Empty,
        courseId = courseId,
        courseTitle = courseTitle,
        startLessonId = result.startLessonId,
        startUnitTitle = unitTitle,
        startLessonTitle = lessonTitle,
        parts = resultParts(estimate.parts),
        plan = weekPlanUi(plan),
        dailyMinutes = dailyMinutes,
    )
}
