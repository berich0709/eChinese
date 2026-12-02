package com.echinese.core.data.mock

import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.study.defaultStudyClock
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.Clock
import kotlin.io.encoding.Base64
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 第三方登录 / 邮箱账号 / 推送 token 登记的演示实现（需求池 15 / 17；sop/22）；真实实现见
 * docs/api/openapi.yaml 的 POST /auth/external、/v1/auth/… 与 PUT /me/push-token。
 *
 * 演示阶段不联网：
 * - 第三方登录时 idToken 里能读出的 email 就当作已校验的账号邮箱（真实服务端会先验签）；
 * - 邮箱注册 / 登录只在本机内存里记账号，进程重启即清空；同一份实例内注册后可以退出再登录；
 * - 同一个 idToken 总是得到同一个演示用户，便于重复登录后沿用学习记录。
 *
 * 密码规则与后端一致（注册至少 12 位）；错误按 [AuthError] 抛出，由登录页映射成文案。
 */
class MockAuthApi(private val clock: Clock = defaultStudyClock()) : AuthApi {
    private val registeredPushTokens = mutableListOf<Pair<String, String>>()

    /** 本机内存账号：key 是规范化（trim + 小写）后的邮箱。 */
    private val accounts = mutableMapOf<String, MockAccount>()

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

    // ── 邮箱账号（sop/22） ──

    override suspend fun signInEmail(email: String, password: String): Session =
        accounts[normalizeEmail(email)]
            ?.takeIf { it.password == password }
            ?.let(::sessionOf)
            ?: throw AuthException(AuthError.InvalidCredentials)

    override suspend fun signUpEmail(email: String, password: String, name: String): Session {
        if (password.length < MIN_PASSWORD_LENGTH) throw AuthException(AuthError.WeakPassword)
        val key = normalizeEmail(email)
        if (key in accounts) throw AuthException(AuthError.EmailTaken)
        val account = MockAccount(email = key, password = password, name = name.trim())
        accounts[key] = account
        return sessionOf(account)
    }

    /**
     * 演示阶段本机会话不会过期：原样返回，App 启动续期不会把用户登出。
     * 真实实现见 HttpAuthApi。
     */
    override suspend fun currentSession(session: Session): Session = session

    override suspend fun requestPasswordReset(email: String) {
        // 演示包不发邮件；登录页仍显示「重置邮件已发送」。
    }

    /** 注销账号：校验当前密码，成功后从内存删掉账号并返回 30 天后的计划删除时间（ISO 8601）。 */
    override suspend fun deleteAccount(session: Session, currentPassword: String): String {
        val key = session.email?.let(::normalizeEmail)
        val account = (key?.let(accounts::get) ?: accounts.values.firstOrNull { sessionOf(it).userId == session.userId })
            ?: throw AuthException(AuthError.Unauthenticated)
        if (account.password != currentPassword) throw AuthException(AuthError.WrongCurrentPassword)
        accounts.remove(account.email)
        return Instant.fromEpochMilliseconds(clock.nowMs() + DELETION_DELAY_MS).toString()
    }

    private fun sessionOf(account: MockAccount): Session = Session(
        userId = "u-email-${account.email}",
        displayName = account.name.ifBlank { account.email.substringBefore('@') },
        accessToken = "mock-email-${shortHash(account.email)}",
        email = account.email,
    )

    private fun normalizeEmail(email: String): String = email.trim().lowercase()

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

    private data class MockAccount(
        val email: String,
        val password: String,
        val name: String,
    )

    private companion object {
        const val FALLBACK_NAME = "Google user"
        const val EMAIL_CLAIM = "email"
        const val MIN_PASSWORD_LENGTH = 12
        const val DELETION_DELAY_MS = 30L * 24 * 60 * 60 * 1000
        val BASE64_URL: Base64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
    }
}
