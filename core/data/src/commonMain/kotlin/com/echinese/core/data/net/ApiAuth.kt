package com.echinese.core.data.net

import com.echinese.core.model.account.Session
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.decodeURLPart

/**
 * 自有后端（better-auth bearer 插件）的鉴权约定（REQ-001），所有带凭证的 HTTP 实现共用：
 *
 * - 登录 / 注册 / 手机号验证成功后，响应头 `set-auth-token: <token>.<signature>` 就是凭证，
 *   原样存进 [Session.accessToken]；
 * - 之后每个需要登录的请求只带 `Authorization: Bearer <凭证>`，不带 Cookie，也不伪造 Origin；
 * - 旧版本把会话 Cookie 的「名=值」（`learn.session_token=…` / `__Secure-learn.session_token=…`）
 *   存进了 accessToken：Cookie 值本身就是 URL 编码后的 `<token>.<signature>`，解码后可直接当 Bearer；
 *   后端不认时走既有的「续期失败 → 登录已过期」流程。
 *
 * 用法（新接口照抄即可）：
 * ```
 * val session = requireSession()                     // 你自己的会话来源
 * client.get(endpoint("v1/exam/…")) { bearer(session) }   // internal 扩展，core:data 内部用
 * // 或者拿到头的值自己放：ApiAuth.bearerHeader(session) → "Bearer xxx" / null
 * ```
 * 不要把凭证写进日志或异常信息。
 */
object ApiAuth {
    /** 后端会话 Cookie 名（只用于识别旧版本地会话与兜底解析 Set-Cookie）。 */
    internal const val SESSION_COOKIE_NAME: String = "learn.session_token"
    internal const val SECURE_SESSION_COOKIE_NAME: String = "__Secure-$SESSION_COOKIE_NAME"

    /** 登录接口返回凭证的响应头（后端已在 access-control-expose-headers 里暴露）。 */
    const val AUTH_TOKEN_HEADER: String = "set-auth-token"

    /**
     * 会话可用于请求的 Bearer 凭证：没有会话、游客、没有凭证时返回 null（调用方不应发请求）。
     * 旧版 Cookie 形态会转换成 Bearer 形态。
     */
    fun bearerToken(session: Session?): String? {
        if (session == null || session.guest) return null
        return normalizeToken(session.accessToken)
    }

    /** `Authorization` 头的完整值（`Bearer xxx`）；没有可用凭证时为 null。 */
    fun bearerHeader(session: Session?): String? = bearerToken(session)?.let { "$BEARER_PREFIX$it" }

    /**
     * 把本地保存的凭证统一成 Bearer 形态：
     * - 已经是 `<token>.<sig>` → 原样返回；
     * - 旧版 `learn.session_token=…` / `__Secure-learn.session_token=…` → 取值并 URL 解码；
     * - 空白 → null。
     */
    fun normalizeToken(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val name = value.substringBefore('=', missingDelimiterValue = "")
        if (name != SESSION_COOKIE_NAME && name != SECURE_SESSION_COOKIE_NAME) return value
        val cookieValue = value.substringAfter('=').substringBefore(';').trim()
        if (cookieValue.isEmpty()) return null
        return runCatching { cookieValue.decodeURLPart() }.getOrDefault(cookieValue)
    }

    private const val BEARER_PREFIX = "Bearer "
}

/** 给请求加 `Authorization: Bearer`；没有可用凭证时不加并返回 false（调用方可据此不发请求）。 */
internal fun HttpRequestBuilder.bearer(session: Session?): Boolean {
    val value = ApiAuth.bearerHeader(session) ?: return false
    header(HttpHeaders.Authorization, value)
    return true
}

/**
 * 从登录类响应里取凭证：优先 `set-auth-token`；个别网关吞掉自定义头时，兜底从 Set-Cookie 的会话 Cookie
 * 取值并 URL 解码（两者是同一个 `<token>.<signature>`）。都没有返回 null。
 */
internal fun authTokenFrom(headers: Headers): String? {
    headers[ApiAuth.AUTH_TOKEN_HEADER]?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    for (header in headers.getAll(HttpHeaders.SetCookie).orEmpty()) {
        // 一个 Set-Cookie 头正常只含一项；拆开 ; 和 , 兼容少数把多项拼在一起的服务端。
        for (segment in header.split(';', ',')) {
            val pair = segment.trim()
            val name = pair.substringBefore('=', "")
            if (name != ApiAuth.SESSION_COOKIE_NAME && name != ApiAuth.SECURE_SESSION_COOKIE_NAME) continue
            ApiAuth.normalizeToken(pair)?.let { return it }
        }
    }
    return null
}
