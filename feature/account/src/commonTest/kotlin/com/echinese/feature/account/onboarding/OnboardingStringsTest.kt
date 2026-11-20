package com.echinese.feature.account.onboarding

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertTrue

class OnboardingStringsTest {
    @Test
    fun 欢迎页文案三语一致() {
        assertTrue(OnboardingStrings.problems().isEmpty(), OnboardingStrings.problems().toString())
    }

    @Test
    fun 欢迎页关键文案三种语言都有() {
        val keys = listOf(
            "onboarding.brand",
            "onboarding.brand_mark",
            "onboarding.hero.hanzi",
            "onboarding.hero.pinyin",
            "onboarding.hero.hsk",
            "onboarding.hero.xp",
            "onboarding.hero.skills",
            "onboarding.title",
            "onboarding.subtitle",
            "onboarding.lang_label",
            "onboarding.lang.id",
            "onboarding.lang.en",
            "onboarding.lang.zh",
            "onboarding.start",
        )
        keys.forEach { key ->
            assertTrue(OnboardingStrings.id.containsKey(key), "id 缺少 $key")
            assertTrue(OnboardingStrings.en.containsKey(key), "en 缺少 $key")
            assertTrue(OnboardingStrings.zh.containsKey(key), "zh 缺少 $key")
        }
    }
}
