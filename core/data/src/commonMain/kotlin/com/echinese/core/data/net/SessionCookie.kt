package com.echinese.core.data.net

import io.ktor.http.Headers
import io.ktor.http.HttpHeaders

/** 后端会话 Cookie 名；HTTPS 下带 `__Secure-` 前缀（sop/22）。 */
internal const val SESSION_COOKIE_NAME: String = "learn.session_token"
internal const val SECURE_SESSION_COOKIE_NAME: String = "__Secure-$SESSION_COOKIE_NAME"

/**
 * 从响应的 Set-Cookie 里取会话 Cookie，返回「名=值」。
 *
 * 只认后端写的那一项；同一个响应里可能还有语言、刷新令牌等其它 Cookie，全部忽略。
 * 不使用 Ktor 的 HttpCookies 插件：它把 Cookie 存在内存里，进程重启会丢。
 */
internal fun sessionCookie(headers: Headers): String? {
    for (header in headers.getAll(HttpHeaders.SetCookie).orEmpty()) {
        // 一个 Set-Cookie 头正常只含一项；拆开 ; 和 , 兼容少数把多项拼在一起的服务端。
        // Expires 里的逗号不会制造出「名字=值」形态，后续名字不匹配就跳过。
        for (segment in header.split(';', ',')) {
            val pair = segment.trim()
            val name = pair.substringBefore('=', "").trim()
            if (name != SESSION_COOKIE_NAME && name != SECURE_SESSION_COOKIE_NAME) continue
            val value = pair.substringAfter('=', "").trim()
            if (value.isNotEmpty()) return "$name=$value"
        }
    }
    return null
}
