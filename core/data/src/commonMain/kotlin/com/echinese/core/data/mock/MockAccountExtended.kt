package com.echinese.core.data.mock

import com.echinese.core.data.api.AccountCapabilities
import com.echinese.core.data.api.AccountMe
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.AvatarUploadResult
import com.echinese.core.data.api.PendingAccountDeletion
import com.echinese.core.data.api.ProfilePatch
import com.echinese.core.data.api.ProfileVisibility
import com.echinese.core.data.api.ResourceCapabilities
import com.echinese.core.data.api.ResourceCapability
import com.echinese.core.data.api.UserProfile
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.Clock
import kotlin.io.encoding.Base64
import kotlin.time.Instant
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * 演示模式下的扩展账号状态（REQ-016 / 017 / 018）：
 * 管理完整资料、头像上传、邮箱验证/换绑/绑定、解绑手机号、冷静期撤销登录、个人数据导出与能力查询。
 * 由 [MockAuthApi] 持有，独立拆分以保持单文件 ≤ 400 行。
 */
internal class MockAccountExtendedState(
    private val clock: Clock,
) {
    private val profiles = mutableMapOf<String, UserProfile>()
    private val avatars = mutableMapOf<String, String>()
    private val emailVerifiedByUser = mutableMapOf<String, Boolean>()
    private val pendingDeletionByToken = mutableMapOf<String, PendingDeletionEntry>()
    private val pendingDeletionByPhone = mutableMapOf<String, PendingDeletionEntry>()
    private val mailCancelTokens = mutableMapOf<String, String>()
    private val resourceCapsByUser = mutableMapOf<String, List<ResourceCapability>>()
    private val linkedProvidersByUser = mutableMapOf<String, MutableList<String>>()
    private var avatarSeq = 0

    fun profileFor(userId: String, fallbackName: String): UserProfile = profiles.getOrPut(userId) {
        val clean = fallbackName.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
        val base = clean.takeIf { it.length >= 3 }?.take(16) ?: "learner"
        UserProfile(username = "${base}_demo", bio = "", countryCode = "ID", locale = "id", timezone = "Asia/Jakarta")
    }

    fun avatarFor(userId: String): String? = avatars[userId]

    fun isEmailVerified(userId: String): Boolean = emailVerifiedByUser[userId] ?: false

    fun setEmailVerified(userId: String, verified: Boolean) {
        emailVerifiedByUser[userId] = verified
    }

    fun linkedProvidersFor(userId: String): List<String> = linkedProvidersByUser[userId]?.toList().orEmpty()

    fun addLinkedProvider(userId: String, provider: String) {
        val clean = provider.trim().lowercase()
        if (clean.isEmpty()) return
        val list = linkedProvidersByUser.getOrPut(userId) { mutableListOf() }
        if (clean !in list) list += clean
    }

    fun setLinkedProvidersForTest(userId: String, providers: List<String>) {
        linkedProvidersByUser[userId] = providers.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().toMutableList()
    }

    fun unlinkSocialProvider(userId: String, provider: String, hasOtherMethod: Boolean) {
        val clean = provider.trim().lowercase()
        if (clean.isEmpty()) throw AuthException(AuthError.Server, code = CODE_VALIDATION_FAILED)
        val list = linkedProvidersByUser[userId] ?: return
        if (clean !in list) return
        if (!hasOtherMethod && list.size <= 1) {
            throw AuthException(AuthError.Server, code = CODE_LAST_LOGIN_METHOD)
        }
        list.remove(clean)
    }

    fun buildMe(
        session: Session,
        email: String?,
        phoneNumber: String?,
        hasPassword: Boolean,
    ): AccountMe {
        val name = session.displayName.orEmpty().ifBlank { "Learner" }
        val profile = profileFor(session.userId, name)
        val avatar = avatars[session.userId] ?: session.avatarUrl
        return AccountMe(
            userId = session.userId,
            email = email,
            rawEmail = email ?: "mock00000000000000000000@phone.placeholder.invalid",
            displayName = name,
            avatarUrl = avatar,
            rawAvatarUrl = avatar,
            emailVerified = if (email != null) isEmailVerified(session.userId) else false,
            isRoot = false,
            status = "active",
            phoneNumber = phoneNumber,
            hasPassword = hasPassword,
            linkedProviders = linkedProvidersFor(session.userId),
            profile = profile,
            sessionId = "sess-current",
            sessionExpiresAtMs = session.expiresAtMs ?: (clock.nowMs() + SEVEN_DAYS_MS),
        )
    }

    fun updateProfile(
        session: Session,
        patch: ProfilePatch,
        onNameChanged: (String) -> Unit,
    ): UserProfile {
        if (patch.isEmpty) throw AuthException(AuthError.Server, code = CODE_VALIDATION_FAILED)
        val current = profileFor(session.userId, session.displayName.orEmpty())
        val nextUsername = patch.username?.trim()?.lowercase() ?: current.username
        if (nextUsername != current.username) {
            if (!USERNAME_REGEX.matches(nextUsername)) {
                throw AuthException(AuthError.Server, code = CODE_INVALID_USERNAME)
            }
            if (nextUsername in RESERVED_USERNAMES) {
                throw AuthException(AuthError.Server, code = CODE_USERNAME_RESERVED)
            }
            if (profiles.any { (uid, p) -> uid != session.userId && p.username == nextUsername }) {
                throw AuthException(AuthError.Server, code = CODE_USERNAME_TAKEN)
            }
        }
        val nextBio = patch.bio ?: current.bio
        if (nextBio.length > MAX_BIO_LENGTH) {
            throw AuthException(AuthError.Server, code = CODE_VALIDATION_FAILED)
        }
        val nextCountry = when {
            patch.clearCountryCode -> null
            patch.countryCode != null -> {
                val cc = patch.countryCode.trim().uppercase()
                if (!COUNTRY_REGEX.matches(cc)) throw AuthException(AuthError.Server, code = CODE_VALIDATION_FAILED)
                cc
            }
            else -> current.countryCode
        }
        patch.name?.trim()?.let { newName ->
            if (newName.isEmpty() || newName.length > MAX_NAME_LENGTH) {
                throw AuthException(AuthError.Server, code = CODE_VALIDATION_FAILED)
            }
            onNameChanged(newName)
        }
        when {
            patch.clearImage -> avatars.remove(session.userId)
            patch.image != null -> avatars[session.userId] = patch.image
        }
        val updated = current.copy(
            username = nextUsername,
            bio = nextBio,
            countryCode = nextCountry,
            locale = patch.locale?.trim()?.takeIf { it.length in 2..35 } ?: current.locale,
            timezone = patch.timezone?.trim()?.takeIf { it.isNotEmpty() } ?: current.timezone,
            visibility = patch.visibility ?: current.visibility,
        )
        profiles[session.userId] = updated
        return updated
    }

    fun uploadAvatar(userId: String, dataUrl: String): AvatarUploadResult {
        val match = DATA_URL_REGEX.matchEntire(dataUrl)
            ?: throw AuthException(AuthError.Server, code = CODE_AVATAR_TYPE_NOT_ALLOWED)
        val encoded = match.groupValues[2]
        val decoded = runCatching { Base64.decode(encoded) }.getOrNull()
            ?: throw AuthException(AuthError.Server, code = CODE_AVATAR_TYPE_NOT_ALLOWED)
        if (decoded.isEmpty()) throw AuthException(AuthError.Server, code = CODE_AVATAR_TYPE_NOT_ALLOWED)
        if (decoded.size > AVATAR_MAX_BYTES) throw AuthException(AuthError.Server, code = CODE_AVATAR_TOO_LARGE)
        val seq = (++avatarSeq).toString().padStart(12, '0')
        val objectId = "00000000-0000-4000-8000-$seq"
        val imageUrl = "/v1/avatar/$objectId"
        // 演示态下本地直接用 dataUrl 作为可加载展示地址；objectId 与相对路径与后端契约一致。
        avatars[userId] = dataUrl
        return AvatarUploadResult(imageUrl = imageUrl, objectId = objectId, resolvedUrl = dataUrl)
    }

    fun sendVerificationEmail(email: String) {
        if (!EMAIL_REGEX.matches(email.trim())) throw AuthException(AuthError.InvalidEmail, code = "INVALID_EMAIL")
    }

    fun verifyEmail(token: String, latestUserId: String?) {
        val trimmed = token.trim()
        when {
            trimmed.isEmpty() || trimmed == "invalid" -> throw AuthException(AuthError.Server, code = "INVALID_TOKEN")
            trimmed == "expired" -> throw AuthException(AuthError.Server, code = "TOKEN_EXPIRED")
            else -> latestUserId?.let { emailVerifiedByUser[it] = true }
        }
    }

    fun resetPassword(token: String, newPassword: String) {
        val trimmed = token.trim()
        if (trimmed.isEmpty() || trimmed == "invalid") throw AuthException(AuthError.Server, code = "INVALID_TOKEN")
        if (trimmed == "expired") throw AuthException(AuthError.Server, code = "TOKEN_EXPIRED")
        if (newPassword.length < MIN_PASSWORD_LENGTH) throw AuthException(AuthError.WeakPassword, code = "PASSWORD_TOO_SHORT")
        if (newPassword.length > MAX_PASSWORD_LENGTH) throw AuthException(AuthError.WeakPassword, code = "PASSWORD_TOO_LONG")
    }

    fun validateEmailChange(currentEmail: String?, newEmail: String) {
        val trimmed = newEmail.trim().lowercase()
        if (!EMAIL_REGEX.matches(trimmed)) throw AuthException(AuthError.InvalidEmail, code = CODE_VALIDATION_FAILED)
        if (currentEmail != null && currentEmail.trim().lowercase() == trimmed) {
            throw AuthException(AuthError.Server, code = CODE_EMAIL_UNCHANGED)
        }
    }

    fun validateEmailBinding(hasRealEmail: Boolean, newEmail: String, newPassword: String) {
        if (hasRealEmail) throw AuthException(AuthError.Server, code = CODE_EMAIL_ALREADY_BOUND)
        if (!EMAIL_REGEX.matches(newEmail.trim())) throw AuthException(AuthError.InvalidEmail, code = CODE_VALIDATION_FAILED)
        if (newPassword.length < MIN_PASSWORD_LENGTH || newPassword.length > MAX_PASSWORD_LENGTH) {
            throw AuthException(AuthError.WeakPassword, code = CODE_VALIDATION_FAILED)
        }
    }

    fun registerPendingDeletion(phoneNumber: String, session: Session, cancelToken: String, dueAt: String) {
        val entry = PendingDeletionEntry(
            phoneNumber = phoneNumber,
            session = session,
            pending = PendingAccountDeletion(dueAt = dueAt, cancelToken = cancelToken),
        )
        pendingDeletionByPhone[phoneNumber] = entry
        pendingDeletionByToken[cancelToken] = entry
    }

    fun checkPhonePendingDeletion(phoneNumber: String) {
        val entry = pendingDeletionByPhone[phoneNumber] ?: return
        throw AuthException(
            error = AuthError.Server,
            code = CODE_ACCOUNT_DELETION_PENDING,
            message = "Account deletion pending",
            pendingDeletion = entry.pending,
        )
    }

    fun consumeCancelDeletionAndSignIn(cancelToken: String): Session {
        val trimmed = cancelToken.trim()
        val entry = pendingDeletionByToken.remove(trimmed)
            ?: throw AuthException(AuthError.Server, code = CODE_INVALID_CANCEL_TOKEN)
        pendingDeletionByPhone.remove(entry.phoneNumber)
        return entry.session
    }

    fun registerMailCancelToken(token: String, userId: String) {
        mailCancelTokens[token] = userId
    }

    fun cancelAccountDeletion(token: String) {
        val trimmed = token.trim()
        if (trimmed.length < MIN_DELETION_TOKEN_LENGTH) {
            throw AuthException(AuthError.Server, code = CODE_VALIDATION_FAILED)
        }
        if (trimmed == "invalid-deletion-token" || trimmed.startsWith("invalid")) {
            throw AuthException(AuthError.Server, code = CODE_INVALID_DELETION_TOKEN)
        }
        if (trimmed.startsWith("expired")) {
            throw AuthException(AuthError.Server, code = CODE_DELETION_NOT_PENDING)
        }
        mailCancelTokens.remove(trimmed)
    }

    fun exportMyData(session: Session, email: String?, phoneNumber: String?): String {
        val profile = profileFor(session.userId, session.displayName.orEmpty())
        val payload = buildJsonObject {
            put("exportedAt", Instant.fromEpochMilliseconds(clock.nowMs()).toString())
            putJsonObject("modules") {
                putJsonObject("identity") {
                    putJsonObject("user") {
                        put("id", session.userId)
                        put("name", session.displayName.orEmpty())
                        email?.let { put("email", it) }
                        phoneNumber?.let { put("phoneNumber", it) }
                    }
                    putJsonObject("profile") {
                        put("username", profile.username)
                        put("bio", profile.bio)
                        profile.countryCode?.let { put("countryCode", it) }
                        put("locale", profile.locale)
                        put("timezone", profile.timezone)
                        put("visibility", profile.visibility.wire)
                    }
                }
            }
        }
        return EJson.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), payload)
    }

    fun capabilities(session: Session): AccountCapabilities = AccountCapabilities(
        userId = session.userId,
        isRoot = false,
        platform = emptyList(),
        contexts = listOf("learner"),
    )

    fun setResourceCapabilitiesForTest(userId: String, entries: List<ResourceCapability>) {
        resourceCapsByUser[userId] = entries
    }

    fun resourceCapabilities(userId: String, scopeKind: String?, scopeId: String?): ResourceCapabilities =
        ResourceCapabilities(
            isRoot = false,
            resources = resourceCapsByUser[userId].orEmpty(),
        ).filter(scopeKind = scopeKind, scopeId = scopeId)

    private data class PendingDeletionEntry(
        val phoneNumber: String,
        val session: Session,
        val pending: PendingAccountDeletion,
    )

    companion object {
        const val CODE_VALIDATION_FAILED = "validation_failed"
        const val CODE_INVALID_USERNAME = "invalid_username"
        const val CODE_USERNAME_RESERVED = "username_reserved"
        const val CODE_USERNAME_TAKEN = "username_taken"
        const val CODE_EMAIL_UNCHANGED = "email_unchanged"
        const val CODE_EMAIL_ALREADY_BOUND = "email_already_bound"
        const val CODE_LAST_LOGIN_METHOD = "last_login_method"
        const val CODE_AVATAR_TOO_LARGE = "avatar_too_large"
        const val CODE_AVATAR_TYPE_NOT_ALLOWED = "avatar_type_not_allowed"
        const val CODE_ACCOUNT_DELETION_PENDING = "ACCOUNT_DELETION_PENDING"
        const val CODE_INVALID_CANCEL_TOKEN = "INVALID_CANCEL_TOKEN"
        const val CODE_INVALID_DELETION_TOKEN = "invalid_deletion_token"
        const val CODE_DELETION_NOT_PENDING = "deletion_not_pending"

        private val DATA_URL_REGEX = Regex("^data:(image/(?:png|jpeg|webp));base64,([A-Za-z0-9+/]+={0,2})$")
        private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,20}$")
        private val COUNTRY_REGEX = Regex("^[A-Z]{2}$")
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        private val RESERVED_USERNAMES = setOf(
            "admin", "root", "staff", "support", "system", "learn", "api",
            "help", "me", "moderator", "teacher", "official", "null", "undefined",
        )
        private const val AVATAR_MAX_BYTES = 2 * 1024 * 1024
        private const val MAX_BIO_LENGTH = 160
        private const val MAX_NAME_LENGTH = 80
        private const val MIN_PASSWORD_LENGTH = 12
        private const val MAX_PASSWORD_LENGTH = 128
        private const val MIN_DELETION_TOKEN_LENGTH = 16
        private const val SEVEN_DAYS_MS = 7L * 24 * 60 * 60 * 1000
    }
}
