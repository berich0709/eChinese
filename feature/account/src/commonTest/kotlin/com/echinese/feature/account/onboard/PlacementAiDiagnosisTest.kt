package com.echinese.feature.account.onboard

import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** REQ-023：定级结果页 AI 母语诊断报告卡片文案三语一致与错误分类映射单测。 */
class PlacementAiDiagnosisTest {

    @Test
    fun onboardStrings三语一致且包含AI母语诊断文案() {
        assertTrue(OnboardStrings.problems().isEmpty(), OnboardStrings.problems().toString())
        val keys = listOf(
            "account.onboard.ai.badge",
            "account.onboard.ai.bands",
            "account.onboard.ai.generate",
            "account.onboard.ai.disclaimer",
            "account.onboard.ai.error_quota",
            "account.onboard.ai.error_offline",
        )
        keys.forEach { key ->
            assertTrue(OnboardStrings.id.containsKey(key), "id missing $key")
            assertTrue(OnboardStrings.en.containsKey(key), "en missing $key")
            assertTrue(OnboardStrings.zh.containsKey(key), "zh missing $key")
        }
    }

    @Test
    fun 错误分类映射为友好三语文案键() {
        assertEquals("account.onboard.ai.error_quota", placementAiErrorKey(CloudAiErrorKind.QuotaExceeded))
        assertEquals("account.onboard.ai.error_quota", placementAiErrorKey(CloudAiErrorKind.RateLimited))
        assertEquals("account.onboard.ai.error_forbidden", placementAiErrorKey(CloudAiErrorKind.Forbidden))
        assertEquals("account.onboard.ai.error_offline", placementAiErrorKey(CloudAiErrorKind.Offline))
        assertEquals("account.onboard.ai.error_unavailable", placementAiErrorKey(CloudAiErrorKind.Unavailable))
    }
}
