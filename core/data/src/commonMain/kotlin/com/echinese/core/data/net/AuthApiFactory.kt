package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthApi
import io.ktor.client.engine.HttpClientEngine

/**
 * 平台默认的 Ktor 引擎（sop/22）：Android / JVM 用 OkHttp；单测传 MockEngine 给 [apiClient]。
 *
 * 返回类型是 Ktor 的 [HttpClientEngine]，所以只有 core:data 内部使用它；壳模块（看不到 Ktor 类型）
 * 一律通过 [createAuthApi] 创建接口，不接触 Ktor。
 */
expect fun defaultApiEngine(): HttpClientEngine

/**
 * 按配置创建邮箱账号接口（sop/22）。壳模块（shell / androidApp）只调这个函数：
 * Ktor 引擎与 HttpClient 都留在 core:data 内部，壳只拿到 [AuthApi] 接口。
 */
fun createAuthApi(config: ApiConfig): AuthApi = HttpAuthApi(config, apiClient(config, defaultApiEngine()))
