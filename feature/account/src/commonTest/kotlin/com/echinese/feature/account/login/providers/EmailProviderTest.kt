package com.echinese.feature.account.login.providers

import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep
import com.echinese.feature.account.login.AccountStrings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 邮箱 Provider 的两种模式、字段校验、AuthError → 文案映射与忘记密码。 */
class EmailProviderTest {
    private val api = FakeEmailAuthApi()
    private val provider = EmailProvider(api)

    @Test
    fun 登录模式调用signInEmail并返回会话() = runTest {
        val result = provider.complete(signInInput())

        val success = assertIs<AuthResult.Success>(result)
        assertEquals("u-email-rina@example.com", success.session.userId)
        assertEquals("rina@example.com", api.signInEmail)
        assertEquals(null, api.signUpEmail)
    }

    @Test
    fun 注册模式调用signUpEmail并带昵称() = runTest {
        api.signUpResult = session("u-signup")
        val result = provider.complete(signUpInput())

        val success = assertIs<AuthResult.Success>(result)
        assertEquals("u-signup", success.session.userId)
        assertEquals(Triple("rina@example.com", "secret-password-12", "Rina"), api.signUpEmail)
        assertEquals(null, api.signInEmail)
    }

    @Test
    fun start按模式返回需要填写的字段() = runTest {
        assertEquals(
            AuthStep.NeedInput("account.form.signin_hint", listOf("email", "password")),
            provider.start(signInInput()),
        )
        assertEquals(
            AuthStep.NeedInput("account.form.signup_hint", listOf("name", "email", "password")),
            provider.start(signUpInput()),
        )
    }

    @Test
    fun 登录密码只要求非空() = runTest {
        val result = provider.complete(signInInput(password = ""))

        assertEquals(AuthResult.Failed("account.error.password_required"), result)
        assertNull(api.signInEmail)
    }

    @Test
    fun 注册密码少于12位失败() = runTest {
        val result = provider.complete(signUpInput(password = "short-pass1"))

        assertEquals(AuthResult.Failed("account.error.password"), result)
        assertNull(api.signUpEmail)
    }

    @Test
    fun 注册密码超过128位失败() = runTest {
        val result = provider.complete(signUpInput(password = "a".repeat(129)))

        assertEquals(AuthResult.Failed("account.error.password"), result)
        assertNull(api.signUpEmail)
    }

    @Test
    fun 注册昵称为空失败() = runTest {
        val result = provider.complete(signUpInput(name = "   "))

        assertEquals(AuthResult.Failed("account.error.name"), result)
        assertNull(api.signUpEmail)
    }

    @Test
    fun 两种模式都校验邮箱格式() = runTest {
        assertEquals(
            AuthResult.Failed("account.error.email"),
            provider.complete(signInInput(email = "rina.example.com")),
        )
        assertEquals(
            AuthResult.Failed("account.error.email"),
            provider.complete(signUpInput(email = "rina.example.com")),
        )
    }

    @Test
    fun 每种AuthError都映射到三语文案键() = runTest {
        AuthError.entries.forEach { error ->
            api.signInFailure = AuthException(error)
            val expected = EmailProvider.authErrorKey(error)
            assertEquals(AuthResult.Failed(expected), provider.complete(signInInput()), error.name)
            listOf(AccountStrings.id, AccountStrings.en, AccountStrings.zh).forEach { table ->
                assertTrue(table.containsKey(expected), "缺少 $expected（${error.name}）")
            }
        }
    }

    @Test
    fun 忘记密码成功返回null并调用后端() = runTest {
        assertNull(provider.requestPasswordReset(" rina@example.com "))

        assertEquals("rina@example.com", api.resetEmail)
    }

    @Test
    fun 忘记密码格式错误不请求后端() = runTest {
        assertEquals("account.error.email", provider.requestPasswordReset("bad"))

        assertNull(api.resetEmail)
    }

    @Test
    fun 忘记密码网络失败返回对应文案() = runTest {
        api.resetFailure = AuthException(AuthError.Network)

        assertEquals("account.error.network", provider.requestPasswordReset("rina@example.com"))
    }

    private fun signInInput(
        email: String = "rina@example.com",
        password: String = "secret-password-12",
    ) = AuthInput(
        mapOf(
            EmailProvider.FIELD_MODE to EmailProvider.MODE_SIGN_IN,
            EmailProvider.FIELD_EMAIL to email,
            EmailProvider.FIELD_PASSWORD to password,
        ),
    )

    private fun signUpInput(
        name: String = "Rina",
        email: String = "rina@example.com",
        password: String = "secret-password-12",
    ) = AuthInput(
        mapOf(
            EmailProvider.FIELD_MODE to EmailProvider.MODE_SIGN_UP,
            EmailProvider.FIELD_NAME to name,
            EmailProvider.FIELD_EMAIL to email,
            EmailProvider.FIELD_PASSWORD to password,
        ),
    )

    private fun session(userId: String) = Session(
        userId = userId,
        displayName = "Rina",
        email = "rina@example.com",
        accessToken = "learn.session_token=abc.def",
    )
}

/** 假 AuthApi：记录入参，按测试设置返回会话或抛 [AuthException]。 */
internal class FakeEmailAuthApi : AuthApi {
    var signInEmail: String? = null
    var signUpEmail: Triple<String, String, String>? = null
    var resetEmail: String? = null
    var signUpResult: Session = Session(
        userId = "u-email-rina@example.com",
        displayName = "Rina",
        email = "rina@example.com",
        accessToken = "learn.session_token=signup.abc",
    )
    var signInFailure: AuthException? = null
    var resetFailure: AuthException? = null

    override suspend fun exchangeExternal(provider: String, idToken: String): Session = error("unused")

    override suspend fun registerPushToken(token: String, platform: String) = Unit

    override suspend fun signInEmail(email: String, password: String): Session {
        this.signInEmail = email
        signInFailure?.let { throw it }
        return Session(
            userId = "u-email-rina@example.com",
            displayName = "Rina",
            email = email,
            accessToken = "learn.session_token=signin.abc",
        )
    }

    override suspend fun signUpEmail(email: String, password: String, name: String): Session {
        signUpEmail = Triple(email, password, name)
        return signUpResult
    }

    override suspend fun requestPasswordReset(email: String) {
        resetEmail = email
        resetFailure?.let { throw it }
    }
}
