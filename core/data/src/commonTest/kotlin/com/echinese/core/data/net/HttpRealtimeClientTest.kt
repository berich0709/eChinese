package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.RealtimeConnectionState
import com.echinese.core.data.api.RealtimeEvent
import com.echinese.core.model.account.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** REQ-019：SseParser 纯函数 + HttpRealtimeClient（MockEngine 覆盖建连 / 踢线 / 重连 / 401 停连 / 退避）。 */
class HttpRealtimeClientTest {

    private val config = ApiConfig(baseUrl = "http://127.0.0.1:3000")
    private val session = Session(userId = "u-1", accessToken = "tok.sig")

    @Test
    fun sseParser支持注释心跳与多行data与id与retry分帧() {
        val parser = SseParser()
        assertNull(parser.feedLine(": ping"))
        assertNull(parser.feedLine(""))
        assertNull(parser.feedLine("retry: 3000"))
        assertNull(parser.feedLine("id: evt-1"))
        assertNull(parser.feedLine("event: exam.graded"))
        assertNull(parser.feedLine("data: {\"line\":1,"))
        assertNull(parser.feedLine("data: \"score\":95}"))

        val frame = parser.feedLine("")
        assertEquals("exam.graded", frame?.event)
        assertEquals("evt-1", frame?.id)
        assertEquals(3000L, frame?.retryMs)
        assertEquals(3000L, parser.lastRetryMs)
        assertEquals("{\"line\":1,\n\"score\":95}", frame?.data)

        val signal = assertIs<RealtimeEvent.Signal>(frame?.toRealtimeEvent())
        assertEquals("exam.graded", signal.event)
        assertEquals("evt-1", signal.id)
        assertEquals("{\"line\":1,\n\"score\":95}", signal.data)
    }

    @Test
    fun sseParser将四个系统保留事件映射为强类型事件() {
        val parser = SseParser()
        parser.feedLine("retry: 3000\r")
        parser.feedLine("event: connected\r")
        parser.feedLine("""data: {"connectedAt":"2026-12-21T00:00:00Z"}""")
        assertEquals(RealtimeEvent.Connected, parser.feedLine("")?.toRealtimeEvent())

        parser.feedLine("event: session_revoked")
        parser.feedLine("""data: {"sessionId":"s-1","reason":"password_changed"}""")
        val revoked = assertIs<RealtimeEvent.SessionRevoked>(parser.feedLine("")?.toRealtimeEvent())
        assertEquals("s-1", revoked.sessionId)
        assertEquals("password_changed", revoked.reason)

        parser.feedLine("event: reconnect")
        parser.feedLine("""data: {"reason":"ttl_expired","retryMs":2500}""")
        val reconnect = assertIs<RealtimeEvent.Reconnect>(parser.feedLine("")?.toRealtimeEvent())
        assertEquals(2500L, reconnect.retryMs)

        parser.feedLine("event: server_shutdown")
        parser.feedLine("""data: {"reason":"server_shutdown"}""")
        assertEquals(RealtimeEvent.ServerShutdown, parser.finish()?.toRealtimeEvent())
    }

    @Test
    fun 指数退避按1s到30s上限递增() {
        assertEquals(1_000L, computeRealtimeBackoffMs(0))
        assertEquals(2_000L, computeRealtimeBackoffMs(1))
        assertEquals(4_000L, computeRealtimeBackoffMs(2))
        assertEquals(8_000L, computeRealtimeBackoffMs(3))
        assertEquals(16_000L, computeRealtimeBackoffMs(4))
        assertEquals(30_000L, computeRealtimeBackoffMs(5))
        assertEquals(30_000L, computeRealtimeBackoffMs(10))
    }

    @Test
    fun 建连携带Bearer与EventStream头并分发Connected和业务信号() = runTest {
        var seenAuth: String? = null
        var seenAccept: String? = null
        var seenUrl: String? = null
        val sseBody = buildString {
            append(": ping\n\n")
            append("retry: 3000\n")
            append("event: connected\n")
            append("""data: {"connectedAt":"2026-12-21T00:00:00Z"}""")
            append("\n\n")
            append("id: sig-1\n")
            append("event: exam.graded\n")
            append("""data: {"attemptId":"att-1","score":92}""")
            append("\n\n")
            append("event: session_revoked\n")
            append("""data: {"reason":"revoked_by_user"}""")
            append("\n\n")
        }
        var calls = 0
        val engine = MockEngine { request ->
            calls++
            seenAuth = request.headers[HttpHeaders.Authorization]
            seenAccept = request.headers[HttpHeaders.Accept]
            seenUrl = request.url.toString()
            respond(
                content = sseBody,
                status = HttpStatusCode.OK,
                headers = Headers.build {
                    append(HttpHeaders.ContentType, ContentType.Text.EventStream.toString())
                },
            )
        }
        val rt = HttpRealtimeClient(config, engine, backgroundScope, delayFn = {})
        val collected = mutableListOf<RealtimeEvent>()
        val collector = launch { rt.events.take(3).toList(collected) }

        rt.connect(session)
        collector.join()
        rt.close()

        assertEquals("http://127.0.0.1:3000/v1/events/stream", seenUrl)
        assertEquals("Bearer tok.sig", seenAuth)
        assertEquals("text/event-stream", seenAccept)
        assertEquals(1, calls, "收到 session_revoked 后立即停止，不再重连")
        assertEquals(RealtimeConnectionState.Disconnected, rt.state.value)
        assertEquals(RealtimeEvent.Connected, collected[0])
        val sig = assertIs<RealtimeEvent.Signal>(collected[1])
        assertEquals("exam.graded", sig.event)
        assertEquals("sig-1", sig.id)
        val rev = assertIs<RealtimeEvent.SessionRevoked>(collected[2])
        assertEquals("revoked_by_user", rev.reason)
    }

    @Test
    fun 收到reconnect后自动发起下一次重连并记录延迟() = runTest {
        val delays = mutableListOf<Long>()
        var calls = 0
        val engine = MockEngine {
            calls++
            val body = if (calls == 1) {
                "retry: 3000\nevent: connected\ndata: {}\n\nevent: reconnect\ndata: {\"reason\":\"ttl_expired\"}\n\n"
            } else {
                "event: connected\ndata: {}\n\nevent: session_revoked\ndata: {\"reason\":\"done\"}\n\n"
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = Headers.build {
                    append(HttpHeaders.ContentType, ContentType.Text.EventStream.toString())
                },
            )
        }
        val rt = HttpRealtimeClient(config, engine, backgroundScope, delayFn = { delays += it })
        val collected = mutableListOf<RealtimeEvent>()
        val collector = launch { rt.events.take(4).toList(collected) }

        rt.connect(session)
        collector.join()
        rt.close()

        assertEquals(2, calls)
        assertEquals(listOf(3_000L), delays)
        assertEquals(RealtimeEvent.Connected, collected[0])
        assertIs<RealtimeEvent.Reconnect>(collected[1])
        assertEquals(RealtimeEvent.Connected, collected[2])
        assertIs<RealtimeEvent.SessionRevoked>(collected[3])
    }

    @Test
    fun 返回401或403后立即停止重连绝不死循环() = runTest {
        for (status in listOf(HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden)) {
            var calls = 0
            val done = CompletableDeferred<Unit>()
            val engine = MockEngine {
                calls++
                done.complete(Unit)
                respond("""{"code":"unauthenticated"}""", status)
            }
            val delays = mutableListOf<Long>()
            val rt = HttpRealtimeClient(config, engine, backgroundScope, delayFn = { delays += it })

            rt.connect(session)
            done.await()
            testScheduler.advanceUntilIdle()
            rt.close()

            assertEquals(1, calls, "HTTP ${status.value} 不得触发重试")
            assertTrue(delays.isEmpty())
            assertEquals(RealtimeConnectionState.Disconnected, rt.state.value)
        }
    }

    @Test
    fun 网络异常与503按指数退避重连并在disconnect后停止() = runTest {
        val delays = mutableListOf<Long>()
        var calls = 0
        val engine = MockEngine {
            calls++
            when (calls) {
                1 -> throw IOException("network down")
                2 -> respond(
                    content = """{"code":"realtime_shutting_down"}""",
                    status = HttpStatusCode.ServiceUnavailable,
                    headers = Headers.build { append(HttpHeaders.RetryAfter, "3") },
                )
                else -> respond(
                    content = "event: session_revoked\ndata: {\"reason\":\"stop\"}\n\n",
                    status = HttpStatusCode.OK,
                    headers = Headers.build {
                        append(HttpHeaders.ContentType, ContentType.Text.EventStream.toString())
                    },
                )
            }
        }
        val rt = HttpRealtimeClient(config, engine, backgroundScope, delayFn = { delays += it })
        val gotRevoked = CompletableDeferred<RealtimeEvent>()
        val job = launch {
            rt.events.take(1).collect { gotRevoked.complete(it) }
        }

        rt.connect(session)
        gotRevoked.await()
        job.join()
        rt.close()

        assertEquals(3, calls)
        assertEquals(listOf(1_000L, 3_000L), delays)
    }

    @Test
    fun 游客或无凭证不发请求且close关闭HttpClient() = runTest {
        var calls = 0
        val client = sseApiClient(config, MockEngine {
            calls++
            respond("", HttpStatusCode.OK)
        })
        val rt = HttpRealtimeClient(config, client, backgroundScope)
        assertTrue(client.isActive)

        rt.connect(Session(userId = "guest", guest = true, accessToken = "tok"))
        rt.connect(Session(userId = "u-2", guest = false, accessToken = null))
        testScheduler.advanceUntilIdle()
        assertEquals(0, calls)

        rt.close()
        assertFalse(client.isActive)
    }
}
