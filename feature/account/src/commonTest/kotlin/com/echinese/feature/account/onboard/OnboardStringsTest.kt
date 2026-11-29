package com.echinese.feature.account.onboard

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertTrue

class OnboardStringsTest {
    @Test
    fun 首次使用流程文案三语一致() {
        assertTrue(OnboardStrings.problems().isEmpty(), OnboardStrings.problems().toString())
    }

    @Test
    fun 目标页与结果页的关键文案三种语言都有() {
        val keys = listOf(
            "account.onboard.purpose.title",
            "account.onboard.purpose.subtitle",
            "account.onboard.purpose.exam",
            "account.onboard.purpose.exam_hint",
            "account.onboard.purpose.work",
            "account.onboard.purpose.work_hint",
            "account.onboard.purpose.heritage",
            "account.onboard.purpose.heritage_hint",
            "account.onboard.purpose.limit",
            "account.onboard.goal_title",
            "account.onboard.level_title",
            "account.onboard.level_need",
            "account.onboard.level_words",
            "account.onboard.date_title",
            "account.onboard.date_unsure",
            "account.onboard.minutes_title",
            "account.onboard.continue_test",
            "account.onboard.continue_save",
            "account.onboard.result_title",
            "account.onboard.result_passing",
            "account.onboard.result_gap",
            "account.onboard.plan_title",
            "account.onboard.plan_week",
            "account.onboard.plan_week_drills",
            "account.onboard.plan_projected",
            "account.onboard.plan_behind",
            "account.onboard.plan_change_minutes",
            "account.onboard.start_first",
            "account.onboard.start_learning",
        )
        keys.forEach { key ->
            assertTrue(OnboardStrings.id.containsKey(key), "id 缺少 $key")
            assertTrue(OnboardStrings.en.containsKey(key), "en 缺少 $key")
            assertTrue(OnboardStrings.zh.containsKey(key), "zh 缺少 $key")
        }
    }
}
