package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.isActive
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P0-1 ②：Http 实现在 close() 后关闭底层 HttpClient（MockEngine 的 client 可断言 isActive）。 */
class HttpClientCloseTest {
    private val config = ApiConfig(baseUrl = "http://127.0.0.1:3000", origin = "http://127.0.0.1:5173")

    @Test
    fun `P0-1 HttpAuthApi close 后 client 已关闭`() {
        val client = apiClient(config, MockEngine { respond("", HttpStatusCode.OK) })
        val api = HttpAuthApi(config, client)
        assertTrue(client.isActive, "测试夹具：close 前 client 仍在运行")

        api.close()

        assertFalse(client.isActive, "close 后 HttpClient 已关闭")
    }

    @Test
    fun `P0-1 HttpLearnContentApi close 后 client 已关闭`() {
        val client = apiClient(config, MockEngine { respond("", HttpStatusCode.OK) })
        val api = HttpLearnContentApi(config, client)
        assertTrue(client.isActive, "测试夹具：close 前 client 仍在运行")

        api.close()

        assertFalse(client.isActive, "close 后 HttpClient 已关闭")
    }

    @Test
    fun `P0-1 HttpLearnProgressApi close 后 client 已关闭`() {
        val client = apiClient(config, MockEngine { respond("", HttpStatusCode.OK) })
        val api = HttpLearnProgressApi(config, { null }, client)
        assertTrue(client.isActive, "测试夹具：close 前 client 仍在运行")

        api.close()

        assertFalse(client.isActive, "close 后 HttpClient 已关闭")
    }
}
