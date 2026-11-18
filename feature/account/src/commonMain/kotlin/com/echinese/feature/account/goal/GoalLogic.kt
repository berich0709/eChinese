package com.echinese.feature.account.goal

import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.account.LearningGoal
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus

/*
 * 目标设置页的纯逻辑：不可变状态 + 只做输入到输出的函数，Compose 和仓库都不在这里。
 * 日期加减用 kotlinx-datetime 的日历单位，月末 / 闰年由库自动夹到合法日期；
 * 日期毫秒值统一取设备时区的当天 00:00，展示交给 i18n/Dates.kt。
 */

const val PURPOSE_EXAM = "exam"
const val PURPOSE_DAILY = "daily"

/** 7–9 级在网格里占两格，值本身和接口约定一致（"HSK 7–9"）。 */
const val LEVEL_RANGE = "HSK 7–9"

/** 和 core:model LearningGoal 的默认值保持一致，日常学习不保存用户选的等级时回退到它。 */
val DEFAULT_TARGET_LEVEL: String = LearningGoal().targetLevel
val DEFAULT_DAILY_MINUTES: Int = LearningGoal().dailyMinutes

val LEVEL_OPTIONS: List<String> = (1..6).map { "HSK $it" } + LEVEL_RANGE
val LEVELS_1_TO_4: List<String> = LEVEL_OPTIONS.take(4)
val LEVELS_5_TO_6: List<String> = LEVEL_OPTIONS.subList(4, 6)
val DAILY_MINUTES_OPTIONS: List<Int> = listOf(5, 10, 15, 20)

/** 日期面板里可步进的字段。 */
enum class DateField { Year, Month, Day }

/** 目标设置页的界面状态（不可变）。[dateDraft] 非空表示日期面板打开。 */
internal data class GoalUiState(
    val purpose: String = PURPOSE_EXAM,
    val targetLevel: String = DEFAULT_TARGET_LEVEL,
    val examDateMs: Long? = null,
    val dailyMinutes: Int = DEFAULT_DAILY_MINUTES,
    /** 生成这份状态时的时钟快照，用于「还有 N 天」和日期面板的默认日期。 */
    val nowMs: Long = 0L,
    val dateDraft: LocalDate? = null,
) {
    val showsExamOptions: Boolean get() = purpose == PURPOSE_EXAM
}

/** 仓库里的当前目标（可能还没加载）→ 界面状态。 */
internal fun goalUiState(goal: LearningGoal?, nowMs: Long): GoalUiState = GoalUiState(
    purpose = if (goal?.purpose == PURPOSE_DAILY) PURPOSE_DAILY else PURPOSE_EXAM,
    targetLevel = goal?.targetLevel?.takeIf { it.isNotBlank() } ?: DEFAULT_TARGET_LEVEL,
    examDateMs = goal?.examDateMs,
    dailyMinutes = goal?.dailyMinutes ?: DEFAULT_DAILY_MINUTES,
    nowMs = nowMs,
)

internal fun GoalUiState.withPurpose(value: String): GoalUiState =
    if (value == purpose) this else copy(purpose = if (value == PURPOSE_DAILY) PURPOSE_DAILY else PURPOSE_EXAM)

internal fun GoalUiState.withLevel(value: String): GoalUiState =
    if (value == targetLevel) this else copy(targetLevel = value)

internal fun GoalUiState.withDailyMinutes(value: Int): GoalUiState =
    if (value == dailyMinutes) this else copy(dailyMinutes = value)

/** 打开日期面板：已选日期优先，否则从「今天」开始。 */
internal fun GoalUiState.openDateSheet(nowMs: Long, zone: TimeZone): GoalUiState = copy(
    nowMs = nowMs,
    dateDraft = examDateMs?.let { localDate(it, zone) } ?: localDate(nowMs, zone),
)

internal fun GoalUiState.closeDateSheet(): GoalUiState = copy(dateDraft = null)

internal fun GoalUiState.stepDate(field: DateField, delta: Int): GoalUiState =
    copy(dateDraft = dateDraft?.let { stepDate(it, field, delta) })

/** 确定：把面板里的日期写成当天 00:00（设备时区）的毫秒值，并关闭面板。 */
internal fun GoalUiState.confirmDate(zone: TimeZone): GoalUiState {
    val draft = dateDraft ?: return this
    return copy(examDateMs = draft.atStartOfDayIn(zone).toEpochMilliseconds(), dateDraft = null)
}

/** 清除：考试日期可选，清掉毫秒值并关闭面板。 */
internal fun GoalUiState.clearDate(): GoalUiState = copy(examDateMs = null, dateDraft = null)

/**
 * 日历步进：月 / 年按日历单位加减，非法日期夹到当月最后一天（1 月 31 日 +1 月 = 2 月 28/29 日）。
 * 每次只走一步，不存中间态，跨月 / 跨年由 LocalDate 自己处理。
 */
internal fun stepDate(date: LocalDate, field: DateField, delta: Int): LocalDate = when (field) {
    DateField.Year -> date.plus(delta, DateTimeUnit.YEAR)
    DateField.Month -> date.plus(delta, DateTimeUnit.MONTH)
    DateField.Day -> date.plus(delta, DateTimeUnit.DAY)
}

/**
 * 保存用的目标。日常学习不保存用户选的等级和考试日期：
 * 等级回退到模型默认值（LearningGoal.targetLevel 非空），考试日期置空。
 */
internal fun GoalUiState.toLearningGoal(zone: TimeZone): LearningGoal = if (purpose == PURPOSE_DAILY) {
    LearningGoal(
        purpose = PURPOSE_DAILY,
        targetLevel = DEFAULT_TARGET_LEVEL,
        examDateMs = null,
        dailyMinutes = dailyMinutes,
    )
} else {
    LearningGoal(
        purpose = PURPOSE_EXAM,
        targetLevel = targetLevel,
        examDateMs = examDateMs,
        dailyMinutes = dailyMinutes,
    )
}
