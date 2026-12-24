package com.echinese.feature.account.login

import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.account.Session
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.account.login.providers.EmailProvider
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * REQ-017 登录页恢复流程单测：
 * - AccountRecoveryStrings 三语键 100% 匹配；
 * - 凭重置码设新密码校验与错误映射；
 * - 手机号登录拦截 ACCOUNT_DELETION_PENDING → 弹确认卡片 → cancel-and-sign-in 恢复登录；
 * - 无需登录凭邮件 token 撤销账号注销申请。
 */
class AccountRecoveryFlowTest {
    @BeforeTest
    fun resetBefore() = LoginFlow.clearOptionsCacheForTest()

    @AfterTest
    fun resetAfter() = LoginFlow.clearOptionsCacheForTest()

    @Test
    fun 账号恢复三语文案表键完全一致() {
        assertTrue(AccountRecoveryStrings.problems().isEmpty(), AccountRecoveryStrings.problems().toString())
    }

    @Test
    fun 凭重置码重置密码校验与错误映射完整() = runTest {
        val clock = FakeClock()
        val auth = MockAuthApi(clock)
        val account = MockAccountRepository(clock)
        val recovery = AccountRecoveryFlow(account, auth)

        recovery.openResetPassword()
        assertEquals(RecoverySheet.ResetPassword, recovery.state.value.sheet)

        // 空 token
        assertFalse(recovery.submitResetPassword())
        assertEquals(AccountRecoveryFlow.ERR_RESET_TOKEN_REQUIRED, recovery.state.value.errorKey)

        // 密码过短
        recovery.onResetTokenChange("reset-tok-123")
        recovery.onResetNewPasswordChange("short")
        recovery.onResetConfirmPasswordChange("short")
        assertFalse(recovery.submitResetPassword())
        assertEquals(AccountRecoveryFlow.ERR_RESET_PASSWORD_WEAK, recovery.state.value.errorKey)

        // 两次密码不一致
        recovery.onResetNewPasswordChange("new-password-1234")
        recovery.onResetConfirmPasswordChange("other-password-12")
        assertFalse(recovery.submitResetPassword())
        assertEquals(AccountRecoveryFlow.ERR_RESET_PASSWORD_MISMATCH, recovery.state.value.errorKey)

        // 无效 token 映射
        recovery.onResetTokenChange("invalid")
        recovery.onResetConfirmPasswordChange("new-password-1234")
        assertFalse(recovery.submitResetPassword())
        assertEquals(AccountRecoveryFlow.ERR_RESET_TOKEN_INVALID, recovery.state.value.errorKey)

        // 有效 token 成功重置并关闭面板
        recovery.onResetTokenChange("valid-reset-token-123")
        assertTrue(recovery.submitResetPassword())
        assertNull(recovery.state.value.sheet)
        assertEquals(AccountRecoveryFlow.TOAST_RESET_DONE, recovery.state.value.toastKey)
    }

    @Test
    fun 手机号登录遇冷静期拦截并确认撤销注销直接恢复登录() = runTest {
        val clock = FakeClock()
        val auth = MockAuthApi(clock)
        val account = MockAccountRepository(clock)
        val recovery = AccountRecoveryFlow(account, auth)
        val flow = LoginFlow(
            reason = "save_progress",
            account = account,
            providers = listOf(EmailProvider(auth)),
            authApi = auth,
            onDeletionPending = recovery::showPendingDeletion,
        )

        val expectedSession = Session(
            userId = "u-phone-628123456789",
            displayName = "Learner 6789",
            accessToken = "restored.sig",
            phoneNumber = "+628123456789",
        )
        auth.seedPendingPhoneDeletionForTest(
            phoneNumber = "+628123456789",
            session = expectedSession,
            cancelToken = "cancel-token-123456789012345678901234",
            dueAt = "2027-01-20T00:00:00.000Z",
        )

        flow.loadLoginOptions()
        flow.setChannel(LoginChannel.Phone)
        flow.onCountryCodeChange("+62")
        flow.onPhoneLocalChange("08123456789")
        assertTrue(flow.sendPhoneOtp())
        flow.onOtpCodeChange("123456")

        // 命中 403 ACCOUNT_DELETION_PENDING：登录未完成，冷静期确认卡弹出
        assertFalse(flow.verifyPhoneOtp())
        assertNull(account.session.value)
        assertNotNull(recovery.state.value.pendingDeletion)
        assertEquals("2027-01-20T00:00:00.000Z", recovery.state.value.pendingDeletion?.dueAt)

        // 用户确认撤销注销并恢复登录 → 直接拿到 Session 写入 AccountRepository
        assertTrue(recovery.confirmCancelDeletionAndSignIn())
        assertNull(recovery.state.value.pendingDeletion)
        assertEquals("u-phone-628123456789", account.session.value?.userId)
        assertEquals("restored.sig", account.session.value?.accessToken)
    }

    @Test
    fun 无需登录凭邮件token撤销账号注销申请与错误映射() = runTest {
        val clock = FakeClock()
        val auth = MockAuthApi(clock)
        val account = MockAccountRepository(clock)
        val recovery = AccountRecoveryFlow(account, auth)

        recovery.openCancelDeletion()
        assertEquals(RecoverySheet.CancelDeletion, recovery.state.value.sheet)

        // 长度不足 16
        recovery.onCancelDeletionTokenChange("short-token")
        assertFalse(recovery.submitCancelDeletion())
        assertEquals(AccountRecoveryFlow.ERR_CANCEL_TOKEN_SHORT, recovery.state.value.errorKey)

        // 无效 token → 404 invalid_deletion_token
        recovery.onCancelDeletionTokenChange("invalid-deletion-token")
        assertFalse(recovery.submitCancelDeletion())
        assertEquals(AccountRecoveryFlow.ERR_CANCEL_TOKEN_INVALID, recovery.state.value.errorKey)

        // 冷静期已过 → 409 deletion_not_pending
        recovery.onCancelDeletionTokenChange("expired-deletion-token-12345")
        assertFalse(recovery.submitCancelDeletion())
        assertEquals(AccountRecoveryFlow.ERR_CANCEL_NOT_PENDING, recovery.state.value.errorKey)

        // 正常撤回
        recovery.onCancelDeletionTokenChange("valid-mail-cancel-token-12345")
        assertTrue(recovery.submitCancelDeletion())
        assertNull(recovery.state.value.sheet)
        assertEquals(AccountRecoveryFlow.TOAST_CANCEL_DELETION_DONE, recovery.state.value.toastKey)

        // 无效恢复令牌错误码映射
        assertEquals(
            AccountRecoveryFlow.ERR_PENDING_TOKEN_INVALID,
            AccountRecoveryFlow.pendingDeletionErrorKey(AuthException(AuthError.Server, code = "INVALID_CANCEL_TOKEN")),
        )
    }
}
