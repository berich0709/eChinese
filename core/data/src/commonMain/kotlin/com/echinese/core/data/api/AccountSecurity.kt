package com.echinese.core.data.api

/*
 * 账号与安全（REQ-003 / 004 / 005）在 [AuthApi] 上用到的客户端模型。
 * 与后端 learn identity 契约（contracts/src/iam.ts、phone-login.ts）一一对应，只保留界面需要的字段；
 * 时间统一转成毫秒（解析失败为 null，界面显示「—」而不是崩溃）。
 */

/** 登录设备（GET /v1/me/sessions 的一项）：ip / ua 由后端脱敏；[current] = 本设备。 */
data class DeviceSession(
    val id: String,
    val createdAtMs: Long? = null,
    val expiresAtMs: Long? = null,
    val ipAddress: String? = null,
    val userAgent: String? = null,
    val current: Boolean = false,
)

/** 登录记录（GET /v1/me/login-history 的一项），时间倒序。 */
data class LoginEvent(
    val id: String,
    /** true = 登录（user.signed_in），false = 退出（user.signed_out）。 */
    val signedIn: Boolean,
    val occurredAtMs: Long? = null,
)

/** 当前生效的法律文档：[type] = terms / privacy；[effectiveAt] 是 ISO 日期（如 2026-11-11）。 */
data class LegalDocument(
    val type: String,
    val version: String,
    val effectiveAt: String = "",
)

/** 用户已接受的版本记录。 */
data class ConsentRecord(
    val type: String,
    val version: String,
    val acceptedAtMs: Long? = null,
    val locale: String = "",
)

/** GET / POST /v1/me/consents 的结果：[upToDate] = 当前全部文档都已同意。 */
data class ConsentStatus(
    val current: List<LegalDocument> = emptyList(),
    val accepted: List<ConsentRecord> = emptyList(),
    val upToDate: Boolean = true,
)

/** GET /v1/login-options：邮箱密码始终可用不列出；某项为 true 才显示对应入口。 */
data class LoginOptions(
    val phone: Boolean = false,
    val wechat: Boolean = false,
    val apple: Boolean = false,
    val google: Boolean = false,
)
