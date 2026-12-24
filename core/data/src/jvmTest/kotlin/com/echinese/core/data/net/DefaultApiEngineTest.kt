package com.echinese.core.data.net

import io.ktor.client.engine.okhttp.OkHttpEngine
import kotlin.test.Test
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** REQ-015：多次 defaultApiEngine() 复用进程内共享单例 OkHttpClient 连接池，避免重复创建连接池。 */
class DefaultApiEngineTest {

    @Test
    fun 多次创建引擎共享同一OkHttpClient连接池() {
        val first = defaultApiEngine() as OkHttpEngine
        val second = defaultApiEngine() as OkHttpEngine
        try {
            assertSame(sharedOkHttpClient, first.config.preconfigured)
            assertSame(first.config.preconfigured, second.config.preconfigured)
            assertSame(
                first.config.preconfigured!!.connectionPool,
                second.config.preconfigured!!.connectionPool,
            )
            assertSame(
                first.config.preconfigured!!.dispatcher,
                second.config.preconfigured!!.dispatcher,
            )
        } finally {
            first.close()
            // 关闭其中一个 Ktor 引擎不应破坏共享 OkHttpClient 实例或其他客户端。
            assertTrue(!sharedOkHttpClient.dispatcher.executorService.isShutdown)
            second.close()
        }
    }
}
