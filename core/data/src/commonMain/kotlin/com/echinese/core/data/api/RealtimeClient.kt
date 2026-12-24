package com.echinese.core.data.api

import com.echinese.core.model.account.Session
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 单路实时事件流 SSE（GET /v1/events/stream，REQ-019）的事件模型。
 *
 * 系统保留事件（connected / reconnect / server_shutdown / session_revoked）映射为强类型事件，
 * 其它业务推送信号（如异步考试评分完成、课程发布更新）映射为 [Signal]。
 */
sealed interface RealtimeEvent {
    /** 服务端完成鉴权与订阅并推送 `event: connected` 帧。 */
    data object Connected : RealtimeEvent

    /** 服务端连接 TTL 到期或主动要求客户端重连（`event: reconnect`）。 */
    data class Reconnect(val retryMs: Long? = null) : RealtimeEvent

    /** 服务端优雅停机排空（`event: server_shutdown`），客户端随后按退避重连。 */
    data object ServerShutdown : RealtimeEvent

    /** 会话在其他端被撤销或改密踢线（`event: session_revoked`），客户端必须立即登出并停止重连。 */
    data class SessionRevoked(
        val sessionId: String? = null,
        val reason: String? = null,
    ) : RealtimeEvent

    /** 业务轻量信号事件（不含 PII 正文，如 `exam.graded`、`course.published`）。 */
    data class Signal(
        val event: String,
        val data: String,
        val id: String? = null,
    ) : RealtimeEvent
}

/** 实时 SSE 连接状态机。 */
enum class RealtimeConnectionState {
    Disconnected,
    Connecting,
    Connected,
}

/**
 * 跨平台单路实时事件流客户端（GET /v1/events/stream，REQ-019）。
 *
 * 真实实现在 `core/data/net/HttpRealtimeClient.kt`；离线 / Demo / 单测使用 [NoopRealtimeClient]。
 */
interface RealtimeClient : AutoCloseable {
    val events: SharedFlow<RealtimeEvent>
    val state: StateFlow<RealtimeConnectionState>

    /** 使用当前已登录会话的 Bearer 凭证建立长连接；同凭证已连接时幂等忽略。 */
    fun connect(session: Session)

    /** 主动断开连接并停止所有重连（登出 / 切后台）。 */
    fun disconnect()

    override fun close() = disconnect()
}

/** 离线 / Demo / 单测用的空实现：绝不建立网络连接，不启动后台协程。 */
object NoopRealtimeClient : RealtimeClient {
    private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 1)
    private val _state = MutableStateFlow(RealtimeConnectionState.Disconnected)

    override val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()
    override val state: StateFlow<RealtimeConnectionState> = _state.asStateFlow()

    override fun connect(session: Session) = Unit

    override fun disconnect() = Unit
}
