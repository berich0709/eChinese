package com.echinese.core.data.net

import com.echinese.core.data.api.AccountCapabilities
import com.echinese.core.data.api.AccountMe
import com.echinese.core.data.api.ApiConfig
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
import com.echinese.core.data.api.UserProfile
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/**
 * 账号的 HTTP 实现（sop/22，后端 Fastify + better-auth；REQ-001 起改为 Bearer）。
 *
 * - 凭证：登录 / 注册 / 手机号验证成功后读响应头 `set-auth-token`（见 [ApiAuth]），存进 [Session.accessToken]；
 *   之后带凭证的请求只放 `Authorization: Bearer …`，不带 Cookie、不伪造 Origin。
 * - 错误：/v1/auth/… 的 `{code,message}` 与其它接口的 Problem Details 都映射成 [AuthError]；
 *   IO / 超时映射 [AuthError.Network]，调用方据此决定保留还是清掉本地会话。
 * - 账号安全类接口（改名、改密、设备、登录记录、条款同意、登录方式、手机号验证码）在 [AccountSecurityCalls]。
 *
 * 不打印凭证、密码、邮箱、手机号；本类没有任何日志输出。
 * [client] 需要由 [apiClient] 创建（JSON 转换 + 15 秒超时）；一般直接用引擎构造。
 */
class HttpAuthApi(
    config: ApiConfig,
    private val client: HttpClient,
) : AuthApi {
    /** 生产 / 单测都从引擎创建客户端；引擎负责传输（OkHttp / MockEngine）。 */
    constructor(config: ApiConfig, engine: HttpClientEngine) : this(config, apiClient(config, engine))

    private val http = AuthTransport(config, client)
    private val security = AccountSecurityCalls(http) { response -> response.toSession() }
    private val extended = AccountExtendedCalls(http) { response -> response.toSession() }

    /** P0-1 ②：关闭底层 HttpClient（AppGraph.close 调用）。 */
    override fun close() {
        client.close()
    }

    override suspend fun exchangeExternal(provider: String, idToken: String): Session =
        throw AuthException(AuthError.Unsupported)

    override suspend fun registerPushToken(token: String, platform: String) {
        // 后端本轮没有推送登记接口（sop/22「后端以后要补」）；调用方会忽略这里的失败。
        throw AuthException(AuthError.Unsupported)
    }

    override suspend fun signInEmail(email: String, password: String): Session = http.call {
        val response = client.post(http.endpoint(PATH_SIGN_IN)) {
            contentType(ContentType.Application.Json)
            setBody(SignInRequest(email, password))
        }
        response.toSession()
    }

    override suspend fun signUpEmail(email: String, password: String, name: String): Session = http.call {
        val response = client.post(http.endpoint(PATH_SIGN_UP)) {
            contentType(ContentType.Application.Json)
            setBody(SignUpRequest(email, password, name))
        }
        response.toSession()
    }

    override suspend fun currentSession(session: Session): Session? = http.call {
        if (ApiAuth.bearerToken(session) == null) return@call null
        val response = client.get(http.endpoint(PATH_GET_SESSION)) { bearer(session) }
        if (!response.status.isSuccess()) throw http.toAuthException(response)

        // 失效时后端返回字面量 null（不是 401），也可能返回 {session: null}。
        val payload = response.body<JsonElement>()
        if (payload is JsonNull) return@call null
        val remote = runCatching {
            EJson.decodeFromJsonElement(GetSessionResponseDto.serializer(), payload)
        }.getOrNull() ?: throw AuthException(AuthError.Server, code = AuthTransport.INVALID_RESPONSE)
        val renewed = remote.session ?: return@call null

        session.copy(
            userId = remote.user?.id ?: session.userId,
            displayName = remote.user?.name ?: session.displayName,
            email = realEmail(remote.user?.email) ?: realEmail(session.email),
            // 旧版 Cookie 形态的凭证在续期成功时顺手换成 Bearer 形态（REQ-001 ②）。
            accessToken = ApiAuth.normalizeToken(session.accessToken),
            expiresAtMs = AuthTransport.parseIsoMs(renewed.expiresAt) ?: session.expiresAtMs,
            avatarUrl = http.resolveAvatarUrl(remote.user?.image) ?: session.avatarUrl,
            emailVerified = remote.user?.emailVerified ?: session.emailVerified,
            phoneNumber = remote.user?.phoneNumber?.takeIf { it.isNotBlank() } ?: session.phoneNumber,
        )
    }

    override suspend fun signOut(session: Session): Unit = http.call {
        if (ApiAuth.bearerToken(session) == null) return@call
        val response = client.post(http.endpoint(PATH_SIGN_OUT)) {
            bearer(session)
            contentType(ContentType.Application.Json)
            setBody(EmptyRequest())
        }
        http.ensureSuccess(response)
    }

    override suspend fun requestPasswordReset(email: String): Unit = http.call {
        val response = client.post(http.endpoint(PATH_REQUEST_RESET)) {
            contentType(ContentType.Application.Json)
            setBody(PasswordResetRequest(email))
        }
        http.ensureSuccess(response)
    }

    override suspend fun deleteAccount(session: Session, currentPassword: String): String = http.call {
        val signedIn = http.requireSession(session)
        val response = client.post(http.endpoint(PATH_DELETE_ACCOUNT)) {
            bearer(signedIn)
            contentType(ContentType.Application.Json)
            setBody(DeleteAccountRequest(currentPassword))
        }
        if (!response.status.isSuccess()) throw http.toAuthException(response)
        val payload = response.body<DeletionResponseDto>()
        payload.dueAt?.takeIf { it.isNotBlank() }
            ?: throw AuthException(AuthError.Server, code = AuthTransport.INVALID_RESPONSE)
    }

    // ---- 账号资料与安全（REQ-002~005）：实现见 AccountSecurityCalls ----

    override suspend fun updateDisplayName(session: Session, name: String): Session =
        security.updateDisplayName(session, name)

    override suspend fun changePassword(session: Session, currentPassword: String, newPassword: String) =
        security.changePassword(session, currentPassword, newPassword)

    override suspend fun listSessions(session: Session): List<DeviceSession> = security.listSessions(session)

    override suspend fun revokeSession(session: Session, sessionId: String) =
        security.revokeSession(session, sessionId)

    override suspend fun loginHistory(session: Session, limit: Int): List<LoginEvent> =
        security.loginHistory(session, limit)

    override suspend fun consents(session: Session): ConsentStatus = security.consents(session)

    override suspend fun acceptConsents(session: Session, documents: List<LegalDocument>, locale: String): ConsentStatus =
        security.acceptConsents(session, documents, locale)

    override suspend fun loginOptions(): LoginOptions = security.loginOptions()

    override suspend fun sendPhoneOtp(phoneNumber: String) = security.sendPhoneOtp(phoneNumber)

    override suspend fun verifyPhoneOtp(phoneNumber: String, code: String): Session =
        security.verifyPhoneOtp(phoneNumber, code)

    // ---- 完整用户资料、头像、安全认证绑定、导出与能力查询（REQ-016~018）----

    override suspend fun fetchMe(session: Session): AccountMe = extended.fetchMe(session)

    override suspend fun fetchProfile(session: Session): UserProfile = extended.fetchProfile(session)

    override suspend fun updateProfile(session: Session, patch: ProfilePatch): UserProfile =
        extended.updateProfile(session, patch)

    override suspend fun uploadAvatar(session: Session, dataUrl: String): AvatarUploadResult =
        extended.uploadAvatar(session, dataUrl)

    override fun resolveAvatarUrl(imageOrObjectId: String?): String? =
        extended.resolveAvatarUrl(imageOrObjectId)

    override suspend fun sendVerificationEmail(email: String, callbackUrl: String?) =
        extended.sendVerificationEmail(email, callbackUrl)

    override suspend fun verifyEmail(token: String) = extended.verifyEmail(token)

    override suspend fun resetPassword(token: String, newPassword: String) =
        extended.resetPassword(token, newPassword)

    override suspend fun requestEmailChange(session: Session, newEmail: String) =
        extended.requestEmailChange(session, newEmail)

    override suspend fun bindEmail(session: Session, newEmail: String, newPassword: String) =
        extended.bindEmail(session, newEmail, newPassword)

    override suspend fun unbindPhoneNumber(session: Session) = extended.unbindPhoneNumber(session)

    override suspend fun unlinkSocialAccount(session: Session, provider: String) =
        extended.unlinkSocialAccount(session, provider)

    override suspend fun cancelDeletionAndSignIn(cancelToken: String): Session =
        extended.cancelDeletionAndSignIn(cancelToken)

    override suspend fun cancelAccountDeletion(token: String) = extended.cancelAccountDeletion(token)

    override suspend fun exportMyData(session: Session): String = extended.exportMyData(session)

    override suspend fun capabilities(session: Session): AccountCapabilities = extended.capabilities(session)

    override suspend fun resourceCapabilities(
        session: Session,
        scopeKind: String?,
        scopeId: String?,
    ): ResourceCapabilities = extended.resourceCapabilities(session, scopeKind, scopeId)

    /** 登录类响应 → 会话：用户信息来自响应体，凭证来自 `set-auth-token`（兜底 Set-Cookie）。 */
    private suspend fun HttpResponse.toSession(): Session {
        if (!status.isSuccess()) throw http.toAuthException(this)
        val payload = body<AuthResponseDto>()
        val user = payload.user
        val userId = user?.id
        if (user == null || userId.isNullOrBlank()) {
            throw AuthException(AuthError.Server, code = AuthTransport.INVALID_RESPONSE)
        }
        val token = authTokenFrom(headers)
            ?: throw AuthException(AuthError.Server, code = MISSING_AUTH_TOKEN)
        return Session(
            userId = userId,
            displayName = user.name,
            accessToken = token,
            email = realEmail(user.email),
            avatarUrl = http.resolveAvatarUrl(user.image),
            emailVerified = user.emailVerified,
            phoneNumber = user.phoneNumber?.takeIf { it.isNotBlank() },
        )
    }

    private companion object {
        const val PATH_SIGN_IN = "v1/auth/sign-in/email"
        const val PATH_SIGN_UP = "v1/auth/sign-up/email"
        const val PATH_GET_SESSION = "v1/auth/get-session"
        const val PATH_SIGN_OUT = "v1/auth/sign-out"
        const val PATH_REQUEST_RESET = "v1/auth/request-password-reset"
        const val PATH_DELETE_ACCOUNT = "v1/me/deletion-request"
        const val MISSING_AUTH_TOKEN = "missing_auth_token"
    }
}
