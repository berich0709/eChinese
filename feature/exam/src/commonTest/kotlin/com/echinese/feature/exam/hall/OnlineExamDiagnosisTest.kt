package com.echinese.feature.exam.hall

import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** REQ-024：正式考试 AI 母语诊断报告卡片文案三语一致与错误码映射单测。 */
class OnlineExamDiagnosisTest {

    @Test
    fun examHallStrings三语一致且包含AI诊断全部文案() {
        assertTrue(ExamHallStrings.problems().isEmpty(), ExamHallStrings.problems().toString())
        val required = listOf(
            "exam.hall.online.ai.badge",
            "exam.hall.online.ai.generate",
            "exam.hall.online.ai.disclaimer",
            "exam.hall.online.ai.error_verify",
            "exam.hall.online.ai.error_not_found",
            "exam.hall.online.ai.error_quota",
            "exam.hall.online.ai.error_offline",
        )
        required.forEach { key ->
            assertTrue(ExamHallStrings.id.containsKey(key), "id missing $key")
            assertTrue(ExamHallStrings.en.containsKey(key), "en missing $key")
            assertTrue(ExamHallStrings.zh.containsKey(key), "zh missing $key")
        }
    }

    @Test
    fun 错误码403与404与429与离线映射为友好文案键且控制重试按钮() {
        assertEquals("exam.hall.online.ai.error_verify", examDiagnosisErrorKey(CloudAiErrorKind.EmailVerificationRequired))
        assertEquals("exam.hall.online.ai.error_forbidden", examDiagnosisErrorKey(CloudAiErrorKind.Forbidden))
        assertEquals("exam.hall.online.ai.error_not_found", examDiagnosisErrorKey(CloudAiErrorKind.NotFound))
        assertEquals("exam.hall.online.ai.error_quota", examDiagnosisErrorKey(CloudAiErrorKind.QuotaExceeded))
        assertEquals("exam.hall.online.ai.error_quota", examDiagnosisErrorKey(CloudAiErrorKind.RateLimited))
        assertEquals("exam.hall.online.ai.error_offline", examDiagnosisErrorKey(CloudAiErrorKind.Offline))

        assertFalse(examDiagnosisCanRetry(CloudAiErrorKind.QuotaExceeded))
        assertFalse(examDiagnosisCanRetry(CloudAiErrorKind.NotFound))
        assertFalse(examDiagnosisCanRetry(CloudAiErrorKind.EmailVerificationRequired))
        assertTrue(examDiagnosisCanRetry(CloudAiErrorKind.Offline))
        assertTrue(examDiagnosisCanRetry(CloudAiErrorKind.Unavailable))
    }
}
