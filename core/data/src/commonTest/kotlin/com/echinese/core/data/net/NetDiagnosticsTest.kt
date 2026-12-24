package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** REQ-026：脱敏路径 + 50 条环形截断 + 单行格式化 + Ktor 拦截器不破坏响应体消费单测。 */
class NetDiagnosticsTest {

    @BeforeTest
    fun setUp() {
        NetDiagnostics.clear()
        NetDiagnostics.sink = null
    }

    @AfterTest
    fun tearDown() {
        NetDiagnostics.clear()
        NetDiagnostics.sink = null
    }

    @Test
    fun 敏感query参数自动剥离且安全参数完整保留() {
        val raw = "https://14.103.84.225/v1/auth/verify-email?token=secret123&subject=zh&code=998877&limit=10&password=abc&guestClaimToken=xyz#frag"
        assertEquals("/v1/auth/verify-email?subject=zh&limit=10", NetDiagnostics.sanitizePath(raw))

        val allSensitive = "/v1/me/deletion-request/cancel?token=abc&email=a@b.com&phoneNumber=%2B62812"
        assertEquals("/v1/me/deletion-request/cancel", NetDiagnostics.sanitizePath(allSensitive))
    }

    @Test
    fun 环形缓冲最多保留50条且单行格式与sink符合约定() {
        val emitted = mutableListOf<String>()
        NetDiagnostics.sink = { emitted += it }

        repeat(65) { index ->
            NetDiagnostics.record(
                NetLogEntry(
                    atMs = 1_000L + index,
                    method = "GET",
                    path = "/v1/item/$index?token=should_strip&page=$index",
                    status = 200,
                    durationMs = index.toLong(),
                    requestId = "req-$index",
                ),
            )
        }

        val items = NetDiagnostics.entries.value
        assertEquals(NetDiagnostics.MAX_ENTRIES, items.size)
        assertEquals("/v1/item/15?page=15", items.first().path)
        assertEquals("/v1/item/64?page=64", items.last().path)
        assertEquals(65, emitted.size)
        assertFalse(emitted.any { it.contains("should_strip") })

        val formatted = NetDiagnostics.formatLine(
            NetLogEntry(
                atMs = 2_000L,
                method = "POST",
                path = "/v1/exam/exams",
                status = 403,
                durationMs = 74,
                errorCode = "email_verification_required",
                requestId = "c535e483",
            ),
        )
        assertEquals(
            "POST /v1/exam/exams -> 403 (74ms) code=email_verification_required reqId=c535e483",
            formatted,
        )
    }

    @Test
    fun ktor拦截器自动记录状态码与problemCode且绝不破坏业务层响应体消费() = runTest {
        val lines = mutableListOf<String>()
        NetDiagnostics.sink = { lines += it }
        val client = apiClient(
            ApiConfig(baseUrl = "https://learn.example.test"),
            MockEngine { request ->
                when (request.url.encodedPath) {
                    "/v1/exam/exams" -> respond(
                        content = """{"code":"email_verification_required","detail":"Verify email first","requestId":"c535e483"}""",
                        status = HttpStatusCode.Forbidden,
                        headers = Headers.build {
                            append(HttpHeaders.ContentType, "application/problem+json")
                            append("X-Request-Id", "c535e483")
                        },
                    )
                    "/v1/catalog/courses" -> respond(
                        content = """{"courses":[{"id":"c-1"}]}""",
                        status = HttpStatusCode.OK,
                        headers = Headers.build {
                            append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                            append("X-Request-Id", "req-ok-1")
                        },
                    )
                    else -> throw IOException("simulated disconnect")
                }
            },
        )

        // 1. 非 2xx Problem JSON：拦截器提取 code + reqId，业务层仍完整读到全部 body！
        val forbiddenResp = client.post("https://learn.example.test/v1/exam/exams?token=super_secret_tok&mode=live") {
            header(HttpHeaders.Authorization, "Bearer secret.jwt.value")
            header(HttpHeaders.Cookie, "learn.session_token=secret_cookie")
        }
        val forbiddenBody = forbiddenResp.bodyAsText()
        assertTrue(forbiddenBody.contains("email_verification_required"), "业务层必须能完整消费 403 响应体")
        assertTrue(forbiddenBody.contains("Verify email first"))

        // 2. 2xx JSON：拦截器不碰响应体，业务层完整消费
        val okResp = client.get("https://learn.example.test/v1/catalog/courses?subject=zh")
        assertEquals("""{"courses":[{"id":"c-1"}]}""", okResp.bodyAsText())

        // 3. 网络异常：记录 status = 0 并原样抛给业务层
        assertFailsWith<IOException> {
            client.get("https://learn.example.test/v1/offline")
        }

        val logs = NetDiagnostics.entries.value
        assertEquals(3, logs.size)

        val first = logs[0]
        assertEquals("POST", first.method)
        assertEquals("/v1/exam/exams?mode=live", first.path)
        assertEquals(403, first.status)
        assertEquals("email_verification_required", first.errorCode)
        assertEquals("c535e483", first.requestId)

        val second = logs[1]
        assertEquals("GET", second.method)
        assertEquals("/v1/catalog/courses?subject=zh", second.path)
        assertEquals(200, second.status)
        assertEquals("req-ok-1", second.requestId)

        val third = logs[2]
        assertEquals(0, third.status)
        assertEquals("/v1/offline", third.path)

        // 确认零敏感信息泄露
        val allText = lines.joinToString("\n") + "\n" + NetDiagnostics.formatSummary(header = "diag")
        assertFalse(allText.contains("super_secret_tok"))
        assertFalse(allText.contains("secret.jwt.value"))
        assertFalse(allText.contains("secret_cookie"))
        assertTrue(allText.contains("code=email_verification_required"))
        assertTrue(allText.contains("reqId=c535e483"))

        client.close()
    }
}
