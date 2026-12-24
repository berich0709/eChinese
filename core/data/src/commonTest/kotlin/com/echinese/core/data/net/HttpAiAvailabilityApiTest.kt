package com.echinese.core.data.net

import com.echinese.core.data.ai.AiAvailabilityStatus
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.model.account.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** REQ-020：GET /v1/ai/availability?scenarios=... 200 / 403 / 404 / 离线优雅降级单测。 */
class HttpAiAvailabilityApiTest {

    private val config = ApiConfig(baseUrl = "http://127.0.0.1:3000")
    private val session = Session(userId = "u-1", accessToken = "tok.sig")

    @Test
    fun 返回200正确解析后端status枚举并携带Bearer和scenarios参数() = runTest {
        var seenUrl: String? = null
        var seenAuth: String? = null
        val api = HttpAiAvailabilityApi(config, MockEngine { request ->
            seenUrl = request.url.toString()
            seenAuth = request.headers[HttpHeaders.Authorization]
            respond(
                content = """{
                    "step.after-answer":{"status":"available","reason":null,"retryAt":null},
                    "text.sentence":{"status":"degraded","reason":"primary_unavailable","retryAt":null},
                    "notebook.item":{"status":"unavailable","reason":"budget_exhausted","retryAt":"2026-12-22T00:00:00Z"},
                    "entry.detail":{"status":"disabled","reason":null,"retryAt":null},
                    "desk.recommend":{"status":"unconfigured","reason":null,"retryAt":null}
                }""",
                status = HttpStatusCode.OK,
                headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
            )
        }) { session }

        val map = assertNotNull(
            api.availability(listOf("step.after-answer", "text.sentence", "step.after-answer", "notebook.item")),
        )

        assertEquals("Bearer tok.sig", seenAuth)
        val url = assertNotNull(seenUrl)
        assertTrue(url.startsWith("http://127.0.0.1:3000/v1/ai/availability?"))
        assertTrue(
            "scenarios=step.after-answer%2Ctext.sentence%2Cnotebook.item" in url ||
                "scenarios=step.after-answer,text.sentence,notebook.item" in url,
        )
        assertEquals(true, map["step.after-answer"]?.available)
        assertEquals(AiAvailabilityStatus.Available, map["step.after-answer"]?.status)
        assertEquals(true, map["text.sentence"]?.available)
        assertEquals(AiAvailabilityStatus.Degraded, map["text.sentence"]?.status)
        assertEquals("primary_unavailable", map["text.sentence"]?.reason)
        assertEquals(false, map["notebook.item"]?.available)
        assertEquals("budget_exhausted", map["notebook.item"]?.reason)
        assertEquals("2026-12-22T00:00:00Z", map["notebook.item"]?.retryAt)
        assertEquals(false, map["entry.detail"]?.available)
        assertEquals(AiAvailabilityStatus.Disabled, map["entry.detail"]?.status)
        assertEquals(false, map["desk.recommend"]?.available)
        assertEquals(AiAvailabilityStatus.Unconfigured, map["desk.recommend"]?.status)
    }

    @Test
    fun 兼容显式available布尔字段格式() = runTest {
        val api = HttpAiAvailabilityApi(config, MockEngine {
            respond(
                content = """{"step.after-answer":{"available":false,"reason":"maintenance"}}""",
                status = HttpStatusCode.OK,
                headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
            )
        }) { session }

        val map = assertNotNull(api.availability(listOf("step.after-answer")))
        assertEquals(false, map["step.after-answer"]?.available)
        assertEquals("maintenance", map["step.after-answer"]?.reason)
    }

    @Test
    fun 遇到401或403或404或422或网络失败优雅降级返回null() = runTest {
        val statuses = listOf(
            HttpStatusCode.Unauthorized,
            HttpStatusCode.Forbidden,
            HttpStatusCode.NotFound,
            HttpStatusCode.UnprocessableEntity,
            HttpStatusCode.InternalServerError,
        )
        for (status in statuses) {
            val api = HttpAiAvailabilityApi(config, MockEngine {
                respond("""{"code":"err"}""", status)
            }) { session }
            assertNull(api.availability(listOf("text.sentence")), "HTTP ${status.value} 应降级返回 null")
        }

        val offline = HttpAiAvailabilityApi(config, MockEngine { throw IOException("offline") }) { session }
        assertNull(offline.availability(listOf("text.sentence")))
    }

    @Test
    fun 未登录或游客不发请求且空场景返回空表() = runTest {
        var calls = 0
        val guestApi = HttpAiAvailabilityApi(config, MockEngine {
            calls++
            respond("{}", HttpStatusCode.OK)
        }) { Session("u-guest", guest = true, accessToken = "tok") }
        assertNull(guestApi.availability(listOf("text.sentence")))
        assertEquals(0, calls)

        val authedApi = HttpAiAvailabilityApi(config, MockEngine {
            calls++
            respond("{}", HttpStatusCode.OK)
        }) { session }
        assertEquals(emptyMap(), authedApi.availability(emptyList()))
        assertEquals(0, calls)
    }

    @Test
    fun close关闭底层HttpClient() {
        val client = apiClient(config, MockEngine { respond("{}", HttpStatusCode.OK) })
        val api = HttpAiAvailabilityApi(config, client) { session }
        assertTrue(client.isActive)
        api.close()
        assertFalse(client.isActive)
    }
}
