package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.PendingAccountDeletion
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Instant

/**
 * 账号类 HTTP 调用的公共部分（REQ-001）：地址拼接、Bearer 凭证、错误映射、网络异常归一。
 * [HttpAuthApi] 与 [AccountSecurityCalls] 共用一份，避免两边各写一套。
 */
internal class AuthTransport(
    private val config: ApiConfig,
    val client: HttpClient,
) {
    fun endpoint(path: String): String = "${config.baseUrl.trimEnd('/')}/$path"

    /**
     * 把后端返回的头像路径（如 `/v1/avatar/<uuid>`）或纯 objectId 拼成完整可加载 URL（REQ-016）。
     * 已是绝对 URL（http/https/data/content/file）时原样返回。
     */
    fun resolveAvatarUrl(imageOrObjectId: String?): String? {
        val raw = imageOrObjectId?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()
        if (lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("data:") ||
            lower.startsWith("content://") ||
            lower.startsWith("file://")
        ) {
            return raw
        }
        val base = config.baseUrl.trimEnd('/')
        val relativePath = when {
            raw.startsWith("/") -> raw
            !raw.contains('/') -> "/v1/avatar/$raw"
            else -> "/$raw"
        }
        return if (base.isNotEmpty()) "$base$relativePath" else relativePath
    }

    /** 需要登录的请求先取凭证；没有会话 / 游客 / 没有凭证直接抛 [AuthError.Unauthenticated]，不发请求。 */
    fun requireSession(session: Session?): Session {
        if (session == null || ApiAuth.bearerToken(session) == null) throw AuthException(AuthError.Unauthenticated)
        return session
    }

    /** 网络层异常统一成 [AuthError.Network]；协程取消必须原样抛出。 */
    suspend fun <T> call(block: suspend () -> T): T =
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (timeout: HttpRequestTimeoutException) {
            throw AuthException(AuthError.Network, message = timeout.message)
        } catch (io: IOException) {
            throw AuthException(AuthError.Network, message = io.message)
        }

    /** 成功响应也读掉响应体，避免连接一直占着；不关心内容的接口用它。 */
    suspend fun ensureSuccess(response: HttpResponse) {
        if (!response.status.isSuccess()) throw toAuthException(response)
        response.bodyAsText()
    }

    /** better-auth 的 `{code,message}` 与 Problem Details 都有顶层 `code`，统一映射成 [AuthException]。 */
    suspend fun toAuthException(response: HttpResponse): AuthException {
        val text = runCatching { response.bodyAsText() }.getOrDefault("")
        val payload = runCatching { EJson.parseToJsonElement(text) }.getOrNull() as? JsonObject
        val code = payload?.text("code")
        val message = payload?.text("message") ?: payload?.text("detail")
        val pending = parsePendingDeletion(code, payload)
        return AuthException(authErrorFor(response.status.value, code), code, message, pending)
    }

    private fun parsePendingDeletion(code: String?, payload: JsonObject?): PendingAccountDeletion? {
        if (code != CODE_ACCOUNT_DELETION_PENDING || payload == null) return null
        val deletion = payload["deletion"] as? JsonObject ?: return null
        val dueAt = deletion.text("dueAt")?.takeIf { it.isNotBlank() } ?: return null
        val cancelToken = deletion.text("cancelToken")?.takeIf { it.isNotBlank() } ?: return null
        return PendingAccountDeletion(dueAt = dueAt, cancelToken = cancelToken)
    }

    /** 解析响应体；字段缺失 / 类型不对按服务端错误处理（不让界面崩溃）。 */
    fun <T> decode(text: String, serializer: kotlinx.serialization.KSerializer<T>): T =
        runCatching { EJson.decodeFromString(serializer, text) }.getOrNull()
            ?: throw AuthException(AuthError.Server, code = INVALID_RESPONSE)

    companion object {
        const val INVALID_RESPONSE = "invalid_response"
        const val CODE_ACCOUNT_DELETION_PENDING = "ACCOUNT_DELETION_PENDING"

        fun parseIsoMs(iso: String?): Long? =
            iso?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }
    }
}

/**
 * 后端错误码 → 界面认识的 [AuthError]（sop/22）。
 * /v1/auth/… 用扁平 `{code,message}`，其它接口用 Problem Details；两者都有顶层 `code`，因此共用。
 * 其余错误码（手机号验证码、会话不存在、版本不符……）保留在 [AuthException.code]，由界面按码映射文案。
 */
internal fun authErrorFor(status: Int, code: String?): AuthError = when {
    status == 429 || code == "rate_limited" || code == "PHONE_OTP_RATE_LIMITED" -> AuthError.TooFrequent
    code == "INVALID_EMAIL_OR_PASSWORD" -> AuthError.InvalidCredentials
    code == "USER_ALREADY_EXISTS" || code == "USER_ALREADY_EXISTS_USE_ANOTHER_EMAIL" -> AuthError.EmailTaken
    code == "PASSWORD_TOO_SHORT" || code == "PASSWORD_TOO_LONG" -> AuthError.WeakPassword
    code == "INVALID_EMAIL" -> AuthError.InvalidEmail
    code == "invalid_current_password" || code == "INVALID_PASSWORD" -> AuthError.WrongCurrentPassword
    code == "unauthenticated" || code == "account_disabled" || code == "UNAUTHORIZED" -> AuthError.Unauthenticated
    else -> AuthError.Server
}

private fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
