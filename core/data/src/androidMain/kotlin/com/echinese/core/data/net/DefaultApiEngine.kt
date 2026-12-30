package com.echinese.core.data.net

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * 进程内共享的 OkHttpClient 单例（REQ-015）：
 * 避免 Auth / Learn / Progress / Exam 各自 `OkHttp.create()` 新建重复连接池与线程池；
 * 抬高单主机并发上限（默认仅 5）与长连接池容量，避免 SSE + 多接口并行拉取时互相排队等待 TLS 握手。
 */
internal val sharedOkHttpClient: OkHttpClient by lazy {
    val dispatcher = Dispatcher().apply {
        maxRequests = 64
        maxRequestsPerHost = 16
    }
    OkHttpClient.Builder()
        .dispatcher(dispatcher)
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .build()
}

/** Android 正式实现：复用进程内共享 OkHttpClient 的 Ktor 引擎（依赖在 core:data 的 androidMain）。 */
actual fun defaultApiEngine(): HttpClientEngine = OkHttp.create {
    preconfigured = sharedOkHttpClient
}
