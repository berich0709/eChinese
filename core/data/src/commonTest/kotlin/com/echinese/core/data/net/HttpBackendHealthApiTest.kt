package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.platform.api.Clock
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
import kotlin.test.assertTrue

/** REQ-020：GET /health + GET /v1/delivery/ping 后端健康检查单测。 */
class HttpBackendHealthApiTest {

    private val config = ApiConfig(baseUrl = "http://127.0.0.1:3000")

    @Test
    fun 两条探针均返回ok时allOk为true并记录版本与延迟() = runTest {
        var tick = 0
        val clock = Clock { if (tick++ == 0) 1_000L else 1_042L }
        val api = HttpBackendHealthApi(config, MockEngine { request ->
            when (request.url.encodedPath) {
                "/health" -> respond(
                    content = """{"status":"ok","service":"learn-api","version":"v1","uptimeSeconds":360}""",
                    status = HttpStatusCode.OK,
                    headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
                )
                "/v1/delivery/ping" -> respond(
                    content = """{"status":"ok","moduleId":"delivery"}""",
                    status = HttpStatusCode.OK,
                    headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
                )
                else -> respond("", HttpStatusCode.NotFound)
            }
        }, clock)

        val status = api.check()

        assertTrue(status.apiOk)
        assertTrue(status.deliveryOk)
        assertTrue(status.allOk)
        assertEquals(42L, status.latencyMs)
        assertEquals(1_042L, status.checkedAtMs)
        assertEquals("learn-api", status.service)
        assertEquals("v1", status.version)
        assertEquals(360L, status.uptimeSeconds)
    }

    @Test
    fun 单路失败或网络异常不抛错且另一路正常返回() = runTest {
        val clock = Clock { 5_000L }
        val api = HttpBackendHealthApi(config, MockEngine { request ->
            when (request.url.encodedPath) {
                "/health" -> respond(
                    content = """{"status":"ok","service":"learn-api","version":"v1","uptimeSeconds":10}""",
                    status = HttpStatusCode.OK,
                    headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
                )
                "/v1/delivery/ping" -> throw IOException("delivery timeout")
                else -> respond("", HttpStatusCode.NotFound)
            }
        }, clock)

        val status = api.check()

        assertTrue(status.apiOk)
        assertFalse(status.deliveryOk)
        assertFalse(status.allOk)
    }

    @Test
    fun moduleId不匹配或503判定为不可用() = runTest {
        val clock = Clock { 8_000L }
        val api = HttpBackendHealthApi(config, MockEngine { request ->
            when (request.url.encodedPath) {
                "/health" -> respond("""{"status":"down"}""", HttpStatusCode.ServiceUnavailable)
                "/v1/delivery/ping" -> respond("""{"status":"ok","moduleId":"other"}""", HttpStatusCode.OK)
                else -> respond("", HttpStatusCode.NotFound)
            }
        }, clock)

        val status = api.check()

        assertFalse(status.apiOk)
        assertFalse(status.deliveryOk)
        assertFalse(status.allOk)
    }

    @Test
    fun 未启用后端时不发请求直接返回不可用且close关闭client() = runTest {
        var calls = 0
        val client = apiClient(ApiConfig(), MockEngine {
            calls++
            respond("{}", HttpStatusCode.OK)
        })
        val api = HttpBackendHealthApi(ApiConfig(), client, Clock { 100L })
        assertTrue(client.isActive)

        val status = api.check()
        assertFalse(status.apiOk)
        assertFalse(status.deliveryOk)
        assertEquals(0, calls)

        api.close()
        assertFalse(client.isActive)
    }
}
