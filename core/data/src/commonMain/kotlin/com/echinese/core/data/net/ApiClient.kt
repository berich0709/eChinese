package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.model.EJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.serialization.kotlinx.json.json

/** 网络请求默认超时（sop/22：15 秒）。 */
internal const val API_TIMEOUT_MS: Long = 15_000

/**
 * 接自有后端的 HttpClient（sop/22）。
 *
 * 引擎由平台提供：生产用 OkHttp，单测用 MockEngine。响应按 [EJson] 解析（忽略不认识的字段，
 * 服务端加字段不会让老客户端崩溃）；[ApiConfig.baseUrl] 作为默认地址，业务请求可以用相对路径。
 */
fun apiClient(config: ApiConfig, engine: HttpClientEngine): HttpClient {
    val baseUrl = config.baseUrl.trimEnd('/')
    return HttpClient(engine) {
        // 状态码由 HttpAuthApi 统一映射成 AuthError，不让 Ktor 直接抛 ResponseException。
        expectSuccess = false
        install(ContentNegotiation) {
            json(EJson)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = API_TIMEOUT_MS
            connectTimeoutMillis = API_TIMEOUT_MS
            socketTimeoutMillis = API_TIMEOUT_MS
        }
        install(NetDiagnosticsPlugin)
        if (baseUrl.isNotEmpty()) {
            defaultRequest { url("$baseUrl/") }
        }
    }
}
