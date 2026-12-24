package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.ProfilePatch
import com.echinese.core.data.api.ProfileVisibility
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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * REQ-016 / 017 / 018 全部 16 个新端点的 MockEngine 契约单测：
 * 验证精确 HTTP 方法、路径、Query、Bearer 头、JSON 序列化、相对头像 URL 拼接与错误码映射。
 */
class HttpAccountExtendedTest {
    private val config = ApiConfig(baseUrl = "https://api.example.com/")
    private val session = Session(userId = "u-1", displayName = "Rina", email = "rina@example.com", accessToken = "tok.sig")

    // ---- REQ-016：/v1/me、/v1/me/profile、/v1/me/avatar、/v1/avatar/{objectId} ----

    @Test
    fun 拉取完整用户信息解析全部字段并拼接相对头像地址() = runTest {
        lateinit var seen: Captured
        val api = createApi { req ->
            seen = capture(req)
            jsonResponse(
                """{"user":{"id":"u-1","email":"rina@example.com","name":"Rina",""" +
                    """"image":"/v1/avatar/11111111-1111-4111-8111-111111111111","emailVerified":true,""" +
                    """"createdAt":"2026-11-11T00:00:00.000Z","isRoot":false,"status":"active",""" +
                    """"phoneNumber":"+628123456789","hasPassword":true,"linkedProviders":["google","apple"]},""" +
                    """"profile":{"username":"rina_id","bio":"Belajar Mandarin","countryCode":"ID",""" +
                    """"locale":"id","timezone":"Asia/Jakarta","visibility":"followers"},""" +
                    """"session":{"id":"sess-1","expiresAt":"2026-12-30T10:00:00.000Z"}}""",
            )
        }

        val me = api.fetchMe(session)

        assertEquals(HttpMethod.Get, seen.method)
        assertEquals("https://api.example.com/v1/me", seen.url)
        assertEquals("Bearer tok.sig", seen.headers[HttpHeaders.Authorization])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Origin])
        assertEquals("u-1", me.userId)
        assertEquals("rina@example.com", me.email)
        assertEquals("Rina", me.displayName)
        assertEquals("https://api.example.com/v1/avatar/11111111-1111-4111-8111-111111111111", me.avatarUrl)
        assertEquals("/v1/avatar/11111111-1111-4111-8111-111111111111", me.rawAvatarUrl)
        assertTrue(me.emailVerified)
        assertEquals("+628123456789", me.phoneNumber)
        assertTrue(me.hasPassword)
        assertEquals(listOf("google", "apple"), me.linkedProviders)
        assertEquals("rina_id", me.profile.username)
        assertEquals("Belajar Mandarin", me.profile.bio)
        assertEquals("ID", me.profile.countryCode)
        assertEquals(ProfileVisibility.Followers, me.profile.visibility)
        assertEquals(Instant.parse("2026-12-30T10:00:00.000Z").toEpochMilliseconds(), me.sessionExpiresAtMs)
    }

    @Test
    fun 读取与局部更新资料严格仅发变更字段并支持显式清空() = runTest {
        val seen = mutableListOf<Captured>()
        val api = createApi { req ->
            seen += capture(req)
            jsonResponse(
                """{"username":"rina_new","bio":"Hello","countryCode":null,""" +
                    """"locale":"en","timezone":"UTC","visibility":"public"}""",
            )
        }

        val fetched = api.fetchProfile(session)
        assertEquals(HttpMethod.Get, seen[0].method)
        assertEquals("https://api.example.com/v1/me/profile", seen[0].url)
        assertEquals("Bearer tok.sig", seen[0].headers[HttpHeaders.Authorization])
        assertEquals(ProfileVisibility.Public, fetched.visibility)

        val updated = api.updateProfile(
            session,
            ProfilePatch(name = "Rina Baru", bio = "Hello", clearCountryCode = true, visibility = ProfileVisibility.Public),
        )
        assertEquals(HttpMethod.Patch, seen[1].method)
        assertEquals("https://api.example.com/v1/me/profile", seen[1].url)
        assertEquals("Bearer tok.sig", seen[1].headers[HttpHeaders.Authorization])
        val body = seen[1].jsonBody()
        assertEquals("Rina Baru", body["name"]?.jsonPrimitive?.content)
        assertEquals("Hello", body["bio"]?.jsonPrimitive?.content)
        assertEquals(JsonNull, body["countryCode"])
        assertEquals("public", body["visibility"]?.jsonPrimitive?.content)
        assertFalse(body.containsKey("username"), "未修改字段不能出现在 strictObject 中")
        assertFalse(body.containsKey("image"))
        assertEquals("rina_new", updated.username)

        // 空 patch 在客户端即拦截，不发无效请求
        val emptyErr = assertFailsWith<AuthException> { api.updateProfile(session, ProfilePatch()) }
        assertEquals("validation_failed", emptyErr.code)
        assertEquals(2, seen.size)
    }

    @Test
    fun 上传头像发送dataUrl并拼接公开读取地址及映射大小与格式错误() = runTest {
        lateinit var seen: Captured
        val objectId = "22222222-2222-4222-8222-222222222222"
        val api = createApi { req ->
            seen = capture(req)
            jsonResponse("""{"imageUrl":"/v1/avatar/$objectId","objectId":"$objectId"}""")
        }

        val res = api.uploadAvatar(session, "data:image/jpeg;base64,/9j/4AAQ")
        assertEquals(HttpMethod.Post, seen.method)
        assertEquals("https://api.example.com/v1/me/avatar", seen.url)
        assertEquals("Bearer tok.sig", seen.headers[HttpHeaders.Authorization])
        assertEquals("data:image/jpeg;base64,/9j/4AAQ", seen.jsonBody()["image"]?.jsonPrimitive?.content)
        assertEquals("/v1/avatar/$objectId", res.imageUrl)
        assertEquals(objectId, res.objectId)
        assertEquals("https://api.example.com/v1/avatar/$objectId", res.resolvedUrl)
        assertEquals("https://api.example.com/v1/avatar/$objectId", api.resolveAvatarUrl(objectId))
        assertEquals("https://cdn.other.test/a.jpg", api.resolveAvatarUrl("https://cdn.other.test/a.jpg"))
        assertNull(api.resolveAvatarUrl("   "))

        val tooLargeApi = createApi {
            jsonResponse("""{"status":413,"code":"avatar_too_large","detail":"too big"}""", HttpStatusCode.PayloadTooLarge)
        }
        val err = assertFailsWith<AuthException> { tooLargeApi.uploadAvatar(session, "data:image/jpeg;base64,AA==") }
        assertEquals("avatar_too_large", err.code)
    }

    // ---- REQ-017：邮箱验证、密码重置、换绑/绑定邮箱、解绑手机、冷静期恢复登录、撤销注销 ----

    @Test
    fun 重发验证邮件与GET凭token验证邮箱精确对齐后端契约() = runTest {
        val seen = mutableListOf<Captured>()
        val api = createApi { req ->
            seen += capture(req)
            jsonResponse("""{"status":true}""")
        }

        api.sendVerificationEmail("rina@example.com", "https://app.example.com/verify")
        api.verifyEmail("jwt.token+1/2=")

        assertEquals(HttpMethod.Post, seen[0].method)
        assertEquals("https://api.example.com/v1/auth/send-verification-email", seen[0].url)
        assertEquals("rina@example.com", seen[0].jsonBody()["email"]?.jsonPrimitive?.content)
        assertEquals("https://app.example.com/verify", seen[0].jsonBody()["callbackURL"]?.jsonPrimitive?.content)

        assertEquals(HttpMethod.Get, seen[1].method)
        assertTrue(seen[1].url.startsWith("https://api.example.com/v1/auth/verify-email?token="))
        assertTrue(seen[1].url.contains("jwt.token%2B1%2F2%3D"))
    }

    @Test
    fun 重置密码换绑邮箱绑定邮箱设密与解绑手机号精确映射错误码() = runTest {
        val seen = mutableListOf<Captured>()
        val api = createApi { req ->
            seen += capture(req)
            when {
                req.url.encodedPath.endsWith("/phone-number") -> respond("", HttpStatusCode.NoContent)
                req.url.encodedPath.endsWith("/email-change") -> jsonResponse("""{"requested":true}""")
                req.url.encodedPath.endsWith("/email-binding") -> jsonResponse("""{"requested":true}""")
                else -> jsonResponse("""{"status":true}""")
            }
        }

        api.resetPassword("reset-tok-123", "new-password-1234")
        api.requestEmailChange(session, "new@example.com")
        api.bindEmail(session, "bound@example.com", "strong-password-12")
        api.unbindPhoneNumber(session)

        assertEquals(HttpMethod.Post, seen[0].method)
        assertEquals("https://api.example.com/v1/auth/reset-password", seen[0].url)
        assertEquals("reset-tok-123", seen[0].jsonBody()["token"]?.jsonPrimitive?.content)
        assertEquals("new-password-1234", seen[0].jsonBody()["newPassword"]?.jsonPrimitive?.content)

        assertEquals(HttpMethod.Post, seen[1].method)
        assertEquals("https://api.example.com/v1/me/email-change", seen[1].url)
        assertEquals("Bearer tok.sig", seen[1].headers[HttpHeaders.Authorization])
        assertEquals("new@example.com", seen[1].jsonBody()["newEmail"]?.jsonPrimitive?.content)

        assertEquals(HttpMethod.Post, seen[2].method)
        assertEquals("https://api.example.com/v1/me/email-binding", seen[2].url)
        assertEquals("Bearer tok.sig", seen[2].headers[HttpHeaders.Authorization])
        assertEquals("bound@example.com", seen[2].jsonBody()["newEmail"]?.jsonPrimitive?.content)
        assertEquals("strong-password-12", seen[2].jsonBody()["newPassword"]?.jsonPrimitive?.content)

        assertEquals(HttpMethod.Delete, seen[3].method)
        assertEquals("https://api.example.com/v1/me/phone-number", seen[3].url)
        assertEquals("Bearer tok.sig", seen[3].headers[HttpHeaders.Authorization])

        val lastMethodApi = createApi {
            jsonResponse("""{"status":409,"code":"last_login_method","detail":"no other method"}""", HttpStatusCode.Conflict)
        }
        val conflict = assertFailsWith<AuthException> { lastMethodApi.unbindPhoneNumber(session) }
        assertEquals("last_login_method", conflict.code)
    }

    @Test
    fun 解绑第三方登录方式走DELETE幂等204并映射409_last_login_method() = runTest {
        lateinit var seen: Captured
        val api = createApi { req ->
            seen = capture(req)
            respond("", HttpStatusCode.NoContent)
        }

        api.unlinkSocialAccount(session, "Google")

        assertEquals(HttpMethod.Delete, seen.method)
        assertEquals("https://api.example.com/v1/me/social-accounts/google", seen.url)
        assertEquals("Bearer tok.sig", seen.headers[HttpHeaders.Authorization])

        val lastMethodApi = createApi {
            jsonResponse(
                """{"status":409,"code":"last_login_method","detail":"cannot unlink last login method"}""",
                HttpStatusCode.Conflict,
            )
        }
        val conflict = assertFailsWith<AuthException> { lastMethodApi.unlinkSocialAccount(session, "google") }
        assertEquals("last_login_method", conflict.code)
    }

    @Test
    fun 冷静期手机号登录解析pendingDeletion并调cancelAndSignIn直接拿会话及邮件撤回注销() = runTest {
        val seen = mutableListOf<Captured>()
        val api = createApi { req ->
            seen += capture(req)
            when {
                req.url.encodedPath.endsWith("/phone-number/verify") -> jsonResponse(
                    """{"code":"ACCOUNT_DELETION_PENDING","message":"Account deletion pending",""" +
                        """"deletion":{"dueAt":"2027-01-20T00:00:00.000Z","cancelToken":"cancel-tok-xyz-12345678901234567890"}}""",
                    HttpStatusCode.Forbidden,
                )
                req.url.encodedPath.endsWith("/cancel-and-sign-in") -> jsonResponse(
                    body = """{"status":true,"token":"raw","user":{"id":"u-p1","name":"Learner","email":"abcdefghijklmnop12345678@phone.placeholder.invalid","image":"/v1/avatar/33333333-3333-4333-8333-333333333333"}}""",
                    authToken = "recovered.sig",
                )
                req.url.encodedPath.endsWith("/deletion-request/cancel") -> jsonResponse("""{"cancelled":true}""")
                else -> error("unexpected ${req.url}")
            }
        }

        val err = assertFailsWith<AuthException> { api.verifyPhoneOtp("+628123456789", "123456") }
        assertEquals("ACCOUNT_DELETION_PENDING", err.code)
        val pending = assertNotNull(err.pendingDeletion)
        assertEquals("2027-01-20T00:00:00.000Z", pending.dueAt)
        assertEquals("cancel-tok-xyz-12345678901234567890", pending.cancelToken)

        val recovered = api.cancelDeletionAndSignIn(pending.cancelToken)
        assertEquals(HttpMethod.Post, seen[1].method)
        assertEquals("https://api.example.com/v1/auth/account-deletion/cancel-and-sign-in", seen[1].url)
        assertEquals(pending.cancelToken, seen[1].jsonBody()["cancelToken"]?.jsonPrimitive?.content)
        assertEquals("u-p1", recovered.userId)
        assertEquals("recovered.sig", recovered.accessToken)
        assertNull(recovered.email)
        assertEquals("https://api.example.com/v1/avatar/33333333-3333-4333-8333-333333333333", recovered.avatarUrl)

        api.cancelAccountDeletion("email-cancel-token-123456")
        assertEquals(HttpMethod.Post, seen[2].method)
        assertEquals("https://api.example.com/v1/me/deletion-request/cancel", seen[2].url)
        assertNull(seen[2].headers[HttpHeaders.Authorization])
        assertEquals("email-cancel-token-123456", seen[2].jsonBody()["token"]?.jsonPrimitive?.content)
    }

    // ---- REQ-018：/v1/me/export、/v1/me/capabilities、/v1/me/resource-capabilities ----

    @Test
    fun 导出个人数据与查询账户及资源级能力支持按类型和ID过滤() = runTest {
        val seen = mutableListOf<Captured>()
        val exportJson = """{"exportedAt":"2026-12-21T00:00:00.000Z","modules":{"identity":{"id":"u-1"},"learning":{"events":3}}}"""
        val api = createApi { req ->
            seen += capture(req)
            when {
                req.url.encodedPath.endsWith("/me/export") -> jsonResponse(exportJson)
                req.url.encodedPath.endsWith("/me/capabilities") -> jsonResponse(
                    """{"userId":"u-1","isRoot":false,"platform":["platform.console.access"],"contexts":["learner","staff"]}""",
                )
                req.url.encodedPath.endsWith("/me/resource-capabilities") -> jsonResponse(
                    """{"isRoot":false,"resources":[""" +
                        """{"scopeKind":"course","scopeId":"c-1","permissions":["course.read","course.write"]},""" +
                        """{"scopeKind":"series","scopeId":"s-9","permissions":["series.read"]}]}""",
                )
                else -> error("unexpected ${req.url}")
            }
        }

        val raw = api.exportMyData(session)
        assertEquals(exportJson, raw)
        assertEquals("https://api.example.com/v1/me/export", seen[0].url)
        assertEquals("Bearer tok.sig", seen[0].headers[HttpHeaders.Authorization])

        val caps = api.capabilities(session)
        assertEquals("https://api.example.com/v1/me/capabilities", seen[1].url)
        assertEquals("u-1", caps.userId)
        assertFalse(caps.isRoot)
        assertEquals(listOf("platform.console.access"), caps.platform)
        assertEquals(listOf("learner", "staff"), caps.contexts)

        val allRes = api.resourceCapabilities(session)
        assertEquals("https://api.example.com/v1/me/resource-capabilities", seen[2].url)
        assertEquals(2, allRes.resources.size)
        assertEquals(listOf("course.read", "course.write"), allRes.permissionsFor("course", "c-1"))

        val filtered = api.resourceCapabilities(session, scopeKind = "course", scopeId = "c-1")
        assertEquals(1, filtered.resources.size)
        assertEquals("c-1", filtered.resources.single().scopeId)

        // 未登录直接拒绝，不发请求
        val unauthErr = assertFailsWith<AuthException> {
            api.capabilities(Session(userId = "guest", guest = true))
        }
        assertEquals(AuthError.Unauthenticated, unauthErr.error)
    }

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
