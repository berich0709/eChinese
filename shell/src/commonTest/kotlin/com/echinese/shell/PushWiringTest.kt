package com.echinese.shell

import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.PushService
import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Y-06：AppGraph 的推送接线——登录后登记 token（同一 token 只登记一次）、
 * onNewToken 触发重新登记、前台数据消息转成应用内 Toast 文案。
 */
class PushWiringTest {

    @Test
    fun `登录后登记 token 且同一 token 只登记一次`() = runTest {
        val push = FakePushService("token-1")
        withGraph(AppGraph(fakePlatform().copy(push = push), scope = backgroundScope)) { graph ->
            runCurrent()
            val auth = graph.authApi as MockAuthApi
            // AU-2：启动不再默认登录，先登录再登记 token。
            assertTrue(auth.pushTokens.isEmpty())
            graph.repos.account.signIn(Session("u-test"))
            runCurrent()
            assertEquals(listOf("token-1" to "android"), auth.pushTokens)

            // 同一个 token 再回调一次（FCM 可能重复回调）不重复登记。
            push.changes.emit("token-1")
            runCurrent()
            assertEquals(1, auth.pushTokens.size)

            // token 轮换后登记新值。
            push.changes.emit("token-2")
            runCurrent()
            assertEquals(listOf("token-1" to "android", "token-2" to "android"), auth.pushTokens)
        }
    }

    @Test
    fun `没有会话时不登记，登录后登记`() = runTest {
        val push = FakePushService("token-1")
        withGraph(
            AppGraph(
                fakePlatform().copy(push = push),
                mode = DataSourceMode.Demo,
                scope = backgroundScope,
            )
        ) { graph ->
            runCurrent()
            val auth = graph.authApi as MockAuthApi
            assertTrue(auth.pushTokens.isEmpty())

            graph.repos.account.signIn(Session("u-test"))
            runCurrent()
            assertEquals(listOf("token-1" to "android"), auth.pushTokens)
        }
    }

    @Test
    fun `没有 token 时不登记`() = runTest {
        val push = FakePushService(null)
        withGraph(AppGraph(fakePlatform().copy(push = push), scope = backgroundScope)) { graph ->
            runCurrent()

            assertTrue((graph.authApi as MockAuthApi).pushTokens.isEmpty())
        }
    }

    @Test
    fun `前台数据消息显示服务端标题`() = runTest {
        val push = FakePushService(null)
        withGraph(AppGraph(fakePlatform().copy(push = push), scope = backgroundScope)) { graph ->
            runCurrent()

            push.incoming.emit(
                mapOf("type" to "review_due", "title" to "Waktunya review", "body" to "5 kata lagi"),
            )
            runCurrent()
            assertEquals("Waktunya review", graph.pushToast.value?.title)

            graph.dismissPushToast()
            assertNull(graph.pushToast.value)
        }
    }

    @Test
    fun `前台数据消息把 route 带进推送提示`() = runTest {
        val push = FakePushService(null)
        withGraph(AppGraph(fakePlatform().copy(push = push), scope = backgroundScope)) { graph ->
            runCurrent()

            push.incoming.emit(
                mapOf(
                    "type" to "review_due",
                    "title" to "Waktunya review",
                    "route" to "echinese://lesson/hsk2/u1/l1",
                ),
            )
            runCurrent()
            assertEquals("echinese://lesson/hsk2/u1/l1", graph.pushToast.value?.route)

            // 没下发 route 的消息：提示条没有可跳转目标。
            graph.dismissPushToast()
            push.incoming.emit(mapOf("type" to "notice", "title" to "Info kelas"))
            runCurrent()
            assertEquals("Info kelas", graph.pushToast.value?.title)
            assertNull(graph.pushToast.value?.route)
        }
    }

    @Test
    fun `标题为空时用正文，都为空则忽略`() = runTest {
        val push = FakePushService(null)
        withGraph(AppGraph(fakePlatform().copy(push = push), scope = backgroundScope)) { graph ->
            runCurrent()

            push.incoming.emit(mapOf("type" to "notice", "body" to "Jadwal ujian berubah"))
            runCurrent()
            assertEquals("Jadwal ujian berubah", graph.pushToast.value?.title)
            graph.dismissPushToast()

            push.incoming.emit(mapOf("type" to "notice"))
            runCurrent()
            assertNull(graph.pushToast.value)
        }
    }

    @Test
    fun `解析推送消息时未知类型降级`() {
        val message = parsePushMessage(
            mapOf("type" to "org_notice", "title" to "Info kelas", "route" to "echinese://paper/p1"),
        )

        assertEquals(PUSH_TYPE_UNKNOWN, message?.type)
        assertEquals("Info kelas", message?.title)
        assertEquals("echinese://paper/p1", message?.route)
    }
}

private class FakePushService(private val currentToken: String?) : PushService {
    val changes = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val incoming = MutableSharedFlow<Map<String, String>>(extraBufferCapacity = 8)

    override suspend fun token(): String? = currentToken
    override val messages: Flow<Map<String, String>> = incoming
    override val tokenChanges: Flow<String> = changes
    override suspend fun requestPermission(): Boolean = true
}
