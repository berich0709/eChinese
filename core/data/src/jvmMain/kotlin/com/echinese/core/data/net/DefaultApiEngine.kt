package com.echinese.core.data.net

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.OkHttpClient

/**
 * 进程内共享的 OkHttpClient 单例（REQ-015）：与 Android 端保持一致，共享连接池与调度器。
 */
internal val sharedOkHttpClient: OkHttpClient by lazy { OkHttpClient() }

/** JVM 正式实现：复用进程内共享 OkHttpClient 的 Ktor 引擎（依赖在 core:data 的 jvmMain）。 */
actual fun defaultApiEngine(): HttpClientEngine = OkHttp.create {
    preconfigured = sharedOkHttpClient
}
