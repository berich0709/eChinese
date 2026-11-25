package com.echinese.core.data.mock.content

import com.echinese.core.data.api.AuthApi
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import kotlin.io.encoding.Base64
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 第三方登录 / 推送 token 登记的演示实现（需求池 15 / 17）；真实实现见 docs/api/openapi.yaml 的
 * POST /auth/external 与 PUT /me/push-token。
 *
 * 演示阶段不联网：idToken 里能读出的 email 就当作已校验的账号邮箱（真实服务端会先验签），
 * 读不出时用一个通用显示名；同一个 idToken 总是得到同一个演示用户，便于重复登录后沿用学习记录。
 */
class MockAuthApi : AuthApi {
    private val registeredPushTokens = mutableListOf<Pair<String, String>>()

    /** registerPushToken 记下来的 (token, platform)，供测试与调试断言。 */
    val pushTokens: List<Pair<String, String>> get() = registeredPushTokens

    override suspend fun exchangeExternal(provider: String, idToken: String): Session {
        val email = emailOf(idToken)
        return Session(
            userId = "u-$provider-${shortHash(idToken)}",
            displayName = email?.substringBefore('@')?.takeIf { it.isNotBlank() } ?: FALLBACK_NAME,
            accessToken = "mock-$provider-access",
        )
    }

    override suspend fun registerPushToken(token: String, platform: String) {
        registeredPushTokens += token to platform
    }

    private fun emailOf(idToken: String): String? {
        // Google / Apple 的 idToken 是 JWT（header.payload.signature），email 在 payload 里。
        val payload = idToken.split('.').getOrNull(1) ?: return null
        val json = runCatching { BASE64_URL.decode(payload).decodeToString() }.getOrNull() ?: return null
        return runCatching {
            EJson.parseToJsonElement(json).jsonObject[EMAIL_CLAIM]?.jsonPrimitive?.content
        }.getOrNull()
    }

    /** idToken 的 32 位 FNV-1a 哈希，固定 8 位十六进制；不依赖平台 hash，跨端稳定。 */
    private fun shortHash(value: String): String {
        var hash = 0x811C9DC5L
        for (byte in value.encodeToByteArray()) {
            hash = hash xor (byte.toLong() and 0xFF)
            hash = (hash * 0x01000193L) and 0xFFFFFFFFL
        }
        return hash.toString(16).padStart(8, '0')
    }

    private companion object {
        const val FALLBACK_NAME = "Google user"
        const val EMAIL_CLAIM = "email"
        val BASE64_URL: Base64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
    }
}
