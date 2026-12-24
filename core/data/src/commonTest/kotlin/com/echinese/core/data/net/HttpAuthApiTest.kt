package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Instant

private const val BASE_URL = "http://127.0.0.1:3000"
private const val ORIGIN = "http://127.0.0.1:5173"
private val TEST_CONFIG = ApiConfig(baseUrl = BASE_URL, origin = ORIGIN)
private const val PASSWORD = "rahasia-123456"

class HttpAuthApiTest {
    // ---- sign-up / sign-in：Bearer set-auth-token 与 Set-Cookie 兜底 ----

    @Test
    fun 注册成功读取setAuthToken并不发Origin与Cookie() = runTest {
        lateinit var seen: Captured
        val auth = createApi { request ->
            seen = capture(request)
            jsonResponse(
                body = """{"token":"raw-token","user":{"id":"u-1","name":"Ana","email":"ana@example.com","image":null}}""",
                authToken = "tok.sig",
            )
        }

        val session = auth.signUpEmail("ana@example.com", PASSWORD, "Ana")

        assertEquals("u-1", session.userId)
        assertEquals("Ana", session.displayName)
        assertEquals("ana@example.com", session.email)
        assertEquals("tok.sig", session.accessToken)
        assertNull(session.expiresAtMs)

        assertEquals(HttpMethod.Post, seen.method)
        assertEquals("$BASE_URL/v1/auth/sign-up/email", seen.url)
        assertNull(seen.headers[HttpHeaders.Origin])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Authorization])
        val body = seen.jsonBody()
        assertEquals("ana@example.com", body["email"]?.jsonPrimitive?.content)
        assertEquals(PASSWORD, body["password"]?.jsonPrimitive?.content)
        assertEquals("Ana", body["name"]?.jsonPrimitive?.content)
    }

    @Test
    fun 登录缺少setAuthToken时兜底解析SetCookie并URL解码() = runTest {
        lateinit var seen: Captured
        val auth = createApi { request ->
            seen = capture(request)
            jsonResponse(
                body = """{"redirect":"/","token":"raw","premium":true,"user":{"id":"u-2","name":"Budi","email":"budi@example.com"}}""",
                cookies = listOf(
                    "theme=dark; Path=/",
                    "__Secure-learn.session_token=abc%2Bdef%3D%3D; Path=/; HttpOnly; Secure",
                    "learn.refresh_token=refresh-token; Path=/",
                ),
            )
        }

        val session = auth.signInEmail("budi@example.com", PASSWORD)

        assertEquals("u-2", session.userId)
        assertEquals("Budi", session.displayName)
        assertEquals("budi@example.com", session.email)
        assertEquals("abc+def==", session.accessToken)
        assertEquals("$BASE_URL/v1/auth/sign-in/email", seen.url)
    }

    @Test
    fun 登录响应没有凭证时报服务端错误() = runTest {
        val auth = createApi {
            jsonResponse("""{"token":"raw","user":{"id":"u-1","name":"Ana","email":"ana@example.com"}}""")
        }

        val error = assertFailsWith<AuthException> { auth.signInEmail("ana@example.com", PASSWORD) }

        assertEquals(AuthError.Server, error.error)
        assertEquals("missing_auth_token", error.code)
    }

    @Test
    fun 占位邮箱在登录会话中过滤为null() = runTest {
        val auth = createApi {
            jsonResponse(
                body = """{"user":{"id":"u-p1","name":"learner_abc","email":"abcdefghijklmnop12345678@phone.placeholder.invalid"}}""",
                authToken = "tok.sig",
            )
        }

        val session = auth.verifyPhoneOtp("+628123456789", "123456")

        assertEquals("u-p1", session.userId)
        assertNull(session.email)
        assertEquals("tok.sig", session.accessToken)
    }

    // ---- get-session：续期、Bearer 凭证、旧 Cookie 升级与失效 ----

    @Test
    fun 续期用Bearer请求并把旧Cookie形态自动归一化为Bearer() = runTest {
        lateinit var seen: Captured
        val auth = createApi { request ->
            seen = capture(request)
            jsonResponse(
                """{"session":{"expiresAt":"2026-12-09T08:00:00.000Z","token":"server-side"},""" +
                    """"user":{"id":"u-1","name":"Ana","email":"ana@example.com"}}""",
            )
        }
        val stored = Session(
            userId = "u-old",
            displayName = "Old name",
            email = "old@example.com",
            accessToken = "learn.session_token=abc%2Bdef%3D",
            expiresAtMs = 1L,
        )

        val renewed = auth.currentSession(stored)

        val expected = Instant.parse("2026-12-09T08:00:00.000Z").toEpochMilliseconds()
        assertEquals(expected, renewed?.expiresAtMs)
        assertEquals("u-1", renewed?.userId)
        assertEquals("Ana", renewed?.displayName)
        assertEquals("ana@example.com", renewed?.email)
        assertEquals("abc+def=", renewed?.accessToken)

        assertEquals(HttpMethod.Get, seen.method)
        assertEquals("$BASE_URL/v1/auth/get-session", seen.url)
        assertEquals("Bearer abc+def=", seen.headers[HttpHeaders.Authorization])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Origin])
    }

    @Test
    fun 续期返回null表示会话失效() = runTest {
        val auth = createApi { jsonResponse("null") }
        val stored = Session(userId = "u-1", accessToken = "abc.def")

        assertNull(auth.currentSession(stored))
    }

    @Test
    fun 续期响应session为null也表示失效() = runTest {
        val auth = createApi { jsonResponse("""{"session":null}""") }
        val stored = Session(userId = "u-1", accessToken = "abc.def")

        assertNull(auth.currentSession(stored))
    }

    @Test
    fun 没有凭证时续期不问服务端() = runTest {
        var calls = 0
        val auth = createApi {
            calls++
            jsonResponse("null")
        }

        assertNull(auth.currentSession(Session(userId = "u-1", accessToken = null)))
        assertEquals(0, calls)
    }

    // ---- 其它方法：统一走 Bearer，不带 Cookie 与 Origin ----

    @Test
    fun 退出登录只带Bearer不带Cookie和Origin() = runTest {
        lateinit var seen: Captured
        val auth = createApi { request ->
            seen = capture(request)
            jsonResponse("""{"success":true}""")
        }
        val stored = Session(userId = "u-1", accessToken = "abc.def")

        auth.signOut(stored)

        assertEquals(HttpMethod.Post, seen.method)
        assertEquals("$BASE_URL/v1/auth/sign-out", seen.url)
        assertEquals("Bearer abc.def", seen.headers[HttpHeaders.Authorization])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Origin])
        assertEquals("{}", seen.body.trim())
    }

    @Test
    fun 忘记密码只需要邮箱不带Cookie和Origin() = runTest {
        lateinit var seen: Captured
        val auth = createApi { request ->
            seen = capture(request)
            jsonResponse("""{"status":true}""")
        }

        auth.requestPasswordReset("ana@example.com")

        assertEquals(HttpMethod.Post, seen.method)
        assertEquals("$BASE_URL/v1/auth/request-password-reset", seen.url)
        assertNull(seen.headers[HttpHeaders.Origin])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Authorization])
        assertEquals("ana@example.com", seen.jsonBody()["email"]?.jsonPrimitive?.content)
    }

    @Test
    fun 注销账号带Bearer和当前密码并返回计划删除时间() = runTest {
        lateinit var seen: Captured
        val auth = createApi { request ->
            seen = capture(request)
            jsonResponse("""{"requested":true,"dueAt":"2027-01-01T00:00:00.000Z"}""")
        }
        val stored = Session(userId = "u-1", accessToken = "abc.def")

        val dueAt = auth.deleteAccount(stored, "current-password")

        assertEquals("2027-01-01T00:00:00.000Z", dueAt)
        assertEquals(HttpMethod.Post, seen.method)
        assertEquals("$BASE_URL/v1/me/deletion-request", seen.url)
        assertEquals("Bearer abc.def", seen.headers[HttpHeaders.Authorization])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Origin])
        assertEquals("current-password", seen.jsonBody()["currentPassword"]?.jsonPrimitive?.content)
    }

    @Test
    fun 注销时没有凭证直接报未登录() = runTest {
        var calls = 0
        val auth = createApi {
            calls++
            jsonResponse("{}")
        }

        val error = assertFailsWith<AuthException> {
            auth.deleteAccount(Session(userId = "u-1", accessToken = null), "current-password")
        }

        assertEquals(AuthError.Unauthenticated, error.error)
        assertEquals(0, calls)
    }

    // ---- 错误映射 ----

    @Test
    fun auth错误码逐项映射() = runTest {
        val cases = listOf(
            "INVALID_EMAIL_OR_PASSWORD" to AuthError.InvalidCredentials,
            "USER_ALREADY_EXISTS" to AuthError.EmailTaken,
            "USER_ALREADY_EXISTS_USE_ANOTHER_EMAIL" to AuthError.EmailTaken,
            "PASSWORD_TOO_SHORT" to AuthError.WeakPassword,
            "PASSWORD_TOO_LONG" to AuthError.WeakPassword,
            "INVALID_EMAIL" to AuthError.InvalidEmail,
        )

        for ((code, expected) in cases) {
            val auth = createApi {
                jsonResponse("""{"code":"$code","message":"server message"}""", HttpStatusCode.BadRequest)
            }
            val error = assertFailsWith<AuthException>(code) { auth.signInEmail("ana@example.com", PASSWORD) }
            assertEquals(expected, error.error, code)
            assertEquals(code, error.code)
            assertEquals("server message", error.message)
        }
    }

    @Test
    fun 不认识的auth错误码降级为Server并保留原始code() = runTest {
        val auth = createApi {
            jsonResponse("""{"code":"SOMETHING_NEW","message":"未映射"}""", HttpStatusCode.BadRequest)
        }

        val error = assertFailsWith<AuthException> { auth.signInEmail("ana@example.com", PASSWORD) }

        assertEquals(AuthError.Server, error.error)
        assertEquals("SOMETHING_NEW", error.code)
    }

    @Test
    fun 注销密码错误按ProblemDetails映射为WrongCurrentPassword() = runTest {
        val auth = createApi {
            jsonResponse(
                """{"type":"about:blank","title":"Unauthorized","status":401,""" +
                    """"code":"invalid_current_password","requestId":"req-1","detail":"当前密码不正确"}""",
                HttpStatusCode.Unauthorized,
                contentType = ContentType("application", "problem+json"),
            )
        }
        val stored = Session(userId = "u-1", accessToken = "abc.def")

        val error = assertFailsWith<AuthException> { auth.deleteAccount(stored, "wrong-password") }

        assertEquals(AuthError.WrongCurrentPassword, error.error)
        assertEquals("invalid_current_password", error.code)
        assertEquals("当前密码不正确", error.message)
    }

    @Test
    fun 未登录与禁用会话映射为Unauthenticated() = runTest {
        for (code in listOf("unauthenticated", "account_disabled")) {
            val auth = createApi {
                jsonResponse(
                    """{"type":"about:blank","title":"Unauthorized","status":401,"code":"$code"}""",
                    HttpStatusCode.Unauthorized,
                    contentType = ContentType("application", "problem+json"),
                )
            }
            val stored = Session(userId = "u-1", accessToken = "abc.def")
            val error = assertFailsWith<AuthException>(code) { auth.currentSession(stored) }
            assertEquals(AuthError.Unauthenticated, error.error, code)
            assertEquals(code, error.code)
        }
    }

    @Test
    fun 请求太频繁映射为TooFrequent() = runTest {
        val auth = createApi {
            jsonResponse("""{"code":"rate_limited","message":"too many"}""", HttpStatusCode.TooManyRequests)
        }

        val error = assertFailsWith<AuthException> { auth.requestPasswordReset("ana@example.com") }

        assertEquals(AuthError.TooFrequent, error.error)
    }

    // ---- 网络 ----

    @Test
    fun IO异常映射为Network() = runTest {
        val auth = createApi { throw IOException("offline") }

        val error = assertFailsWith<AuthException> { auth.signInEmail("ana@example.com", PASSWORD) }

        assertEquals(AuthError.Network, error.error)
        assertNull(error.code)
    }

    @Test
    fun 超时映射为Network() = runTest {
        val auth = createApi { request -> throw HttpRequestTimeoutException(request) }

        val error = assertFailsWith<AuthException> { auth.currentSession(Session(userId = "u-1", accessToken = "tok.sig")) }

        assertEquals(AuthError.Network, error.error)
    }

    // ---- helpers ----

    private fun createApi(
        config: ApiConfig = TEST_CONFIG,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): HttpAuthApi = HttpAuthApi(config, MockEngine(handler))

    private suspend fun capture(request: HttpRequestData): Captured = Captured(
        method = request.method,
        url = request.url.toString(),
        headers = request.headers,
        body = request.body.toByteArray().decodeToString(),
    )

    private fun MockRequestHandleScope.jsonResponse(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        authToken: String? = null,
        cookies: List<String> = emptyList(),
        contentType: ContentType = ContentType.Application.Json,
    ): HttpResponseData = respond(
        content = body,
        status = status,
        headers = Headers.build {
            append(HttpHeaders.ContentType, contentType.toString())
            authToken?.let { append(ApiAuth.AUTH_TOKEN_HEADER, it) }
            cookies.forEach { append(HttpHeaders.SetCookie, it) }
        },
    )

    private fun Captured.jsonBody(): JsonObject = EJson.parseToJsonElement(body).jsonObject

    private data class Captured(
        val method: HttpMethod,
        val url: String,
        val headers: Headers,
        val body: String,
    )
}
