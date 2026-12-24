package com.echinese.feature.account.login

import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.LoginOptions
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockAuthApi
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
 * REQ-005 单测：登录方式动态化（缓存 / 默认全 false）、E.164 归一化、手机号发码倒计时与验证码登录。
 */
class PhoneLoginFlowTest {
    @BeforeTest
    fun resetBefore() = LoginFlow.clearOptionsCacheForTest()

    @AfterTest
    fun resetAfter() = LoginFlow.clearOptionsCacheForTest()

    @Test
    fun E164归一化自动去掉本地前导零并校验长度() {
        assertEquals("+628123456789", normalizeE164("+62", "0812-3456-789"))
        assertEquals("+8613800138000", normalizeE164("+86", "138 0013 8000"))
        assertNull(normalizeE164("+62", "123"))
        assertNull(normalizeE164("+0", "8123456789"))
        assertNull(normalizeE164("", "08123456789"))
    }

    @Test
    fun phone为false时隐藏手机号入口且不允许切到手机号渠道() = runTest {
        val api = StubPhoneAuthApi(options = LoginOptions(phone = false))
        val account = MockAccountRepository(FakeClock())
        val flow = LoginFlow("save_progress", account, listOf(EmailProvider(api)), api)

        flow.loadLoginOptions()

        assertFalse(flow.state.value.loginOptions.phone)
        flow.setChannel(LoginChannel.Phone)
        assertEquals(LoginChannel.Email, flow.state.value.channel)
    }

    @Test
    fun 拉取登录方式失败时回退到上次成功缓存() = runTest {
        val api = StubPhoneAuthApi(options = LoginOptions(phone = true))
        val account = MockAccountRepository(FakeClock())
        val first = LoginFlow("save_progress", account, listOf(EmailProvider(api)), api)
        first.loadLoginOptions()
        assertTrue(first.state.value.loginOptions.phone)

        api.failOptions = true
        val second = LoginFlow("save_progress", account, listOf(EmailProvider(api)), api)
        second.loadLoginOptions()
        assertTrue(second.state.value.loginOptions.phone, "失败时保留上次缓存值")
    }

    @Test
    fun 手机号发码倒计时与验证码登录完整闭环() = runTest {
        val clock = FakeClock()
        val api = MockAuthApi(clock)
        val account = MockAccountRepository(clock)
        val flow = LoginFlow("save_progress", account, listOf(EmailProvider(api)), api)

        flow.loadLoginOptions()
        assertTrue(flow.state.value.loginOptions.phone)

        flow.setChannel(LoginChannel.Phone)
        assertEquals(LoginChannel.Phone, flow.state.value.channel)

        // 格式不合法时不发请求
        flow.onCountryCodeChange("+62")
        flow.onPhoneLocalChange("123")
        assertFalse(flow.sendPhoneOtp())
        assertEquals("account.error.phone_invalid", flow.state.value.errorKey)

        // 发送成功进入 60s 倒计时
        flow.onPhoneLocalChange("08123456789")
        assertTrue(flow.sendPhoneOtp())
        assertEquals("+628123456789", flow.state.value.otpSentTo)
        assertEquals(LoginFlow.RESEND_COOLDOWN_SEC, flow.state.value.resendSeconds)
        assertEquals(LoginFlow.NOTICE_OTP_SENT, flow.state.value.noticeKey)
        assertFalse(flow.sendPhoneOtp(), "倒计时未结束时不允许重复发送")

        // 验证码位数不足
        flow.onOtpCodeChange("123")
        assertFalse(flow.verifyPhoneOtp())
        assertEquals("account.error.otp_format", flow.state.value.errorKey)

        // 错误验证码
        flow.onOtpCodeChange("000000")
        assertFalse(flow.verifyPhoneOtp())
        assertEquals("account.error.otp_invalid", flow.state.value.errorKey)
        assertNull(account.session.value)

        // 演示正确验证码 123456 登录成功
        flow.onOtpCodeChange("123456")
        assertTrue(flow.verifyPhoneOtp())
        assertTrue(flow.state.value.done)
        assertNotNull(account.session.value)
        assertTrue(account.session.value!!.userId.startsWith("u-phone-"))
    }

    @Test
    fun 手机号后端错误码精准映射到三语文案键() {
        val codes = listOf(
            "INVALID_PHONE_NUMBER" to "account.error.phone_invalid",
            "PHONE_REGION_UNAVAILABLE" to "account.error.phone_region_unavailable",
            "PHONE_OTP_RATE_LIMITED" to "account.error.too_frequent",
            "PHONE_LOGIN_UNAVAILABLE" to "account.error.phone_unavailable",
            "INVALID_OTP" to "account.error.otp_invalid",
            "OTP_EXPIRED" to "account.error.otp_expired",
            "OTP_NOT_FOUND" to "account.error.otp_not_found",
            "TOO_MANY_ATTEMPTS" to "account.error.otp_too_many_attempts",
            "ACCOUNT_DELETION_PENDING" to "account.error.deletion_pending",
        )
        codes.forEach { (code, expectedKey) ->
            val mapped = phoneAuthErrorKey(AuthException(AuthError.Server, code = code))
            assertEquals(expectedKey, mapped, code)
            assertTrue(AccountStrings.id.containsKey(mapped), "id 缺少 $mapped")
            assertTrue(AccountStrings.en.containsKey(mapped), "en 缺少 $mapped")
            assertTrue(AccountStrings.zh.containsKey(mapped), "zh 缺少 $mapped")
        }
    }

    private class StubPhoneAuthApi(
        var options: LoginOptions = LoginOptions(),
        var failOptions: Boolean = false,
    ) : AuthApi {
        override suspend fun exchangeExternal(provider: String, idToken: String): Session = error("unused")
        override suspend fun registerPushToken(token: String, platform: String) = Unit
        override suspend fun loginOptions(): LoginOptions {
            if (failOptions) throw RuntimeException("offline")
            return options
        }
    }
}
