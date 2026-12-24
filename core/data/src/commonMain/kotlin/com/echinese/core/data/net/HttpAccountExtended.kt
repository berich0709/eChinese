package com.echinese.core.data.net

import com.echinese.core.data.api.AccountCapabilities
import com.echinese.core.data.api.AccountMe
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.AvatarUploadResult
import com.echinese.core.data.api.ProfilePatch
import com.echinese.core.data.api.ProfileVisibility
import com.echinese.core.data.api.ResourceCapabilities
import com.echinese.core.data.api.ResourceCapability
import com.echinese.core.data.api.UserProfile
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 完整用户资料、头像上传、安全认证绑定、个人数据导出与能力查询（REQ-016 / 017 / 018）的 HTTP 实现。
 * 挂在 [HttpAuthApi] 下面，共用 [AuthTransport] 与 Bearer 鉴权约定，确保单文件 ≤ 400 行。
 */
internal class AccountExtendedCalls(
    private val http: AuthTransport,
    private val toSession: suspend (HttpResponse) -> Session,
) {
    private val client get() = http.client

    fun resolveAvatarUrl(imageOrObjectId: String?): String? = http.resolveAvatarUrl(imageOrObjectId)

    // ---- REQ-016：完整资料与头像 ----

    suspend fun fetchMe(session: Session): AccountMe = http.call {
        val signedIn = http.requireSession(session)
        val response = client.get(http.endpoint(PATH_ME)) { bearer(signedIn) }
        val dto = http.decode(readOrThrow(response), MeResponseDto.serializer())
        val user = dto.user?.takeIf { it.id.isNotBlank() }
            ?: throw AuthException(AuthError.Server, code = AuthTransport.INVALID_RESPONSE)
        val profile = (dto.profile ?: MeProfileDto()).toModel()
        AccountMe(
            userId = user.id,
            email = realEmail(user.email),
            rawEmail = user.email,
            displayName = user.name,
            avatarUrl = http.resolveAvatarUrl(user.image),
            rawAvatarUrl = user.image,
            emailVerified = user.emailVerified,
            isRoot = user.isRoot,
            status = user.status,
            phoneNumber = user.phoneNumber?.takeIf { it.isNotBlank() },
            hasPassword = user.hasPassword,
            linkedProviders = user.linkedProviders
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct(),
            profile = profile,
            sessionId = dto.session?.id.orEmpty(),
            sessionExpiresAtMs = AuthTransport.parseIsoMs(dto.session?.expiresAt),
        )
    }

    suspend fun fetchProfile(session: Session): UserProfile = http.call {
        val signedIn = http.requireSession(session)
        val response = client.get(http.endpoint(PATH_ME_PROFILE)) { bearer(signedIn) }
        http.decode(readOrThrow(response), MeProfileDto.serializer()).toModel()
    }

    suspend fun updateProfile(session: Session, patch: ProfilePatch): UserProfile = http.call {
        val signedIn = http.requireSession(session)
        if (patch.isEmpty) throw AuthException(AuthError.Server, code = CODE_VALIDATION_FAILED)
        val body = buildProfilePatchJson(patch)
        if (body.isEmpty()) throw AuthException(AuthError.Server, code = CODE_VALIDATION_FAILED)
        val response = client.patch(http.endpoint(PATH_ME_PROFILE)) {
            bearer(signedIn)
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        http.decode(readOrThrow(response), MeProfileDto.serializer()).toModel()
    }

    suspend fun uploadAvatar(session: Session, dataUrl: String): AvatarUploadResult = http.call {
        val signedIn = http.requireSession(session)
        val response = client.post(http.endpoint(PATH_ME_AVATAR)) {
            bearer(signedIn)
            contentType(ContentType.Application.Json)
            setBody(UploadAvatarRequest(image = dataUrl))
        }
        val dto = http.decode(readOrThrow(response), UploadAvatarResponseDto.serializer())
        if (dto.imageUrl.isBlank() || dto.objectId.isBlank()) {
            throw AuthException(AuthError.Server, code = AuthTransport.INVALID_RESPONSE)
        }
        val resolved = http.resolveAvatarUrl(dto.imageUrl) ?: dto.imageUrl
        AvatarUploadResult(imageUrl = dto.imageUrl, objectId = dto.objectId, resolvedUrl = resolved)
    }

    // ---- REQ-017：认证与绑定闭环 ----

    suspend fun sendVerificationEmail(email: String, callbackUrl: String?): Unit = http.call {
        val payload = buildJsonObject {
            put("email", email.trim())
            callbackUrl?.trim()?.takeIf { it.isNotEmpty() }?.let { put("callbackURL", it) }
        }
        val response = client.post(http.endpoint(PATH_SEND_VERIFICATION_EMAIL)) {
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        http.ensureSuccess(response)
    }

    suspend fun verifyEmail(token: String): Unit = http.call {
        val response = client.get(http.endpoint(PATH_VERIFY_EMAIL)) {
            parameter("token", token.trim())
        }
        http.ensureSuccess(response)
    }

    suspend fun resetPassword(token: String, newPassword: String): Unit = http.call {
        val response = client.post(http.endpoint(PATH_RESET_PASSWORD)) {
            contentType(ContentType.Application.Json)
            setBody(ResetPasswordRequest(token = token.trim(), newPassword = newPassword))
        }
        http.ensureSuccess(response)
    }

    suspend fun requestEmailChange(session: Session, newEmail: String): Unit = http.call {
        val signedIn = http.requireSession(session)
        val response = client.post(http.endpoint(PATH_EMAIL_CHANGE)) {
            bearer(signedIn)
            contentType(ContentType.Application.Json)
            setBody(EmailChangeRequest(newEmail = newEmail.trim()))
        }
        http.ensureSuccess(response)
    }

    suspend fun bindEmail(session: Session, newEmail: String, newPassword: String): Unit = http.call {
        val signedIn = http.requireSession(session)
        val response = client.post(http.endpoint(PATH_EMAIL_BINDING)) {
            bearer(signedIn)
            contentType(ContentType.Application.Json)
            setBody(EmailBindingRequest(newEmail = newEmail.trim(), newPassword = newPassword))
        }
        http.ensureSuccess(response)
    }

    suspend fun unbindPhoneNumber(session: Session): Unit = http.call {
        val signedIn = http.requireSession(session)
        val response = client.delete(http.endpoint(PATH_PHONE_NUMBER)) { bearer(signedIn) }
        http.ensureSuccess(response)
    }

    suspend fun unlinkSocialAccount(session: Session, provider: String): Unit = http.call {
        val signedIn = http.requireSession(session)
        val clean = provider.trim().lowercase()
        if (clean.isEmpty()) throw AuthException(AuthError.Server, code = CODE_VALIDATION_FAILED)
        val response = client.delete(http.endpoint("$PATH_SOCIAL_ACCOUNTS/${clean.encodeURLPathPart()}")) {
            bearer(signedIn)
        }
        http.ensureSuccess(response)
    }

    suspend fun cancelDeletionAndSignIn(cancelToken: String): Session = http.call {
        val response = client.post(http.endpoint(PATH_CANCEL_DELETION_SIGN_IN)) {
            contentType(ContentType.Application.Json)
            setBody(CancelDeletionAndSignInRequest(cancelToken = cancelToken.trim()))
        }
        toSession(response)
    }

    suspend fun cancelAccountDeletion(token: String): Unit = http.call {
        val response = client.post(http.endpoint(PATH_CANCEL_DELETION)) {
            contentType(ContentType.Application.Json)
            setBody(CancelAccountDeletionRequest(token = token.trim()))
        }
        http.ensureSuccess(response)
    }

    // ---- REQ-018：个人数据导出与能力查询 ----

    suspend fun exportMyData(session: Session): String = http.call {
        val signedIn = http.requireSession(session)
        val response = client.get(http.endpoint(PATH_EXPORT)) { bearer(signedIn) }
        val raw = readOrThrow(response).trim()
        if (raw.isEmpty() || runCatching { EJson.parseToJsonElement(raw) }.isFailure) {
            throw AuthException(AuthError.Server, code = AuthTransport.INVALID_RESPONSE)
        }
        raw
    }

    suspend fun capabilities(session: Session): AccountCapabilities = http.call {
        val signedIn = http.requireSession(session)
        val response = client.get(http.endpoint(PATH_CAPABILITIES)) { bearer(signedIn) }
        val dto = http.decode(readOrThrow(response), CapabilitiesResponseDto.serializer())
        AccountCapabilities(
            userId = dto.userId.ifBlank { signedIn.userId },
            isRoot = dto.isRoot,
            platform = dto.platform.filter { it.isNotBlank() },
            contexts = dto.contexts.filter { it.isNotBlank() }.ifEmpty { listOf(CONTEXT_LEARNER) },
        )
    }

    suspend fun resourceCapabilities(
        session: Session,
        scopeKind: String?,
        scopeId: String?,
    ): ResourceCapabilities = http.call {
        val signedIn = http.requireSession(session)
        val response = client.get(http.endpoint(PATH_RESOURCE_CAPABILITIES)) { bearer(signedIn) }
        val dto = http.decode(readOrThrow(response), ResourceCapabilitiesResponseDto.serializer())
        ResourceCapabilities(
            isRoot = dto.isRoot,
            resources = dto.resources
                .filter { it.scopeKind.isNotBlank() && it.scopeId.isNotBlank() }
                .map { entry ->
                    ResourceCapability(
                        scopeKind = entry.scopeKind,
                        scopeId = entry.scopeId,
                        permissions = entry.permissions.filter { it.isNotBlank() },
                    )
                },
        ).filter(scopeKind = scopeKind, scopeId = scopeId)
    }

    private suspend fun readOrThrow(response: HttpResponse): String {
        if (!response.status.isSuccess()) throw http.toAuthException(response)
        return response.bodyAsText()
    }

    private fun MeProfileDto.toModel(): UserProfile = UserProfile(
        username = username,
        bio = bio,
        countryCode = countryCode?.takeIf { it.isNotBlank() },
        locale = locale.ifBlank { DEFAULT_LOCALE },
        timezone = timezone.ifBlank { DEFAULT_TIMEZONE },
        visibility = ProfileVisibility.fromWire(visibility),
    )

    private fun buildProfilePatchJson(patch: ProfilePatch): JsonObject = buildJsonObject {
        patch.name?.let { put("name", it) }
        patch.username?.let { put("username", it) }
        patch.bio?.let { put("bio", it) }
        when {
            patch.clearCountryCode -> put("countryCode", JsonNull)
            patch.countryCode != null -> put("countryCode", patch.countryCode.trim().uppercase())
        }
        when {
            patch.clearImage -> put("image", JsonNull)
            patch.image != null -> put("image", patch.image)
        }
        patch.locale?.let { put("locale", it) }
        patch.timezone?.let { put("timezone", it) }
        patch.visibility?.let { put("visibility", it.wire) }
    }

    private companion object {
        const val PATH_ME = "v1/me"
        const val PATH_ME_PROFILE = "v1/me/profile"
        const val PATH_ME_AVATAR = "v1/me/avatar"
        const val PATH_SEND_VERIFICATION_EMAIL = "v1/auth/send-verification-email"
        const val PATH_VERIFY_EMAIL = "v1/auth/verify-email"
        const val PATH_RESET_PASSWORD = "v1/auth/reset-password"
        const val PATH_EMAIL_CHANGE = "v1/me/email-change"
        const val PATH_EMAIL_BINDING = "v1/me/email-binding"
        const val PATH_PHONE_NUMBER = "v1/me/phone-number"
        const val PATH_SOCIAL_ACCOUNTS = "v1/me/social-accounts"
        const val PATH_CANCEL_DELETION_SIGN_IN = "v1/auth/account-deletion/cancel-and-sign-in"
        const val PATH_CANCEL_DELETION = "v1/me/deletion-request/cancel"
        const val PATH_EXPORT = "v1/me/export"
        const val PATH_CAPABILITIES = "v1/me/capabilities"
        const val PATH_RESOURCE_CAPABILITIES = "v1/me/resource-capabilities"
        const val CODE_VALIDATION_FAILED = "validation_failed"
        const val CONTEXT_LEARNER = "learner"
        const val DEFAULT_LOCALE = "id"
        const val DEFAULT_TIMEZONE = "UTC"
    }
}
