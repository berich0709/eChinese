package com.echinese.core.data.mock

import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.platform.fake.FakeClock
import kotlin.io.encoding.Base64
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class MockAuthApiTest {
    @Test
    fun google会话使用idToken哈希与Mock访问令牌() = runTest {
        val session = MockAuthApi().exchangeExternal("google", "id-token-123")

        assertTrue(Regex("""u-google-[0-9a-f]{8}""").matches(session.userId), session.userId)
        assertEquals("Google user", session.displayName)
        assertEquals("mock-google-access", session.accessToken)
        assertFalse(session.guest)
    }

    @Test
    fun 同一idToken总是同一演示用户() = runTest {
        val api = MockAuthApi()

        val first = api.exchangeExternal("google", "same-token")
        val second = api.exchangeExternal("google", "same-token")
        val other = api.exchangeExternal("google", "other-token")

        assertEquals(first.userId, second.userId)
        assertTrue(first.userId != other.userId)
    }

    @Test
    fun jwt里的email决定显示名() = runTest {
        val session = MockAuthApi().exchangeExternal("google", jwt("""{"email":"rina@example.com"}"""))

        assertEquals("rina", session.displayName)
    }

    @Test
    fun 读不出email时降级为通用显示名() = runTest {
        val api = MockAuthApi()

        assertEquals("Google user", api.exchangeExternal("google", "plain-token").displayName)
        assertEquals("Google user", api.exchangeExternal("google", "a.不是合法的base64.payload").displayName)
    }

    @Test
    fun 推送token按顺序记录() = runTest {
        val api = MockAuthApi()

        api.registerPushToken("fcm-token-1", "android")
        api.registerPushToken("apns-token-1", "ios")

        assertEquals(listOf("fcm-token-1" to "android", "apns-token-1" to "ios"), api.pushTokens)
    }

    // ── 邮箱账号（sop/22） ──

    @Test
    fun 邮箱注册后可退出再登录_邮箱规范化且保留昵称() = runTest {
        val api = MockAuthApi(FakeClock())

        val signedUp = api.signUpEmail(" Rina@Example.com ", "secret-password-12", "Rina")
        val signedIn = api.signInEmail("rina@example.com", "secret-password-12")

        assertEquals("rina@example.com", signedUp.email)
        assertEquals("Rina", signedUp.displayName)
        assertEquals("u-email-rina@example.com", signedUp.userId)
        assertEquals(signedUp.userId, signedIn.userId)
        assertTrue(signedUp.accessToken.orEmpty().startsWith("mock-email-"))
    }

    @Test
    fun 邮箱重复注册抛EmailTaken_大小写不敏感() = runTest {
        val api = MockAuthApi(FakeClock())
        api.signUpEmail("rina@example.com", "secret-password-12", "Rina")

        val failure = failureOf {
            api.signUpEmail("RINA@example.com", "another-password-12", "Other")
        }

        assertEquals(AuthError.EmailTaken, failure.error)
    }

    @Test
    fun 注册密码少于12位抛WeakPassword() = runTest {
        val api = MockAuthApi(FakeClock())

        val failure = failureOf {
            api.signUpEmail("rina@example.com", "elevenchars", "Rina")
        }

        assertEquals(AuthError.WeakPassword, failure.error)
    }

    @Test
    fun 登录密码错误或账号不存在都抛InvalidCredentials() = runTest {
        val api = MockAuthApi(FakeClock())
        api.signUpEmail("rina@example.com", "secret-password-12", "Rina")

        val wrongPassword = failureOf {
            api.signInEmail("rina@example.com", "wrong-password-12")
        }
        val unknownAccount = failureOf {
            api.signInEmail("nobody@example.com", "secret-password-12")
        }

        assertEquals(AuthError.InvalidCredentials, wrongPassword.error)
        assertEquals(AuthError.InvalidCredentials, unknownAccount.error)
    }

    @Test
    fun 会话续期原样返回() = runTest {
        val api = MockAuthApi(FakeClock())
        val session = api.signUpEmail("rina@example.com", "secret-password-12", "Rina")

        assertSame(session, api.currentSession(session))
    }

    @Test
    fun 注销校验当前密码_成功后账号失效并返回删除时间() = runTest {
        val clock = FakeClock()
        val api = MockAuthApi(clock)
        val session = api.signUpEmail("rina@example.com", "secret-password-12", "Rina")

        val wrong = failureOf { api.deleteAccount(session, "wrong-password-12") }
        assertEquals(AuthError.WrongCurrentPassword, wrong.error)

        val dueAt = api.deleteAccount(session, "secret-password-12")
        assertEquals(
            Instant.fromEpochMilliseconds(clock.now + 30L * 24 * 60 * 60 * 1000).toString(),
            dueAt,
        )
        failureOf { api.signInEmail("rina@example.com", "secret-password-12") }
        // 注销后可以用同一邮箱重新注册（内存账号已删除）。
        api.signUpEmail("rina@example.com", "secret-password-12", "Rina")
    }

    @Test
    fun 重置密码不请求后端也不报错() = runTest {
        val api = MockAuthApi(FakeClock())

        api.requestPasswordReset("rina@example.com")
    }

    /** 断言挂起调用抛出 [AuthException]，返回异常供断言错误类型。 */
    private suspend fun failureOf(block: suspend () -> Unit): AuthException =
        assertIs(runCatching { block() }.exceptionOrNull())

    /** 造一个只用于 Mock 的 JWT（header.payload.signature），payload 是 base64url 的 JSON。 */
    private fun jwt(payloadJson: String): String {
        val payload = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
            .encode(payloadJson.encodeToByteArray())
        return "header.$payload.signature"
    }
}
