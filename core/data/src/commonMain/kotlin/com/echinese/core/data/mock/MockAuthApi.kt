package com.echinese.core.data.mock

import com.echinese.core.data.api.AccountCapabilities
import com.echinese.core.data.api.AccountMe
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.AvatarUploadResult
import com.echinese.core.data.api.ConsentStatus
import com.echinese.core.data.api.DeviceSession
import com.echinese.core.data.api.LegalDocument
import com.echinese.core.data.api.LoginEvent
import com.echinese.core.data.api.LoginOptions
import com.echinese.core.data.api.ProfilePatch
import com.echinese.core.data.api.ResourceCapabilities
import com.echinese.core.data.api.ResourceCapability
import com.echinese.core.data.api.UserProfile
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.study.defaultStudyClock
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.Clock
import kotlin.io.encoding.Base64
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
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
class MockAuthApi(
    private val clock: Clock = defaultStudyClock(),
    private val db: EchineseDb? = null,
    initialConsentsAccepted: Boolean = true,
) : AuthApi {
    private val registeredPushTokens = mutableListOf<Pair<String, String>>()
    private val security = MockAccountSecurityState(clock, db, initialConsentsAccepted)
    private val extended = MockAccountExtendedState(clock)
    private var lastVerifiedTargetUserId: String? = null

    /** 本机注册账号：有数据库时从 SQLite kv 表加载并持久保存，重启不丢失。 */
    private val accounts = mutableMapOf<String, MockAccount>().apply {
        db?.kvQueries?.get(KEY_MOCK_ACCOUNTS)?.executeAsOneOrNull()?.let { raw ->
            runCatching { EJson.decodeFromString(ListSerializer(MockAccount.serializer()), raw) }
                .getOrNull()
                ?.forEach { put(it.email, it) }
        }
    }

    private fun persistAccounts() {
        db?.kvQueries?.put(
            KEY_MOCK_ACCOUNTS,
            EJson.encodeToString(ListSerializer(MockAccount.serializer()), accounts.values.toList()),
        )
    }

    /** registerPushToken 记下来的 (token, platform)，供测试与调试断言。 */
    val pushTokens: List<Pair<String, String>> get() = registeredPushTokens

    override suspend fun exchangeExternal(provider: String, idToken: String): Session {
        val email = emailOf(idToken)
        val userId = "u-$provider-${shortHash(idToken)}"
        extended.addLinkedProvider(userId, provider)
        return Session(
            userId = userId,
            displayName = email?.substringBefore('@')?.takeIf { it.isNotBlank() } ?: FALLBACK_NAME,
            accessToken = "mock-$provider-access",
            linkedProviders = extended.linkedProvidersFor(userId),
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
            ?.also { security.recordLoginEvent(it.userId, signedIn = true) }
            ?: throw AuthException(AuthError.InvalidCredentials)

    override suspend fun signUpEmail(email: String, password: String, name: String): Session {
        if (password.length < MIN_PASSWORD_LENGTH || password.length > MAX_PASSWORD_LENGTH) {
            throw AuthException(AuthError.WeakPassword)
        }
        val key = normalizeEmail(email)
        if (key in accounts) throw AuthException(AuthError.EmailTaken)
        val account = MockAccount(email = key, password = password, name = name.trim())
        accounts[key] = account
        persistAccounts()
        return sessionOf(account).also { security.recordLoginEvent(it.userId, signedIn = true) }
    }

    /**
     * 演示阶段本机会话不会过期：原样返回，App 启动续期不会把用户登出。
     * 真实实现见 HttpAuthApi。
     */
    override suspend fun currentSession(session: Session): Session = session

    override suspend fun signOut(session: Session) {
        if (!session.guest && !session.accessToken.isNullOrBlank()) {
            security.recordLoginEvent(session.userId, signedIn = false)
        }
    }

    override suspend fun requestPasswordReset(email: String) {
        // 演示包不发邮件；登录页仍显示「重置邮件已发送」。
    }

    /** 注销账号：校验当前密码，成功后从内存删掉账号并返回 30 天后的计划删除时间（ISO 8601）。 */
    override suspend fun deleteAccount(session: Session, currentPassword: String): String {
        val account = findEmailAccount(session) ?: throw AuthException(AuthError.Unauthenticated)
        if (account.password != currentPassword) throw AuthException(AuthError.WrongCurrentPassword)
        accounts.remove(account.email)
        persistAccounts()
        return Instant.fromEpochMilliseconds(clock.nowMs() + DELETION_DELAY_MS).toString()
    }

    // ── 账号资料、安全与手机号登录（REQ-002~005） ──

    override suspend fun updateDisplayName(session: Session, name: String): Session {
        val signedIn = security.requireSignedIn(session)
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw AuthException(AuthError.Server, code = "invalid_name")
        findEmailAccount(signedIn)?.let { account ->
            accounts[account.email] = account.copy(name = trimmed)
            persistAccounts()
        } ?: security.updatePhoneDisplayName(signedIn.userId, trimmed)
        return signedIn.copy(displayName = trimmed)
    }

    override suspend fun changePassword(session: Session, currentPassword: String, newPassword: String) {
        val signedIn = security.requireSignedIn(session)
        if (newPassword.length < MIN_PASSWORD_LENGTH || newPassword.length > MAX_PASSWORD_LENGTH) {
            throw AuthException(AuthError.WeakPassword)
        }
        val account = findEmailAccount(signedIn)
        if (account != null) {
            if (account.password != currentPassword) throw AuthException(AuthError.WrongCurrentPassword)
            accounts[account.email] = account.copy(password = newPassword)
            persistAccounts()
        } else if (currentPassword.isEmpty()) {
            throw AuthException(AuthError.WrongCurrentPassword)
        }
        security.revokeOtherSessions(signedIn.userId)
    }

    override suspend fun listSessions(session: Session): List<DeviceSession> = security.listSessions(session)

    override suspend fun revokeSession(session: Session, sessionId: String) =
        security.revokeSession(session, sessionId)

    override suspend fun loginHistory(session: Session, limit: Int): List<LoginEvent> =
        security.loginHistory(session, limit)

    override suspend fun consents(session: Session): ConsentStatus = security.consents(session)

    override suspend fun acceptConsents(session: Session, documents: List<LegalDocument>, locale: String): ConsentStatus =
        security.acceptConsents(session, documents, locale)

    override suspend fun loginOptions(): LoginOptions = LoginOptions(phone = true, google = true)

    override suspend fun sendPhoneOtp(phoneNumber: String) = security.sendPhoneOtp(phoneNumber)

    override suspend fun verifyPhoneOtp(phoneNumber: String, code: String): Session {
        val trimmed = phoneNumber.trim()
        val session = security.verifyPhoneOtp(trimmed, code, ::shortHash)
        extended.checkPhonePendingDeletion(trimmed)
        return session.copy(
            avatarUrl = extended.avatarFor(session.userId),
            phoneNumber = trimmed,
            hasPassword = findEmailAccount(session) != null,
        )
    }

    // ── 完整用户资料、头像、安全认证绑定、个人数据导出与能力查询（REQ-016~018） ──

    override suspend fun fetchMe(session: Session): AccountMe {
        val signedIn = security.requireSignedIn(session)
        val emailAcc = findEmailAccount(signedIn)
        val phone = security.phoneNumberFor(signedIn.userId) ?: signedIn.phoneNumber
        val realMail = emailAcc?.email ?: signedIn.email
        val hasPwd = emailAcc != null || signedIn.hasPassword ?: (realMail != null)
        val effectiveSession = signedIn.copy(
            displayName = emailAcc?.name ?: signedIn.displayName,
            email = realMail,
        )
        return extended.buildMe(effectiveSession, realMail, phone, hasPwd)
    }

    override suspend fun fetchProfile(session: Session): UserProfile {
        val signedIn = security.requireSignedIn(session)
        return extended.profileFor(signedIn.userId, signedIn.displayName.orEmpty())
    }

    override suspend fun updateProfile(session: Session, patch: ProfilePatch): UserProfile {
        val signedIn = security.requireSignedIn(session)
        return extended.updateProfile(signedIn, patch) { newName ->
            findEmailAccount(signedIn)?.let { acc ->
                accounts[acc.email] = acc.copy(name = newName)
                persistAccounts()
            } ?: security.updatePhoneDisplayName(signedIn.userId, newName)
        }
    }

    override suspend fun uploadAvatar(session: Session, dataUrl: String): AvatarUploadResult {
        val signedIn = security.requireSignedIn(session)
        return extended.uploadAvatar(signedIn.userId, dataUrl)
    }

    override suspend fun sendVerificationEmail(email: String, callbackUrl: String?) {
        extended.sendVerificationEmail(email)
        val key = normalizeEmail(email)
        accounts[key]?.let { lastVerifiedTargetUserId = sessionOf(it).userId }
    }

    override suspend fun verifyEmail(token: String) {
        extended.verifyEmail(token, lastVerifiedTargetUserId ?: accounts.values.lastOrNull()?.let { sessionOf(it).userId })
    }

    override suspend fun resetPassword(token: String, newPassword: String) {
        extended.resetPassword(token, newPassword)
    }

    override suspend fun requestEmailChange(session: Session, newEmail: String) {
        val signedIn = security.requireSignedIn(session)
        val currentEmail = findEmailAccount(signedIn)?.email ?: signedIn.email
        extended.validateEmailChange(currentEmail, newEmail)
    }

    override suspend fun bindEmail(session: Session, newEmail: String, newPassword: String) {
        val signedIn = security.requireSignedIn(session)
        val existingEmail = findEmailAccount(signedIn)?.email ?: signedIn.email
        extended.validateEmailBinding(!existingEmail.isNullOrBlank(), newEmail, newPassword)
        val key = normalizeEmail(newEmail)
        accounts[key] = MockAccount(email = key, password = newPassword, name = signedIn.displayName.orEmpty().ifBlank { key.substringBefore('@') })
        persistAccounts()
    }

    override suspend fun unbindPhoneNumber(session: Session) {
        val signedIn = security.requireSignedIn(session)
        val phone = security.phoneNumberFor(signedIn.userId) ?: signedIn.phoneNumber ?: return
        val canUseEmail = !(findEmailAccount(signedIn)?.email ?: signedIn.email).isNullOrBlank()
        val hasSocial = extended.linkedProvidersFor(signedIn.userId).isNotEmpty()
        if (!canUseEmail && !hasSocial) {
            throw AuthException(AuthError.Server, code = MockAccountExtendedState.CODE_LAST_LOGIN_METHOD)
        }
        security.removePhoneFor(signedIn.userId)
        check(phone.isNotBlank())
    }

    override suspend fun unlinkSocialAccount(session: Session, provider: String) {
        val signedIn = security.requireSignedIn(session)
        val hasEmail = !(findEmailAccount(signedIn)?.email ?: signedIn.email).isNullOrBlank()
        val hasPhone = !(security.phoneNumberFor(signedIn.userId) ?: signedIn.phoneNumber).isNullOrBlank()
        extended.unlinkSocialProvider(signedIn.userId, provider, hasOtherMethod = hasEmail || hasPhone)
    }

    override suspend fun cancelDeletionAndSignIn(cancelToken: String): Session =
        extended.consumeCancelDeletionAndSignIn(cancelToken).also {
            security.recordLoginEvent(it.userId, signedIn = true)
        }

    override suspend fun cancelAccountDeletion(token: String) = extended.cancelAccountDeletion(token)

    override suspend fun exportMyData(session: Session): String {
        val signedIn = security.requireSignedIn(session)
        val email = findEmailAccount(signedIn)?.email ?: signedIn.email
        val phone = security.phoneNumberFor(signedIn.userId) ?: signedIn.phoneNumber
        return extended.exportMyData(signedIn, email, phone)
    }

    override suspend fun capabilities(session: Session): AccountCapabilities =
        extended.capabilities(security.requireSignedIn(session))

    override suspend fun resourceCapabilities(
        session: Session,
        scopeKind: String?,
        scopeId: String?,
    ): ResourceCapabilities =
        extended.resourceCapabilities(security.requireSignedIn(session).userId, scopeKind, scopeId)

    /** 供单测注入手机号冷静期状态，验证 403 ACCOUNT_DELETION_PENDING → cancel-and-sign-in 恢复登录。 */
    fun seedPendingPhoneDeletionForTest(phoneNumber: String, session: Session, cancelToken: String, dueAt: String) {
        extended.registerPendingDeletion(phoneNumber.trim(), session, cancelToken, dueAt)
    }

    /** 供单测注入资源级权限列表，验证 /v1/me/resource-capabilities 过滤行为。 */
    fun seedResourceCapabilitiesForTest(userId: String, entries: List<ResourceCapability>) {
        extended.setResourceCapabilitiesForTest(userId, entries)
    }

    /** 供单测注入已绑定第三方登录方式（如 google / apple），验证 /v1/me 与解绑闭环。 */
    fun seedLinkedProvidersForTest(userId: String, providers: List<String>) {
        extended.setLinkedProvidersForTest(userId, providers)
    }

    private fun findEmailAccount(session: Session): MockAccount? {
        val key = session.email?.let(::normalizeEmail)
        return key?.let(accounts::get) ?: accounts.values.firstOrNull { sessionOf(it).userId == session.userId }
    }

    private fun sessionOf(account: MockAccount): Session = Session(
        userId = "u-email-${account.email}",
        displayName = account.name.ifBlank { account.email.substringBefore('@') },
        accessToken = "mock-email-${shortHash(account.email)}",
        email = account.email,
        avatarUrl = extended.avatarFor("u-email-${account.email}"),
        emailVerified = extended.isEmailVerified("u-email-${account.email}"),
        hasPassword = true,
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

    @Serializable
    private data class MockAccount(
        val email: String,
        val password: String,
        val name: String,
    )

    private companion object {
        const val KEY_MOCK_ACCOUNTS = "mock.auth.accounts"
        const val FALLBACK_NAME = "Google user"
        const val EMAIL_CLAIM = "email"
        const val MIN_PASSWORD_LENGTH = 12
        const val MAX_PASSWORD_LENGTH = 128
        const val DELETION_DELAY_MS = 30L * 24 * 60 * 60 * 1000
        val BASE64_URL: Base64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
    }
}
