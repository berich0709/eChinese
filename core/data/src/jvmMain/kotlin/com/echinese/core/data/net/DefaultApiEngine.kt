package com.echinese.core.data.net

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp

/** JVM 正式实现：OkHttp（桌面 / 单测；依赖在 core:data 的 jvmMain）。 */
actual fun defaultApiEngine(): HttpClientEngine = OkHttp.create()
