package com.echinese.core.data.net

import kotlinx.serialization.Serializable

/*
 * better-auth（/v1/auth/…）与后端 /v1/me/… 的请求 / 响应体（sop/22 的后端实测）。
 * 只声明客户端用到的字段：响应体里多出来的字段由 EJson 的 ignoreUnknownKeys 忽略；
 * 可能缺省的字段都用 nullable + 默认值，避免服务端裁剪字段时解析崩溃。
 */

@Serializable
internal data class SignInRequest(val email: String, val password: String)

@Serializable
internal data class SignUpRequest(val email: String, val password: String, val name: String)

@Serializable
internal data class PasswordResetRequest(val email: String)

@Serializable
internal data class DeleteAccountRequest(val currentPassword: String)

/** POST /v1/auth/sign-out 需要一个合法 JSON 体；后端不读字段。 */
@Serializable
internal class EmptyRequest

@Serializable
internal data class AuthUserDto(
    val id: String? = null,
    val name: String? = null,
    val email: String? = null,
    val image: String? = null,
    val emailVerified: Boolean? = null,
    val phoneNumber: String? = null,
)

/** sign-in / sign-up 的响应；[token] 不单独使用，凭证以 Set-Cookie 为准。 */
@Serializable
internal data class AuthResponseDto(
    val token: String? = null,
    val user: AuthUserDto? = null,
)

@Serializable
internal data class RemoteSessionDto(val expiresAt: String? = null)

/** GET /v1/auth/get-session：会话失效时响应体整体是 null。 */
@Serializable
internal data class GetSessionResponseDto(
    val session: RemoteSessionDto? = null,
    val user: AuthUserDto? = null,
)

/** POST /v1/me/deletion-request 的响应。 */
@Serializable
internal data class DeletionResponseDto(
    val requested: Boolean? = null,
    val dueAt: String? = null,
)
