package com.echinese.feature.account.login

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.account.login.providers.EmailProvider
import com.echinese.feature.account.login.providers.FakeEmailAuthApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoginFlowTest {
    private val api = FakeEmailAuthApi()
    private val providers: List<AuthProvider> = listOf(EmailProvider(api))

    private fun flow(account: AccountRepository) = LoginFlow("save_progress", account, providers)

    @Test
    fun 登录成功写入会话并置done() = runTest {
        val account = MockAccountRepository(FakeClock())
        val flow = flow(account)
        flow.onEmailChange("rina@example.com")
        flow.onPasswordChange("secret-password-12")

        assertTrue(flow.submit())

        assertTrue(flow.state.value.done)
        assertNull(flow.state.value.errorKey)
        assertEquals("u-email-rina@example.com", account.session.value?.userId)
        assertEquals("rina@example.com", account.session.value?.email)
    }

    @Test
    fun 注册成功写入会话() = runTest {
        val account = MockAccountRepository(FakeClock())
        val flow = flow(account)
        flow.setMode(LoginMode.SignUp)
        flow.onNameChange("Rina")
        flow.onEmailChange("rina@example.com")
        flow.onPasswordChange("secret-password-12")

        assertTrue(flow.submit())

        assertEquals("Rina", api.signUpEmail?.third)
        assertEquals("u-email-rina@example.com", account.session.value?.userId)
        assertTrue(flow.state.value.done)
    }

    @Test
    fun 注册密码太短显示密码文案() = runTest {
        val account = MockAccountRepository(FakeClock())
        val flow = flow(account)
        flow.setMode(LoginMode.SignUp)
        flow.onNameChange("Rina")
        flow.onEmailChange("rina@example.com")
        flow.onPasswordChange("short1")

        assertFalse(flow.submit())

        assertEquals("account.error.password", flow.state.value.errorKey)
        assertNull(account.session.value)
        assertNull(api.signUpEmail)
    }

    @Test
    fun 邮箱格式错误显示邮箱文案() = runTest {
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onEmailChange("not-an-email")
        flow.onPasswordChange("secret-password-12")

        assertFalse(flow.submit())

        assertEquals("account.error.email", flow.state.value.errorKey)
    }

    @Test
    fun 切换模式清空密码和错误() = runTest {
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onEmailChange("not-an-email")
        flow.onPasswordChange("secret-password-12")
        assertFalse(flow.submit())
        assertEquals("account.error.email", flow.state.value.errorKey)

        flow.setMode(LoginMode.SignUp)

        val state = flow.state.value
        assertEquals(LoginMode.SignUp, state.mode)
        assertEquals("", state.password)
        assertNull(state.errorKey)
        // 邮箱保留，注册时不用重填。
        assertEquals("not-an-email", state.email)
    }

    @Test
    fun 忘记密码成功显示提示() = runTest {
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onEmailChange("rina@example.com")

        assertTrue(flow.requestPasswordReset())

        assertEquals("account.reset.sent", flow.state.value.noticeKey)
        assertNull(flow.state.value.errorKey)
        assertEquals("rina@example.com", api.resetEmail)
    }

    @Test
    fun 忘记密码失败显示错误() = runTest {
        api.resetFailure = com.echinese.core.data.api.AuthException(com.echinese.core.data.api.AuthError.TooFrequent)
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onEmailChange("rina@example.com")

        assertFalse(flow.requestPasswordReset())

        assertEquals("account.error.too_frequent", flow.state.value.errorKey)
        assertNull(flow.state.value.noticeKey)
    }

    @Test
    fun 编辑输入清掉旧错误() = runTest {
        val flow = flow(MockAccountRepository(FakeClock()))
        flow.onEmailChange("bad")
        flow.onPasswordChange("secret-password-12")
        assertFalse(flow.submit())
        assertEquals("account.error.email", flow.state.value.errorKey)

        flow.onEmailChange("rina@example.com")

        assertNull(flow.state.value.errorKey)
    }

    @Test
    fun 只保留enabled的Provider() {
        val disabled = object : AuthProvider {
            override val type = "disabled"
            override val kind = com.echinese.core.model.ext.AuthKind.External
            override val labelKey = "account.provider.google"
            override val icon = "globe"
            override val enabled = false
            override suspend fun start(input: com.echinese.core.model.ext.AuthInput) =
                com.echinese.core.model.ext.AuthStep.Failed("x")

            override suspend fun complete(input: com.echinese.core.model.ext.AuthInput) =
                com.echinese.core.model.ext.AuthResult.Failed("x")
        }
        val flow = LoginFlow("save_progress", MockAccountRepository(FakeClock()), listOf(disabled, EmailProvider(api)))

        assertEquals(listOf(EmailProvider.TYPE), flow.providers.map { it.type })
    }

    @Test
    fun 标题跟随reason() {
        assertEquals("account.login.title.save_progress", loginTitleKey("save_progress"))
        assertEquals("account.login.title.class", loginTitleKey("class"))
        assertEquals("account.login.title.purchase", loginTitleKey("purchase"))
        assertEquals("account.login.title.exam", loginTitleKey("exam"))
        assertEquals("account.login.title.default", loginTitleKey("unknown"))
        assertTrue(AccountStrings.problems().isEmpty(), AccountStrings.problems().joinToString())
    }

    @Test
    fun 后端启用时按loginOptions的google字段控制Google按钮Demo和无后端保持原有展示() {
        val fakeGoogle = object : AuthProvider {
            override val type = com.echinese.feature.account.login.providers.GoogleProvider.TYPE
            override val kind = com.echinese.core.model.ext.AuthKind.External
            override val labelKey = "account.provider.google"
            override val icon = "globe"
            override val enabled = true
            override suspend fun start(input: com.echinese.core.model.ext.AuthInput) =
                com.echinese.core.model.ext.AuthStep.Failed("x")
            override suspend fun complete(input: com.echinese.core.model.ext.AuthInput) =
                com.echinese.core.model.ext.AuthResult.Failed("x")
        }
        val allProviders = listOf(fakeGoogle, EmailProvider(api))

        // 后端启用且 google = false → 隐藏 Google
        assertTrue(
            visibleExternalProviders(
                allProviders,
                com.echinese.core.data.api.LoginOptions(phone = true, google = false),
                enforceServerOptions = true,
            ).isEmpty(),
        )

        // 后端启用且 google = true → 展示 Google
        assertEquals(
            listOf("google"),
            visibleExternalProviders(
                allProviders,
                com.echinese.core.data.api.LoginOptions(phone = true, google = true),
                enforceServerOptions = true,
            ).map { it.type },
        )

        // Demo / 无后端（enforceServerOptions = false）→ 即使 options.google=false 仍保持原有行为
        assertEquals(
            listOf("google"),
            visibleExternalProviders(
                allProviders,
                com.echinese.core.data.api.LoginOptions(phone = false, google = false),
                enforceServerOptions = false,
            ).map { it.type },
        )

        assertFalse(shouldEnforceServerLoginOptions(null))
        assertFalse(shouldEnforceServerLoginOptions(com.echinese.core.data.mock.MockAuthApi(FakeClock())))
        assertTrue(shouldEnforceServerLoginOptions(api))
    }
}
