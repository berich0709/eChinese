package com.echinese.feature.profile.me

import com.echinese.core.data.api.AccountMe
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.ProfilePatch
import com.echinese.core.data.api.ProfileVisibility
import com.echinese.core.data.api.UserProfile
import kotlinx.coroutines.CancellationException

/** 资料编辑面板中的草稿值（用于与初始值做 diff，只提交实际变更的字段）。 */
internal data class ProfileDraft(
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val countryCode: String = "",
    val visibility: ProfileVisibility = ProfileVisibility.Private,
)

internal sealed interface ProfileSaveResult {
    data class Saved(val profile: UserProfile) : ProfileSaveResult
    data class Failed(val messageKey: String) : ProfileSaveResult
}

internal sealed interface AvatarUploadUiResult {
    data class Uploaded(val avatarUrl: String) : AvatarUploadUiResult
    data class Failed(val messageKey: String) : AvatarUploadUiResult
}

/**
 * 拉取 `GET /v1/me` 并把最新的昵称、邮箱、头像 URL、邮箱验证状态、手机号与密码状态同步进本地会话。
 * 离线或接口失败返回 null，保留本地已有展示，绝不白屏或登出。
 */
internal suspend fun syncAccountMe(
    authApi: AuthApi?,
    account: AccountRepository,
): AccountMe? {
    val current = account.session.value
    if (authApi == null || current == null || current.guest) return null
    return try {
        val me = authApi.fetchMe(current)
        val updated = current.copy(
            displayName = me.displayName.ifBlank { current.displayName },
            email = me.email ?: current.email,
            avatarUrl = me.avatarUrl,
            emailVerified = me.emailVerified,
            phoneNumber = me.phoneNumber,
            hasPassword = me.hasPassword,
            expiresAtMs = me.sessionExpiresAtMs ?: current.expiresAtMs,
        )
        if (updated != current) account.updateSession(updated)
        me
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

/**
 * 提交完整资料修改（REQ-016）：
 * - 客户端先校验昵称非空、用户名格式、简介长度与国家代码格式；
 * - 仅将实际变化的字段装入 [ProfilePatch]（避免未改 username 时误触发 30 天冷却）；
 * - 调用 `PATCH /v1/me/profile` 成功后同步更新本地会话昵称，返回最新 [UserProfile]。
 */
internal suspend fun saveAccountProfile(
    authApi: AuthApi?,
    account: AccountRepository,
    original: ProfileDraft,
    draft: ProfileDraft,
    currentProfile: UserProfile,
): ProfileSaveResult {
    val nextName = draft.displayName.trim()
    if (nextName.isEmpty() || nextName.length > MAX_NAME_LEN) {
        return ProfileSaveResult.Failed(EDIT_ERROR_EMPTY)
    }
    val nextUsername = draft.username.trim().lowercase()
    val origUsername = original.username.trim().lowercase()
    val usernameChanged = nextUsername.isNotEmpty() && nextUsername != origUsername
    if (usernameChanged && !USERNAME_PATTERN.matches(nextUsername)) {
        return ProfileSaveResult.Failed(EDIT_ERROR_USERNAME_INVALID)
    }
    val nextBio = draft.bio.trim()
    if (nextBio.length > MAX_BIO_LEN) {
        return ProfileSaveResult.Failed(EDIT_ERROR_VALIDATION)
    }
    val nextCountry = draft.countryCode.trim().uppercase()
    if (nextCountry.isNotEmpty() && !COUNTRY_PATTERN.matches(nextCountry)) {
        return ProfileSaveResult.Failed(EDIT_ERROR_COUNTRY_INVALID)
    }

    val current = account.session.value
    if (current == null || current.guest) return ProfileSaveResult.Failed(EDIT_ERROR_SESSION_EXPIRED)

    val origCountry = original.countryCode.trim().uppercase()
    val patch = ProfilePatch(
        name = nextName.takeIf { it != original.displayName.trim() },
        username = nextUsername.takeIf { usernameChanged },
        bio = nextBio.takeIf { it != original.bio.trim() },
        countryCode = nextCountry.takeIf { it.isNotEmpty() && it != origCountry },
        clearCountryCode = nextCountry.isEmpty() && origCountry.isNotEmpty(),
        visibility = draft.visibility.takeIf { it != original.visibility },
    )
    if (patch.isEmpty) return ProfileSaveResult.Saved(currentProfile)

    if (authApi == null) {
        if (patch.name != null) account.updateSession(current.copy(displayName = nextName))
        return ProfileSaveResult.Saved(
            currentProfile.copy(
                username = patch.username ?: currentProfile.username,
                bio = patch.bio ?: currentProfile.bio,
                countryCode = when {
                    patch.clearCountryCode -> null
                    patch.countryCode != null -> patch.countryCode
                    else -> currentProfile.countryCode
                },
                visibility = patch.visibility ?: currentProfile.visibility,
            ),
        )
    }

    return try {
        val updatedProfile = authApi.updateProfile(current, patch)
        if (patch.name != null) {
            account.updateSession(current.copy(displayName = nextName))
        }
        ProfileSaveResult.Saved(updatedProfile)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: AuthException) {
        ProfileSaveResult.Failed(profileErrorKey(failure))
    } catch (_: Exception) {
        ProfileSaveResult.Failed(EDIT_ERROR_GENERIC)
    }
}

/**
 * 上传头像并绑定到当前账号（REQ-016）：
 * 1. `POST /v1/me/avatar` 上传 data URL 拿服务端相对地址与 objectId；
 * 2. `PATCH /v1/me/profile { image = uploaded.imageUrl }` 落库并清理旧头像对象；
 * 3. 更新本地 `Session.avatarUrl = uploaded.resolvedUrl`。
 */
internal suspend fun uploadAccountAvatar(
    authApi: AuthApi?,
    account: AccountRepository,
    dataUrl: String,
): AvatarUploadUiResult {
    val current = account.session.value
    if (current == null || current.guest) return AvatarUploadUiResult.Failed(EDIT_ERROR_SESSION_EXPIRED)
    if (authApi == null) return AvatarUploadUiResult.Failed(EDIT_AVATAR_ERR_UPLOAD)
    return try {
        val uploaded = authApi.uploadAvatar(current, dataUrl)
        authApi.updateProfile(current, ProfilePatch(image = uploaded.imageUrl))
        account.updateSession(current.copy(avatarUrl = uploaded.resolvedUrl))
        AvatarUploadUiResult.Uploaded(uploaded.resolvedUrl)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: AuthException) {
        AvatarUploadUiResult.Failed(avatarErrorKey(failure))
    } catch (_: Exception) {
        AvatarUploadUiResult.Failed(EDIT_AVATAR_ERR_UPLOAD)
    }
}

internal fun profileErrorKey(failure: AuthException): String = when (failure.code) {
    "username_taken" -> EDIT_ERROR_USERNAME_TAKEN
    "username_reserved" -> EDIT_ERROR_USERNAME_RESERVED
    "username_cooldown" -> EDIT_ERROR_USERNAME_COOLDOWN
    "invalid_username" -> EDIT_ERROR_USERNAME_INVALID
    "validation_failed" -> EDIT_ERROR_VALIDATION
    else -> updateNameErrorKey(failure.error)
}

internal fun avatarErrorKey(failure: AuthException): String = when (failure.code) {
    "avatar_too_large" -> EDIT_AVATAR_ERR_TOO_LARGE
    "avatar_type_not_allowed" -> EDIT_AVATAR_ERR_TYPE
    "avatar_upload_failed" -> EDIT_AVATAR_ERR_UPLOAD
    else -> when (failure.error) {
        AuthError.Unauthenticated -> EDIT_ERROR_SESSION_EXPIRED
        AuthError.Network -> EDIT_ERROR_NETWORK
        AuthError.TooFrequent -> EDIT_ERROR_TOO_FREQUENT
        else -> EDIT_AVATAR_ERR_UPLOAD
    }
}

internal const val EDIT_ERROR_USERNAME_INVALID = "profile.v6.edit.error.username_invalid"
internal const val EDIT_ERROR_USERNAME_TAKEN = "profile.v6.edit.error.username_taken"
internal const val EDIT_ERROR_USERNAME_RESERVED = "profile.v6.edit.error.username_reserved"
internal const val EDIT_ERROR_USERNAME_COOLDOWN = "profile.v6.edit.error.username_cooldown"
internal const val EDIT_ERROR_COUNTRY_INVALID = "profile.v6.edit.error.country_invalid"
internal const val EDIT_ERROR_VALIDATION = "profile.v6.edit.error.validation"
internal const val EDIT_AVATAR_ERR_TOO_LARGE = "profile.v6.edit.avatar.err_too_large"
internal const val EDIT_AVATAR_ERR_TYPE = "profile.v6.edit.avatar.err_type"
internal const val EDIT_AVATAR_ERR_UPLOAD = "profile.v6.edit.avatar.err_upload"

internal const val MAX_NAME_LEN = 80
internal const val MAX_USERNAME_LEN = 20
internal const val MAX_BIO_LEN = 160
private val USERNAME_PATTERN = Regex("^[a-z0-9_]{3,20}$")
private val COUNTRY_PATTERN = Regex("^[A-Z]{2}$")
