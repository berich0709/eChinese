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
            "account.onboard.purpose.daily",
            "account.onboard.purpose.daily_hint",
            "account.onboard.purpose.limit",
            "account.onboard.purpose.skip",
            "account.onboard.goal_title",
            "account.onboard.level_title",
            "account.onboard.level_need",
            "account.onboard.level_words",
            "account.onboard.level_by_test",
            "account.onboard.date_title",
            "account.onboard.date_unsure",
            "account.onboard.minutes_title",
            "account.onboard.continue_placement",
            "account.onboard.continue_save",
            "account.onboard.placement.title",
            "account.onboard.placement.minutes",
            "account.onboard.placement.body",
            "account.onboard.placement.note",
            "account.onboard.placement.start",
            "account.onboard.placement.skip",
            "account.onboard.result_done",
            "account.onboard.result_equivalent",
            "account.onboard.result_recommend",
            "account.onboard.result_change_course",
            "account.onboard.four.listening",
            "account.onboard.four.speaking",
            "account.onboard.plan_start",
            "account.onboard.plan_week",
            "account.onboard.plan_week_drills",
            "account.onboard.plan_daily",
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
