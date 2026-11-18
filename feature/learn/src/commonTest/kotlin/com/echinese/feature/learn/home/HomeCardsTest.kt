package com.echinese.feature.learn.home

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeCardsTest {
    @Test
    fun 文案三语一致() {
        assertTrue(HomeStrings.problems().isEmpty(), HomeStrings.problems().toString())
    }

    @Test
    fun 今日任务按分钟数计算比例() {
        assertEquals(0.6f, questFraction(minutesToday = 6, dailyGoalMinutes = 10))
        assertEquals(0f, questFraction(minutesToday = 0, dailyGoalMinutes = 10))
    }

    @Test
    fun 目标为零或负数时不会除以零() {
        assertEquals(0f, questFraction(minutesToday = 6, dailyGoalMinutes = 0))
        assertEquals(0f, questFraction(minutesToday = 6, dailyGoalMinutes = -10))
    }

    @Test
    fun 超过目标按百分之百显示() {
        assertEquals(1f, questFraction(minutesToday = 20, dailyGoalMinutes = 10))
    }

    @Test
    fun 负的已完成分钟数按零处理() {
        assertEquals(0f, questFraction(minutesToday = -3, dailyGoalMinutes = 10))
    }
}
