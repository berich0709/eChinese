package com.echinese.core.data.net

import kotlinx.serialization.Serializable

/*
 * REQ-016 / 017 / 018 身份、完整资料、头像上传、认证绑定、个人数据导出与能力查询的请求 / 响应体。
 * 字段名严格对齐后端 learn/packages/core/identity/contracts/src/{iam.ts, phone-login.ts, privacy.ts}
 * 与 packages/core/api-client/src/auth.ts。
 */

@Serializable
internal data class MeUserDto(
    val id: String = "",
    val email: String = "",
    val name: String = "",
    val image: String? = null,
    val emailVerified: Boolean = false,
    val createdAt: String? = null,
    val isRoot: Boolean = false,
    val status: String = "active",
    val phoneNumber: String? = null,
    val hasPassword: Boolean = true,
    val linkedProviders: List<String> = emptyList(),
)

@Serializable
internal data class MeProfileDto(
    val username: String = "",
    val bio: String = "",
    val countryCode: String? = null,
    val locale: String = "id",
    val timezone: String = "UTC",
    val visibility: String = "private",
)

@Serializable
internal data class MeSessionDto(
    val id: String = "",
    val expiresAt: String? = null,
)

@Serializable
internal data class MeResponseDto(
    val user: MeUserDto? = null,
    val profile: MeProfileDto? = null,
    val session: MeSessionDto? = null,
)

@Serializable
internal data class UploadAvatarRequest(val image: String)

@Serializable
internal data class UploadAvatarResponseDto(
    val imageUrl: String = "",
    val objectId: String = "",
)

@Serializable
internal data class ResetPasswordRequest(val token: String, val newPassword: String)

@Serializable
internal data class EmailChangeRequest(val newEmail: String)

@Serializable
internal data class EmailBindingRequest(val newEmail: String, val newPassword: String)

@Serializable
internal data class CancelDeletionAndSignInRequest(val cancelToken: String)

@Serializable
internal data class CancelAccountDeletionRequest(val token: String)

@Serializable
internal data class CapabilitiesResponseDto(
    val userId: String = "",
    val isRoot: Boolean = false,
    val platform: List<String> = emptyList(),
    val contexts: List<String> = emptyList(),
)

@Serializable
internal data class ResourceCapabilityDto(
    val scopeKind: String = "",
    val scopeId: String = "",
    val permissions: List<String> = emptyList(),
)

@Serializable
internal data class ResourceCapabilitiesResponseDto(
    val isRoot: Boolean = false,
    val resources: List<ResourceCapabilityDto> = emptyList(),
)
