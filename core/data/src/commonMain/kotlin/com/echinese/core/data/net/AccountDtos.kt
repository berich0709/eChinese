package com.echinese.core.data.net

import kotlinx.serialization.Serializable

/*
 * 账号安全类接口（REQ-002~005）的请求 / 响应体，字段名与 learn identity 契约一致
 * （contracts/src/iam.ts、phone-login.ts；better-auth 插件端点不进 OpenAPI）。
 * 响应字段都给默认值：服务端裁剪字段时不崩溃，EJson 忽略多出来的字段。
 */

/** POST /v1/auth/update-user：better-auth 原生端点，只改显示昵称。 */
@Serializable
internal data class UpdateUserRequest(val name: String)

/** POST /v1/me/password。 */
@Serializable
internal data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

@Serializable
internal data class SessionSummaryDto(
    val id: String = "",
    val createdAt: String? = null,
    val expiresAt: String? = null,
    val ipAddress: String? = null,
    val userAgent: String? = null,
    val current: Boolean = false,
)

@Serializable
internal data class SessionListDto(val sessions: List<SessionSummaryDto> = emptyList())

@Serializable
internal data class LoginHistoryEventDto(
    val id: String = "",
    val action: String = "",
    val occurredAt: String? = null,
)

@Serializable
internal data class LoginHistoryDto(val events: List<LoginHistoryEventDto> = emptyList())

@Serializable
internal data class LegalDocumentDto(
    val type: String = "",
    val version: String = "",
    val effectiveAt: String = "",
)

@Serializable
internal data class ConsentRecordDto(
    val type: String = "",
    val version: String = "",
    val acceptedAt: String? = null,
    val locale: String = "",
)

@Serializable
internal data class ConsentsDto(
    val current: List<LegalDocumentDto> = emptyList(),
    val accepted: List<ConsentRecordDto> = emptyList(),
    val upToDate: Boolean = true,
)

/** POST /v1/me/consents：documents 必须恰好覆盖当前全部文档（否则 422 consent_version_mismatch）。 */
@Serializable
internal data class AcceptConsentsRequest(val documents: List<ConsentDocumentDto>, val locale: String)

@Serializable
internal data class ConsentDocumentDto(val type: String, val version: String)

@Serializable
internal data class LoginOptionsDto(
    val phone: Boolean = false,
    val wechat: Boolean = false,
    val apple: Boolean = false,
    val google: Boolean = false,
)

/** POST /v1/auth/phone-number/send-otp。 */
@Serializable
internal data class SendPhoneOtpRequest(val phoneNumber: String)

/** POST /v1/auth/phone-number/verify：登录时不带 updatePhoneNumber（未注册的号码自动建号）。 */
@Serializable
internal data class VerifyPhoneOtpRequest(val phoneNumber: String, val code: String)
