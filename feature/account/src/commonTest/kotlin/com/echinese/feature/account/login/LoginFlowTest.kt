package com.echinese.feature.account.login

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.account.login.providers.EmailProvider
import com.echinese.feature.account.login.providers.OrgAccountProvider
import com.echinese.feature.account.login.providers.PhoneOtpProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoginFlowTest {
    private val whatsapp = PhoneOtpProvider(PhoneOtpProvider.CHANNEL_WHATSAPP)
    private val providers: List<AuthProvider> = listOf(
        whatsapp,
        PhoneOtpProvider(PhoneOtpProvider.CHANNEL_SMS),
        EmailProvider,
        OrgAccountProvider,
    )

    private fun flow(account: AccountRepository) = LoginFlow("save_progress", account, providers)

    @Test
    fun sendCodeSwitchesToCodeStageAndStartsCountdown() = runTest {
        val account = MockAccountRepository(FakeClock())
        val flow = flow(account)
        flow.onPhoneChange("812 3456 7890")

        assertTrue(flow.sendCode(whatsapp))

        val state = flow.state.value
        assertEquals(LoginStage.Code, state.stage)
        assertEquals("phone_otp_whatsapp", state.activeProviderType)
        assertEquals("+62 81234567890", state.codeSentTo)
        assertEquals("account.code.sent_to", state.codeHintKey)
        assertEquals(LoginFlow.RESEND_SECONDS, state.resendSec)
        assertEquals(1, state.codeGeneration)
        assertNull(state.errorKey)
        assertNull(account.session.value)
    }

    @Test
    fun invalidPhoneShowsErrorAndStaysOnPhoneStage() = runTest {
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onPhoneChange("8123")

        assertFalse(flow.sendCode(whatsapp))

        val state = flow.state.value
        assertEquals(LoginStage.Phone, state.stage)
        assertEquals("account.error.phone", state.errorKey)
    }

    @Test
    fun wrongCodeShowsErrorAndDoesNotSignIn() = runTest {
        val account = MockAccountRepository(FakeClock())
        val flow = flow(account)
        flow.onPhoneChange("81234567890")
        flow.sendCode(whatsapp)
        flow.onCodeChange("111111")

        assertFalse(flow.verifyCode())

        assertEquals("account.error.code", flow.state.value.errorKey)
        assertNull(account.session.value)
    }

    @Test
    fun correctCodeSignsInAndWritesSession() = runTest {
        val account = MockAccountRepository(FakeClock())
        val flow = flow(account)
        flow.onPhoneChange("81234567890")
        flow.sendCode(whatsapp)
        flow.onCodeChange("123456")

        assertTrue(flow.verifyCode())

        assertTrue(flow.state.value.done)
        assertNull(flow.state.value.errorKey)
        assertEquals("u-6281234567890", account.session.value?.userId)
        assertEquals(false, account.session.value?.guest)
    }

    @Test
    fun emailFormSignsIn() = runTest {
        val account = MockAccountRepository(FakeClock())
        val flow = flow(account)

        flow.openPassword(EmailProvider)
        assertEquals(LoginStage.Password, flow.state.value.stage)
        assertEquals(LoginForm.Email, flow.state.value.form)

        flow.onIdentifierChange("rina@example.com")
        flow.onPasswordChange("secret1")
        assertTrue(flow.submitPassword())

        assertEquals("u-email-rina@example.com", account.session.value?.userId)
    }

    @Test
    fun orgFormSignsInWithOrganization() = runTest {
        val account = MockAccountRepository(FakeClock())
        val flow = flow(account)

        flow.openPassword(OrgAccountProvider)
        assertEquals(LoginForm.Org, flow.state.value.form)
        flow.onIdentifierChange("jaya001")
        flow.onPasswordChange("123456")
        assertTrue(flow.submitPassword())

        assertEquals("u-jaya001", account.session.value?.userId)
        assertEquals(listOf("org-jaya"), account.session.value?.orgIds)
    }

    @Test
    fun invalidPasswordFormShowsMessageKey() = runTest {
        val account = MockAccountRepository(FakeClock())
        val flow = flow(account)
        flow.openPassword(EmailProvider)
        flow.onIdentifierChange("not-an-email")
        flow.onPasswordChange("secret1")

        assertFalse(flow.submitPassword())

        assertEquals("account.error.email", flow.state.value.errorKey)
        assertNull(account.session.value)
    }

    @Test
    fun editingInputClearsPreviousError() = runTest {
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onPhoneChange("8123")
        assertFalse(flow.sendCode(whatsapp))
        assertEquals("account.error.phone", flow.state.value.errorKey)

        flow.onPhoneChange("81234567890")

        assertNull(flow.state.value.errorKey)
    }

    @Test
    fun resendIsBlockedDuringCountdown() = runTest {
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onPhoneChange("81234567890")
        flow.sendCode(whatsapp)

        assertFalse(flow.resend())
        assertEquals(1, flow.state.value.codeGeneration)
    }

    @Test
    fun countdownReachesZeroAndThenResendWorks() = runTest {
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onPhoneChange("81234567890")
        flow.sendCode(whatsapp)
        val generation = flow.state.value.codeGeneration

        val job = backgroundScope.launch { flow.runResendCountdown(generation) }
        runCurrent()
        assertEquals(LoginFlow.RESEND_SECONDS, flow.state.value.resendSec)

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(LoginFlow.RESEND_SECONDS - 1, flow.state.value.resendSec)

        advanceTimeBy(59_000)
        runCurrent()
        assertEquals(0, flow.state.value.resendSec)

        assertTrue(flow.resend())
        assertEquals(generation + 1, flow.state.value.codeGeneration)
        assertEquals(LoginFlow.RESEND_SECONDS, flow.state.value.resendSec)
        job.cancel()
    }

    @Test
    fun backToOptionsKeepsPhoneAndClearsCode() = runTest {
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onPhoneChange("81234567890")
        flow.sendCode(whatsapp)
        flow.onCodeChange("123456")

        flow.backToOptions()

        val state = flow.state.value
        assertEquals(LoginStage.Phone, state.stage)
        assertEquals("81234567890", state.phone)
        assertEquals("", state.code)
        assertEquals(0, state.resendSec)
    }

    @Test
    fun titleFollowsReason() {
        assertEquals("account.login.title.save_progress", loginTitleKey("save_progress"))
        assertEquals("account.login.title.class", loginTitleKey("class"))
        assertEquals("account.login.title.purchase", loginTitleKey("purchase"))
        assertEquals("account.login.title.default", loginTitleKey("unknown"))
    }
}
