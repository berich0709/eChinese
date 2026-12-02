package com.echinese.core.data.net

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp

/** Android 正式实现：OkHttp（依赖在 core:data 的 androidMain）。 */
actual fun defaultApiEngine(): HttpClientEngine = OkHttp.create()
