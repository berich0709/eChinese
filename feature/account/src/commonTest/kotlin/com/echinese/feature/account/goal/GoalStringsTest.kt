package com.echinese.feature.account.goal

import com.echinese.core.designsystem.i18n.problems
import com.echinese.feature.account.login.AccountStrings
import kotlin.test.Test
import kotlin.test.assertTrue

class GoalStringsTest {
    @Test
    fun 目标设置文案三语一致() {
        assertTrue(AccountStrings.problems().isEmpty(), AccountStrings.problems().toString())
    }

    @Test
    fun 目标设置关键文案三种语言都有() {
        val keys = listOf(
            "account.goal.title",
            "account.goal.back",
            "account.goal.purpose.exam",
            "account.goal.purpose.exam_desc",
            "account.goal.purpose.daily",
            "account.goal.purpose.daily_desc",
            "account.goal.level_label",
            "account.goal.level",
            "account.goal.level_range",
            "account.goal.placement",
            "account.goal.date_label",
            "account.goal.date_placeholder",
            "account.goal.daily_label",
            "account.goal.minutes",
            "account.goal.daily.relaxed",
            "account.goal.daily.normal",
            "account.goal.daily.serious",
            "account.goal.daily.intense",
            "account.goal.continue",
            "account.goal.date.title",
            "account.goal.date.year",
            "account.goal.date.month",
            "account.goal.date.day",
            "account.goal.date.confirm",
            "account.goal.date.clear",
            "account.goal.date.minus",
            "account.goal.date.plus",
        )
        keys.forEach { key ->
            assertTrue(AccountStrings.id.containsKey(key), "id 缺少 $key")
            assertTrue(AccountStrings.en.containsKey(key), "en 缺少 $key")
            assertTrue(AccountStrings.zh.containsKey(key), "zh 缺少 $key")
        }
    }
}
