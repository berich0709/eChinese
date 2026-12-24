package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.LegalDocument
import com.echinese.core.data.api.LoginOptions
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * REQ-001~005 覆盖：ApiAuth 旧 Cookie 兼容 + HttpAccountSecurity 全部端点（改名、改密、设备、登录记录、条款同意、登录方式、手机 OTP）。
 */
class HttpAccountSecurityTest {
    private val config = ApiConfig(baseUrl = "http://127.0.0.1:3000", origin = "http://127.0.0.1:5173")
    private val session = Session(userId = "u-1", displayName = "Ana", email = "ana@example.com", accessToken = "tok.sig")

    // ---- ApiAuth 兼容旧 Cookie 解析 ----

    @Test
    fun ApiAuth把旧Cookie值解析并URL解码为Bearer() {
        assertEquals("tok.sig", ApiAuth.normalizeToken("tok.sig"))
        assertEquals("a+b/c==", ApiAuth.normalizeToken("learn.session_token=a%2Bb%2Fc%3D%3D"))
        assertEquals("a+b=", ApiAuth.normalizeToken("__Secure-learn.session_token=a%2Bb%3D; Path=/"))
        assertNull(ApiAuth.normalizeToken("   "))
        assertNull(ApiAuth.normalizeToken("learn.session_token="))

        val legacySession = Session(userId = "u-1", accessToken = "__Secure-learn.session_token=x%2By")
        assertEquals("Bearer x+y", ApiAuth.bearerHeader(legacySession))
        assertNull(ApiAuth.bearerHeader(Session(userId = "guest", guest = true, accessToken = "tok.sig")))
    }

    // ---- REQ-002：修改昵称 ----

    @Test
    fun 修改昵称走POST_updateUser带Bearer且不带Origin() = runTest {
        lateinit var seen: Captured
        val api = createApi { request ->
            seen = capture(request)
            jsonResponse("""{"status":true}""")
        }

        val updated = api.updateDisplayName(session, "Ana New")

        assertEquals("Ana New", updated.displayName)
        assertEquals(HttpMethod.Post, seen.method)
        assertEquals("http://127.0.0.1:3000/v1/auth/update-user", seen.url)
        assertEquals("Bearer tok.sig", seen.headers[HttpHeaders.Authorization])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Origin])
        assertEquals("Ana New", seen.jsonBody()["name"]?.jsonPrimitive?.content)
    }

    // ---- REQ-003：改密码 / 设备管理 / 登录记录 ----

    @Test
    fun 修改密码带Bearer并映射当前密码错误() = runTest {
        lateinit var seen: Captured
        val okApi = createApi { request ->
            seen = capture(request)
            jsonResponse("""{"changed":true}""")
        }
        okApi.changePassword(session, "old-password-12", "new-password-12")
        assertEquals(HttpMethod.Post, seen.method)
        assertEquals("http://127.0.0.1:3000/v1/me/password", seen.url)
        assertEquals("Bearer tok.sig", seen.headers[HttpHeaders.Authorization])
        assertEquals("old-password-12", seen.jsonBody()["currentPassword"]?.jsonPrimitive?.content)
        assertEquals("new-password-12", seen.jsonBody()["newPassword"]?.jsonPrimitive?.content)

        val badApi = createApi {
            jsonResponse(
                """{"type":"about:blank","status":401,"code":"invalid_current_password","detail":"wrong"}""",
                HttpStatusCode.Unauthorized,
            )
        }
        val err = assertFailsWith<AuthException> {
            badApi.changePassword(session, "wrong", "new-password-12")
        }
        assertEquals(AuthError.WrongCurrentPassword, err.error)
    }

    @Test
    fun 设备列表解析当前设备并支持DELETE下线与403_forbidden透传() = runTest {
        val requests = mutableListOf<Captured>()
        val api = createApi { request ->
            val cap = capture(request)
            requests += cap
            when (request.method) {
                HttpMethod.Get -> jsonResponse(
                    """{"sessions":[""" +
                        """{"id":"s-1","createdAt":"2026-12-20T01:00:00.000Z","expiresAt":"2026-12-27T01:00:00.000Z","ipAddress":"114.122.1.*","userAgent":"Android","current":true},""" +
                        """{"id":"s-2","createdAt":"2026-12-19T01:00:00.000Z","expiresAt":"2026-12-26T01:00:00.000Z","ipAddress":null,"userAgent":"Chrome","current":false}]}""",
                )
                HttpMethod.Delete -> jsonResponse("""{"revoked":true}""")
                else -> error("unexpected")
            }
        }

        val list = api.listSessions(session)
        assertEquals(2, list.size)
        assertTrue(list[0].current)
        assertEquals(Instant.parse("2026-12-20T01:00:00.000Z").toEpochMilliseconds(), list[0].createdAtMs)
        assertFalse(list[1].current)

        api.revokeSession(session, "s-2")
        assertEquals(HttpMethod.Delete, requests[1].method)
        assertEquals("http://127.0.0.1:3000/v1/me/sessions/s-2", requests[1].url)
        assertEquals("Bearer tok.sig", requests[1].headers[HttpHeaders.Authorization])

        val staleApi = createApi {
            jsonResponse("""{"status":403,"code":"forbidden","detail":"Session is not fresh"}""", HttpStatusCode.Forbidden)
        }
        val err = assertFailsWith<AuthException> { staleApi.listSessions(session) }
        assertEquals("forbidden", err.code)
    }

    @Test
    fun 登录记录解析signedIn与signedOut并限制limit范围() = runTest {
        lateinit var seen: Captured
        val api = createApi { request ->
            seen = capture(request)
            jsonResponse(
                """{"events":[""" +
                    """{"id":"e-1","action":"user.signed_in","occurredAt":"2026-12-20T02:00:00.000Z"},""" +
                    """{"id":"e-2","action":"user.signed_out","occurredAt":"2026-12-19T02:00:00.000Z"}]}""",
            )
        }

        val events = api.loginHistory(session, limit = 100)
        assertEquals("http://127.0.0.1:3000/v1/me/login-history?limit=50", seen.url)
        assertEquals(2, events.size)
        assertTrue(events[0].signedIn)
        assertFalse(events[1].signedIn)
    }

    // ---- REQ-004：条款与隐私同意 ----

    @Test
    fun 查询与提交条款同意精确匹配后端JSON字段() = runTest {
        lateinit var postSeen: Captured
        val api = createApi { request ->
            if (request.method == HttpMethod.Get) {
                jsonResponse(
                    """{"current":[{"type":"terms","version":"v1","effectiveAt":"2026-11-11"},""" +
                        """{"type":"privacy","version":"v1","effectiveAt":"2026-11-11"}],""" +
                        """"accepted":[],"upToDate":false}""",
                )
            } else {
                postSeen = capture(request)
                jsonResponse(
                    """{"current":[{"type":"terms","version":"v1","effectiveAt":"2026-11-11"},""" +
                        """{"type":"privacy","version":"v1","effectiveAt":"2026-11-11"}],""" +
                        """"accepted":[{"type":"privacy","version":"v1","acceptedAt":"2026-12-20T10:00:00.000Z","locale":"zh"},""" +
                        """{"type":"terms","version":"v1","acceptedAt":"2026-12-20T10:00:00.000Z","locale":"zh"}],""" +
                        """"upToDate":true}""",
                )
            }
        }

        val status = api.consents(session)
        assertFalse(status.upToDate)
        assertEquals(2, status.current.size)

        val updated = api.acceptConsents(session, status.current, "zh")
        assertTrue(updated.upToDate)
        assertEquals(2, updated.accepted.size)
        assertEquals("Bearer tok.sig", postSeen.headers[HttpHeaders.Authorization])
        val body = postSeen.jsonBody()
        assertEquals("zh", body["locale"]?.jsonPrimitive?.content)
        val docs = body["documents"]!!.jsonArray
        assertEquals(2, docs.size)
        assertEquals("terms", docs[0].jsonObject["type"]?.jsonPrimitive?.content)
        assertEquals("v1", docs[0].jsonObject["version"]?.jsonPrimitive?.content)
        assertNull(docs[0].jsonObject["effectiveAt"])
    }

    // ---- REQ-005：登录方式动态化与手机号 OTP ----

    @Test
    fun 登录方式公开查询支持缓存回退与默认全false() = runTest {
        var fail = true
        val api = createApi {
            if (fail) throw IOException("offline")
            jsonResponse("""{"phone":true,"wechat":false,"apple":false}""")
        }

        // 从未成功过时失败返回全 false
        assertEquals(LoginOptions(phone = false, wechat = false, apple = false), api.loginOptions())

        // 成功后缓存
        fail = false
        assertEquals(LoginOptions(phone = true, wechat = false, apple = false), api.loginOptions())

        // 再次失败回退到上次缓存结果
        fail = true
        assertEquals(LoginOptions(phone = true, wechat = false, apple = false), api.loginOptions())
    }

    @Test
    fun 登录方式解析google动态项并兼容老后端缺省google字段() = runTest {
        var responseJson = """{"phone":true,"google":true,"wechat":false,"apple":false}"""
        val api = createApi { jsonResponse(responseJson) }

        val withGoogle = api.loginOptions()
        assertEquals(LoginOptions(phone = true, wechat = false, apple = false, google = true), withGoogle)
        assertTrue(withGoogle.google)

        responseJson = """{"phone":false,"wechat":false,"apple":false}"""
        val legacy = api.loginOptions()
        assertFalse(legacy.google)
    }

    @Test
    fun 手机号发码与验证发送精确字段并映射限流与错误码() = runTest {
        val requests = mutableListOf<Captured>()
        val api = createApi { request ->
            val cap = capture(request)
            requests += cap
            when {
                request.url.encodedPath.endsWith("send-otp") -> jsonResponse("""{"message":"code sent"}""")
                request.url.encodedPath.endsWith("verify") -> jsonResponse(
                    body = """{"status":true,"token":"raw","user":{"id":"u-phone-1","name":"learner_99","email":"abcdefghijklmnop12345678@phone.placeholder.invalid"}}""",
                    authToken = "phone-tok.sig",
                )
                else -> error("unexpected ${request.url}")
            }
        }

        api.sendPhoneOtp("+628123456789")
        val signedIn = api.verifyPhoneOtp("+628123456789", "123456")

        assertEquals("http://127.0.0.1:3000/v1/auth/phone-number/send-otp", requests[0].url)
        assertEquals("+628123456789", requests[0].jsonBody()["phoneNumber"]?.jsonPrimitive?.content)
        assertEquals("http://127.0.0.1:3000/v1/auth/phone-number/verify", requests[1].url)
        assertEquals("+628123456789", requests[1].jsonBody()["phoneNumber"]?.jsonPrimitive?.content)
        assertEquals("123456", requests[1].jsonBody()["code"]?.jsonPrimitive?.content)
        assertNull(requests[1].jsonBody()["updatePhoneNumber"])
        assertEquals("u-phone-1", signedIn.userId)
        assertEquals("phone-tok.sig", signedIn.accessToken)
        assertNull(signedIn.email)

        val limitedApi = createApi {
            jsonResponse("""{"code":"PHONE_OTP_RATE_LIMITED","message":"too many"}""", HttpStatusCode.TooManyRequests)
        }
        val limited = assertFailsWith<AuthException> { limitedApi.sendPhoneOtp("+628123456789") }
        assertEquals(AuthError.TooFrequent, limited.error)
        assertEquals("PHONE_OTP_RATE_LIMITED", limited.code)

        val badOtpApi = createApi {
            jsonResponse("""{"code":"INVALID_OTP","message":"Invalid OTP"}""", HttpStatusCode.BadRequest)
        }
        val invalidOtp = assertFailsWith<AuthException> { badOtpApi.verifyPhoneOtp("+628123456789", "000000") }
        assertEquals("INVALID_OTP", invalidOtp.code)
    }

    // ---- helpers ----

    private fun createApi(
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
    ): HttpResponseData = respond(
        content = body,
        status = status,
        headers = Headers.build {
            append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            authToken?.let { append(ApiAuth.AUTH_TOKEN_HEADER, it) }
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
