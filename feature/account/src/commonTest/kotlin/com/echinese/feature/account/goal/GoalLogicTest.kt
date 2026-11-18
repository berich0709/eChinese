package com.echinese.feature.account.goal

import com.echinese.core.model.account.LearningGoal
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GoalLogicTest {
    private val jakarta = TimeZone.of("Asia/Jakarta")

    private fun epoch(date: LocalDate, zone: TimeZone = jakarta): Long =
        date.atStartOfDayIn(zone).toEpochMilliseconds()

    @Test
    fun 月末加一个月夹到当月最后一天() {
        assertEquals(LocalDate(2027, 2, 28), stepDate(LocalDate(2027, 1, 31), DateField.Month, 1))
        assertEquals(LocalDate(2027, 2, 28), stepDate(LocalDate(2027, 3, 31), DateField.Month, -1))
    }

    @Test
    fun 闰年二月加减保持合法日期() {
        assertEquals(LocalDate(2028, 2, 29), stepDate(LocalDate(2028, 2, 28), DateField.Day, 1))
        assertEquals(LocalDate(2028, 2, 29), stepDate(LocalDate(2028, 3, 1), DateField.Day, -1))
        assertEquals(LocalDate(2029, 2, 28), stepDate(LocalDate(2028, 2, 29), DateField.Year, 1))
        assertEquals(LocalDate(2028, 3, 29), stepDate(LocalDate(2028, 2, 29), DateField.Month, 1))
    }

    @Test
    fun 备考保存完整的学习目标() {
        val examDate = epoch(LocalDate(2027, 3, 12))
        val state = GoalUiState(
            purpose = PURPOSE_EXAM,
            targetLevel = "HSK 4",
            examDateMs = examDate,
            dailyMinutes = 10,
        )

        val goal = state.toLearningGoal(jakarta)

        assertEquals(
            LearningGoal(
                purpose = PURPOSE_EXAM,
                targetLevel = "HSK 4",
                examDateMs = examDate,
                dailyMinutes = 10,
            ),
            goal,
        )
    }

    @Test
    fun 日常学习不保存等级与考试日期() {
        val state = GoalUiState(
            purpose = PURPOSE_DAILY,
            targetLevel = LEVEL_RANGE,
            examDateMs = epoch(LocalDate(2027, 3, 12)),
            dailyMinutes = 20,
        )

        val goal = state.toLearningGoal(jakarta)

        assertEquals(PURPOSE_DAILY, goal.purpose)
        assertEquals(DEFAULT_TARGET_LEVEL, goal.targetLevel)
        assertNull(goal.examDateMs)
        assertEquals(20, goal.dailyMinutes)
    }

    @Test
    fun 没有目标时用模型默认值() {
        val state = goalUiState(null, nowMs = 0L)

        assertEquals(PURPOSE_EXAM, state.purpose)
        assertEquals(DEFAULT_TARGET_LEVEL, state.targetLevel)
        assertNull(state.examDateMs)
        assertEquals(DEFAULT_DAILY_MINUTES, state.dailyMinutes)
        assertTrue(state.showsExamOptions)
    }

    @Test
    fun 仓库里的日常学习目标回填到草稿() {
        val state = goalUiState(LearningGoal(purpose = PURPOSE_DAILY, dailyMinutes = 15), nowMs = 100L)

        assertEquals(PURPOSE_DAILY, state.purpose)
        assertFalse(state.showsExamOptions)
        assertEquals(15, state.dailyMinutes)
        assertEquals(100L, state.nowMs)
    }

    @Test
    fun 日期面板默认今天并可以确定和清除() {
        val today = LocalDate(2026, 11, 18)
        val state = GoalUiState(nowMs = epoch(today))
            .openDateSheet(nowMs = epoch(today), zone = jakarta)

        assertEquals(today, state.dateDraft)

        val confirmed = state.confirmDate(jakarta)
        assertEquals(epoch(today), confirmed.examDateMs)
        assertNull(confirmed.dateDraft)

        val cleared = confirmed.clearDate()
        assertNull(cleared.examDateMs)
        assertNull(cleared.dateDraft)
    }

    @Test
    fun 日期面板优先显示已选日期并支持步进() {
        val examDate = epoch(LocalDate(2027, 3, 12))
        val state = GoalUiState(examDateMs = examDate, nowMs = epoch(LocalDate(2026, 11, 18)))
            .openDateSheet(nowMs = epoch(LocalDate(2026, 11, 18)), zone = jakarta)

        assertEquals(LocalDate(2027, 3, 12), state.dateDraft)
        assertEquals(LocalDate(2027, 4, 12), state.stepDate(DateField.Month, 1).dateDraft)
    }
}
