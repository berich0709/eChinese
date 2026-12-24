package com.echinese.core.data.net

import com.echinese.core.data.api.ConsentRecord
import com.echinese.core.data.api.ConsentStatus
import com.echinese.core.data.api.DeviceSession
import com.echinese.core.data.api.LegalDocument
import com.echinese.core.data.api.LoginEvent
import com.echinese.core.data.api.LoginOptions
import com.echinese.core.model.account.Session
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException

/**
 * 账号资料与安全（REQ-002~005）的 HTTP 调用，挂在 [HttpAuthApi] 下面（共用 [AuthTransport]）。
 *
 * 所有需要登录的请求只带 Bearer；后端 RFC 9457 的 `code` 保留在 [AuthException.code] 里，界面按码给文案。
 * [toSession] 由 [HttpAuthApi] 提供：手机号验证成功的响应与邮箱登录同形（user + set-auth-token）。
 */
internal class AccountSecurityCalls(
    private val http: AuthTransport,
    private val toSession: suspend (HttpResponse) -> Session,
) {
    private val client get() = http.client

    /** 上一次成功拿到的登录方式；请求失败时回退到它，从未成功过就是全 false（REQ-005）。 */
    private var lastOptions: LoginOptions? = null

    suspend fun updateDisplayName(session: Session, name: String): Session = http.call {
        val signedIn = http.requireSession(session)
        val response = client.post(http.endpoint(PATH_UPDATE_USER)) {
            bearer(signedIn)
            contentType(ContentType.Application.Json)
            setBody(UpdateUserRequest(name))
        }
        http.ensureSuccess(response)
        signedIn.copy(displayName = name)
    }

    suspend fun changePassword(session: Session, currentPassword: String, newPassword: String): Unit = http.call {
        val signedIn = http.requireSession(session)
        val response = client.post(http.endpoint(PATH_PASSWORD)) {
            bearer(signedIn)
            contentType(ContentType.Application.Json)
            setBody(ChangePasswordRequest(currentPassword, newPassword))
        }
        http.ensureSuccess(response)
    }

    suspend fun listSessions(session: Session): List<DeviceSession> = http.call {
        val signedIn = http.requireSession(session)
        val response = client.get(http.endpoint(PATH_SESSIONS)) { bearer(signedIn) }
        val text = readOrThrow(response)
        http.decode(text, SessionListDto.serializer()).sessions
            .filter { it.id.isNotBlank() }
            .map {
                DeviceSession(
                    id = it.id,
                    createdAtMs = AuthTransport.parseIsoMs(it.createdAt),
                    expiresAtMs = AuthTransport.parseIsoMs(it.expiresAt),
                    ipAddress = it.ipAddress,
                    userAgent = it.userAgent,
                    current = it.current,
                )
            }
    }

    suspend fun revokeSession(session: Session, sessionId: String): Unit = http.call {
        val signedIn = http.requireSession(session)
        val response = client.delete(http.endpoint("$PATH_SESSIONS/${sessionId.encodeURLPathPart()}")) {
            bearer(signedIn)
        }
        http.ensureSuccess(response)
    }

    suspend fun loginHistory(session: Session, limit: Int): List<LoginEvent> = http.call {
        val signedIn = http.requireSession(session)
        val response = client.get(http.endpoint(PATH_LOGIN_HISTORY)) {
            bearer(signedIn)
            parameter("limit", limit.coerceIn(1, MAX_HISTORY))
        }
        val text = readOrThrow(response)
        http.decode(text, LoginHistoryDto.serializer()).events
            .filter { it.id.isNotBlank() }
            .map {
                LoginEvent(
                    id = it.id,
                    signedIn = it.action != ACTION_SIGNED_OUT,
                    occurredAtMs = AuthTransport.parseIsoMs(it.occurredAt),
                )
            }
    }

    suspend fun consents(session: Session): ConsentStatus = http.call {
        val signedIn = http.requireSession(session)
        val response = client.get(http.endpoint(PATH_CONSENTS)) { bearer(signedIn) }
        http.decode(readOrThrow(response), ConsentsDto.serializer()).toModel()
    }

    suspend fun acceptConsents(session: Session, documents: List<LegalDocument>, locale: String): ConsentStatus =
        http.call {
            val signedIn = http.requireSession(session)
            val response = client.post(http.endpoint(PATH_CONSENTS)) {
                bearer(signedIn)
                contentType(ContentType.Application.Json)
                setBody(
                    AcceptConsentsRequest(
                        documents = documents.map { ConsentDocumentDto(it.type, it.version) },
                        locale = consentLocale(locale),
                    ),
                )
            }
            http.decode(readOrThrow(response), ConsentsDto.serializer()).toModel()
        }

    /** 公开接口，不带凭证；任何失败都回退到上次成功的结果（没有就是全 false），不抛异常。 */
    suspend fun loginOptions(): LoginOptions {
        val fetched = try {
            http.call {
                val response = client.get(http.endpoint(PATH_LOGIN_OPTIONS))
                val dto = http.decode(readOrThrow(response), LoginOptionsDto.serializer())
                LoginOptions(phone = dto.phone, wechat = dto.wechat, apple = dto.apple, google = dto.google)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (fetched != null) lastOptions = fetched
        return fetched ?: lastOptions ?: LoginOptions()
    }

    suspend fun sendPhoneOtp(phoneNumber: String): Unit = http.call {
        val response = client.post(http.endpoint(PATH_SEND_OTP)) {
            contentType(ContentType.Application.Json)
            setBody(SendPhoneOtpRequest(phoneNumber))
        }
        http.ensureSuccess(response)
    }

    suspend fun verifyPhoneOtp(phoneNumber: String, code: String): Session = http.call {
        val response = client.post(http.endpoint(PATH_VERIFY_OTP)) {
            contentType(ContentType.Application.Json)
            setBody(VerifyPhoneOtpRequest(phoneNumber, code))
        }
        toSession(response)
    }

    private suspend fun readOrThrow(response: HttpResponse): String {
        if (!response.status.isSuccess()) throw http.toAuthException(response)
        return response.bodyAsText()
    }

    private fun ConsentsDto.toModel(): ConsentStatus = ConsentStatus(
        current = current.filter { it.type.isNotBlank() && it.version.isNotBlank() }
            .map { LegalDocument(it.type, it.version, it.effectiveAt) },
        accepted = accepted.filter { it.type.isNotBlank() }
            .map { ConsentRecord(it.type, it.version, AuthTransport.parseIsoMs(it.acceptedAt), it.locale) },
        upToDate = upToDate,
    )

    private companion object {
        const val PATH_UPDATE_USER = "v1/auth/update-user"
        const val PATH_PASSWORD = "v1/me/password"
        const val PATH_SESSIONS = "v1/me/sessions"
        const val PATH_LOGIN_HISTORY = "v1/me/login-history"
        const val PATH_CONSENTS = "v1/me/consents"
        const val PATH_LOGIN_OPTIONS = "v1/login-options"
        const val PATH_SEND_OTP = "v1/auth/phone-number/send-otp"
        const val PATH_VERIFY_OTP = "v1/auth/phone-number/verify"
        const val ACTION_SIGNED_OUT = "user.signed_out"
        const val MAX_HISTORY = 50
    }
}

/** 后端要求 locale 2–35 个字符；界面语言为空等异常情况退回 id。 */
internal fun consentLocale(locale: String): String {
    val trimmed = locale.trim()
    return if (trimmed.length in 2..35) trimmed else "id"
}

/** 只有手机号 / 微信 / Apple 的账号，后端给的是占位邮箱（不显示、不当作邮箱登录）。 */
internal fun realEmail(email: String?): String? =
    email?.takeUnless { PLACEHOLDER_EMAIL.matches(it.lowercase()) }

private val PLACEHOLDER_EMAIL = Regex("^[a-z0-9]{24}@(phone|wechat|apple)\\.placeholder\\.invalid$")
