package com.echinese.shell

import com.echinese.core.data.ai.AiAvailabilityApi
import com.echinese.core.data.ai.AiScenarioAvailability
import com.echinese.core.data.api.BackendHealthApi
import com.echinese.core.data.api.BackendHealthStatus
import com.echinese.core.data.api.RealtimeClient
import com.echinese.core.data.api.RealtimeConnectionState
import com.echinese.core.data.api.RealtimeEvent
import com.echinese.core.model.account.Session
import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** REQ-019 / REQ-020：AppGraph 实时 SSE 连接生命周期、SessionRevoked 自动登出与资源释放单测。 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppGraphRealtimeTest {

    @Test
    fun Demo模式使用NoopRealtimeClient且不创建后台健康探针() {
        withGraph(AppGraph(fakePlatform(), mode = DataSourceMode.Demo)) { graph ->
            assertEquals(RealtimeConnectionState.Disconnected, graph.realtimeState.value)
            assertNull(graph.backendHealth)
            assertFalse(graph.sessionExpired.value)
        }
    }

    @Test
    fun 登录后连接SSE切后台断开回前台重连且SessionRevoked触发登出与过期提示() = runTest {
        val fakeRealtime = FakeRealtimeClient()
        var aiClosed = false
        var healthClosed = false
        val fakeAi = object : AiAvailabilityApi {
            override suspend fun availability(scenarios: List<String>): Map<String, AiScenarioAvailability>? = null
            override fun close() { aiClosed = true }
        }
        val fakeHealth = object : BackendHealthApi {
            override suspend fun check() = BackendHealthStatus(true, true, 12L, 1_000L)
            override fun close() { healthClosed = true }
        }
        val graph = AppGraph(
            services = fakePlatform(),
            scope = backgroundScope,
            realtimeDeps = AppGraphRealtimeDeps(
                realtimeClient = fakeRealtime,
                aiAvailability = fakeAi,
                backendHealth = fakeHealth,
            ),
        )
        try {
            runCurrent()
            assertEquals(0, fakeRealtime.connectCalls, "未登录时不建连")

            // 游客不建连
            graph.repos.account.startGuest()
            runCurrent()
            assertEquals(0, fakeRealtime.connectCalls, "游客不建连")

            // 真实登录（带 Bearer token）立即建连
            val session = Session(userId = "u-1", displayName = "Lina", accessToken = "tok.sig")
            graph.repos.account.signIn(session)
            runCurrent()
            assertEquals(1, fakeRealtime.connectCalls)
            assertEquals(session, fakeRealtime.lastSession)
            assertEquals(RealtimeConnectionState.Connected, graph.realtimeState.value)

            // 业务信号事件通过 graph.realtimeEvents 统一透传
            var receivedSignal: RealtimeEvent? = null
            val sub = launch { receivedSignal = graph.realtimeEvents.first() }
            runCurrent()
            val expectedSignal = RealtimeEvent.Signal(event = "exam.graded", data = """{"attemptId":"att-1"}""", id = "e-1")
            fakeRealtime.emit(expectedSignal)
            runCurrent()
            sub.join()
            assertEquals(expectedSignal, receivedSignal)

            // 切后台立即断开，回前台恢复连接
            graph.onAppBackground()
            runCurrent()
            assertEquals(RealtimeConnectionState.Disconnected, graph.realtimeState.value)
            assertTrue(fakeRealtime.disconnectCalls >= 1)

            graph.onAppForeground()
            runCurrent()
            assertEquals(2, fakeRealtime.connectCalls)
            assertEquals(RealtimeConnectionState.Connected, graph.realtimeState.value)

            // 收到 SessionRevoked：立即登出并把 sessionExpired 置为 true
            fakeRealtime.emit(RealtimeEvent.SessionRevoked(sessionId = "s-99", reason = "password_changed"))
            runCurrent()
            assertNull(graph.repos.account.session.value, "SessionRevoked 必须立即 signOut")
            assertTrue(graph.sessionExpired.value, "SessionRevoked 必须触发 sessionExpired Toast 状态")
            assertEquals(RealtimeConnectionState.Disconnected, graph.realtimeState.value)

            graph.dismissSessionExpired()
            assertFalse(graph.sessionExpired.value)
        } finally {
            graph.close()
        }

        assertTrue(fakeRealtime.closed)
        assertTrue(aiClosed)
        assertTrue(healthClosed)
    }

    private class FakeRealtimeClient : RealtimeClient {
        private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 16)
        private val _state = MutableStateFlow(RealtimeConnectionState.Disconnected)
        override val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()
        override val state: StateFlow<RealtimeConnectionState> = _state.asStateFlow()

        var connectCalls = 0
        var disconnectCalls = 0
        var lastSession: Session? = null
        var closed = false

        override fun connect(session: Session) {
            connectCalls++
            lastSession = session
            _state.value = RealtimeConnectionState.Connected
        }

        override fun disconnect() {
            disconnectCalls++
            _state.value = RealtimeConnectionState.Disconnected
        }

        override fun close() {
            closed = true
            disconnect()
        }

        suspend fun emit(event: RealtimeEvent) {
            _events.emit(event)
        }
    }
}
