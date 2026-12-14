package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Instant

/**
 * 邮箱账号的 HTTP 实现（sop/22，后端 Fastify + better-auth）。
 *
 * - 凭证：只从 sign-in / sign-up 响应的 Set-Cookie 取会话 Cookie，存成「名=值」放进
 *   [Session.accessToken]；之后带凭证的请求原样放进 `Cookie` 头。
 * - 来源：所有非 GET 请求带 `Origin: config.origin`（后端 CSRF 校验；为空表示本机不校验）。
 * - 错误：/v1/auth/… 的 `{code,message}` 与其它接口的 Problem Details 都映射成 [AuthError]；
 *   IO / 超时映射 [AuthError.Network]，调用方据此决定保留还是清掉本地会话。
 *
 * 不打印 Cookie、密码、邮箱；本类没有任何日志输出。
 *
 * [client] 需要由 [apiClient] 创建（JSON 转换 + 15 秒超时）；一般直接用引擎构造。
 */
class HttpAuthApi(
    private val config: ApiConfig,
    private val client: HttpClient,
) : AuthApi {
    /** 生产 / 单测都从引擎创建客户端；引擎负责传输（OkHttp / MockEngine）。 */
    constructor(config: ApiConfig, engine: HttpClientEngine) : this(config, apiClient(config, engine))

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

    override suspend fun signInEmail(email: String, password: String): Session = transport {
        val response = client.post(endpoint(PATH_SIGN_IN)) {
            writeHeaders()
            setBody(SignInRequest(email, password))
        }
        response.toSession()
    }

    override suspend fun signUpEmail(email: String, password: String, name: String): Session = transport {
        val response = client.post(endpoint(PATH_SIGN_UP)) {
            writeHeaders()
            setBody(SignUpRequest(email, password, name))
        }
        response.toSession()
    }

    override suspend fun currentSession(session: Session): Session? = transport {
        val cookie = session.accessToken?.takeIf { it.isNotBlank() } ?: return@transport null
        val response = client.get(endpoint(PATH_GET_SESSION)) {
            header(HttpHeaders.Cookie, cookie)
        }
        if (!response.status.isSuccess()) throw response.toAuthException()

        // 失效时后端返回字面量 null（不是 401），也可能返回 {session: null}。
        val payload = response.body<JsonElement>()
        if (payload is JsonNull) return@transport null
        val remote = runCatching {
            EJson.decodeFromJsonElement(GetSessionResponseDto.serializer(), payload)
        }.getOrNull() ?: throw AuthException(AuthError.Server, code = "invalid_response")
        val renewed = remote.session ?: return@transport null

        session.copy(
            userId = remote.user?.id ?: session.userId,
            displayName = remote.user?.name ?: session.displayName,
            email = remote.user?.email ?: session.email,
            expiresAtMs = renewed.expiresAt?.let(::parseExpiryAtMs) ?: session.expiresAtMs,
        )
    }

    override suspend fun signOut(session: Session): Unit = transport {
        val cookie = session.accessToken?.takeIf { it.isNotBlank() } ?: return@transport
        val response = client.post(endpoint(PATH_SIGN_OUT)) {
            writeHeaders()
            header(HttpHeaders.Cookie, cookie)
            setBody(EmptyRequest())
        }
        response.ensureSuccess()
    }

    override suspend fun requestPasswordReset(email: String): Unit = transport {
        val response = client.post(endpoint(PATH_REQUEST_RESET)) {
            writeHeaders()
            setBody(PasswordResetRequest(email))
        }
        response.ensureSuccess()
    }

    override suspend fun deleteAccount(session: Session, currentPassword: String): String = transport {
        val cookie = session.accessToken?.takeIf { it.isNotBlank() }
            ?: throw AuthException(AuthError.Unauthenticated)
        val response = client.post(endpoint(PATH_DELETE_ACCOUNT)) {
            writeHeaders()
            header(HttpHeaders.Cookie, cookie)
            setBody(DeleteAccountRequest(currentPassword))
        }
        if (!response.status.isSuccess()) throw response.toAuthException()
        val payload = response.body<DeletionResponseDto>()
        payload.dueAt?.takeIf { it.isNotBlank() }
            ?: throw AuthException(AuthError.Server, code = "invalid_response")
    }

    private fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    private fun HttpRequestBuilder.writeHeaders() {
        if (method != HttpMethod.Get && config.origin.isNotBlank()) {
            header(HttpHeaders.Origin, config.origin)
        }
        contentType(ContentType.Application.Json)
    }

    private suspend fun HttpResponse.toSession(): Session {
        if (!status.isSuccess()) throw toAuthException()
        val payload = body<AuthResponseDto>()
        val user = payload.user
        val userId = user?.id
        if (user == null || userId.isNullOrBlank()) {
            throw AuthException(AuthError.Server, code = "invalid_response")
        }
        val cookie = sessionCookie(headers)
            ?: throw AuthException(AuthError.Server, code = "missing_session_cookie")
        return Session(
            userId = userId,
            displayName = user.name,
            accessToken = cookie,
            email = user.email,
        )
    }

    /** 成功响应也读掉响应体，避免连接一直占着；sign-out / 重置邮件不解析内容。 */
    private suspend fun HttpResponse.ensureSuccess() {
        if (!status.isSuccess()) throw toAuthException()
        bodyAsText()
    }

    private suspend fun HttpResponse.toAuthException(): AuthException {
        val text = runCatching { bodyAsText() }.getOrDefault("")
        val payload = runCatching { EJson.parseToJsonElement(text) }.getOrNull() as? JsonObject
        val code = payload?.text("code")
        val message = payload?.text("message") ?: payload?.text("detail")
        return AuthException(authErrorFor(status.value, code), code, message)
    }

    private fun parseExpiryAtMs(iso: String): Long? =
        runCatching { Instant.parse(iso).toEpochMilliseconds() }.getOrNull()

    /** 网络层异常统一成 [AuthError.Network]；协程取消必须原样抛出。 */
    private suspend fun <T> transport(block: suspend () -> T): T =
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (timeout: HttpRequestTimeoutException) {
            throw AuthException(AuthError.Network, message = timeout.message)
        } catch (io: IOException) {
            throw AuthException(AuthError.Network, message = io.message)
        }

    private companion object {
        const val PATH_SIGN_IN = "v1/auth/sign-in/email"
        const val PATH_SIGN_UP = "v1/auth/sign-up/email"
        const val PATH_GET_SESSION = "v1/auth/get-session"
        const val PATH_SIGN_OUT = "v1/auth/sign-out"
        const val PATH_REQUEST_RESET = "v1/auth/request-password-reset"
        const val PATH_DELETE_ACCOUNT = "v1/me/deletion-request"
    }
}

/**
 * 后端错误码 → 界面认识的 [AuthError]（sop/22）。
 * /v1/auth/… 用扁平 `{code,message}`，其它接口用 Problem Details；两者都有顶层 `code`，因此共用。
 */
internal fun authErrorFor(status: Int, code: String?): AuthError = when {
    status == 429 -> AuthError.TooFrequent
    code == "INVALID_EMAIL_OR_PASSWORD" -> AuthError.InvalidCredentials
    code == "USER_ALREADY_EXISTS" || code == "USER_ALREADY_EXISTS_USE_ANOTHER_EMAIL" -> AuthError.EmailTaken
    code == "PASSWORD_TOO_SHORT" || code == "PASSWORD_TOO_LONG" -> AuthError.WeakPassword
    code == "INVALID_EMAIL" -> AuthError.InvalidEmail
    code == "invalid_current_password" -> AuthError.WrongCurrentPassword
    code == "unauthenticated" || code == "account_disabled" -> AuthError.Unauthenticated
    else -> AuthError.Server
}

private fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
