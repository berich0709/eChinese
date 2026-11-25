package com.echinese.core.data.mock.content

import kotlin.io.encoding.Base64
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    /** 造一个只用于 Mock 的 JWT（header.payload.signature），payload 是 base64url 的 JSON。 */
    private fun jwt(payloadJson: String): String {
        val payload = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
            .encode(payloadJson.encodeToByteArray())
        return "header.$payload.signature"
    }
}
