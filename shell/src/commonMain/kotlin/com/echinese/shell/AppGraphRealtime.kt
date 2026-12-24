package com.echinese.shell

import com.echinese.core.data.ai.AiAvailabilityApi
import com.echinese.core.data.ai.NoopAiAvailabilityApi
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.BackendHealthApi
import com.echinese.core.data.api.NoopRealtimeClient
import com.echinese.core.data.api.RealtimeClient
import com.echinese.core.data.api.RealtimeConnectionState
import com.echinese.core.data.api.RealtimeEvent
import com.echinese.core.data.net.ApiAuth
import com.echinese.core.data.net.createAiAvailabilityApi
import com.echinese.core.data.net.createBackendHealthApi
import com.echinese.core.data.net.createRealtimeClient
import com.echinese.core.platform.api.Clock
import com.echinese.shell.ai.AiAvailabilityCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** [AppGraph] 可选注入的实时流 / AI 可用性 / 健康探针覆盖项（供单测注入替身）。 */
data class AppGraphRealtimeDeps(
    val realtimeClient: RealtimeClient? = null,
    val aiAvailability: AiAvailabilityApi? = null,
    val backendHealth: BackendHealthApi? = null,
)

/**
 * [AppGraph] 的实时 SSE、AI 场景可用性与后端健康探针协调器（REQ-019 / REQ-020）。
 *
 * 独立拆出以保持 `AppGraph.kt` ≤ 395 行（仓规 L3 上限 400 行）：
 * - 当 `apiConfig.enabled`、已登录非游客（有效 Bearer）且 App 处于前台时建立单一 SSE 连接；
 * - 退出登录、切后台或 `close()` 时立即断开连接；
 * - 收到 [RealtimeEvent.SessionRevoked] 时立即登出并回调 [onSessionExpired] 触发既有的过期 Toast；
 * - Demo / 离线模式（`!apiConfig.enabled`）默认走 [NoopRealtimeClient] 与 [NoopAiAvailabilityApi]，绝不启动后台长连接；
 * - 账号变化时清空 AI 可用性内存缓存，防止跨账号状态污染。
 */
internal class AppGraphRealtimeBridge(
    private val apiConfig: ApiConfig,
    private val account: AccountRepository,
    private val scope: CoroutineScope,
    clock: Clock,
    private val onSessionExpired: () -> Unit,
    deps: AppGraphRealtimeDeps = AppGraphRealtimeDeps(),
) {
    val realtimeClient: RealtimeClient = deps.realtimeClient
        ?: if (apiConfig.enabled) createRealtimeClient(apiConfig, scope) else NoopRealtimeClient

    private val aiAvailabilityApi: AiAvailabilityApi = deps.aiAvailability
        ?: if (apiConfig.enabled) createAiAvailabilityApi(apiConfig) { account.session.value } else NoopAiAvailabilityApi

    val aiAvailabilityCache: AiAvailabilityCache = AiAvailabilityCache(
        api = aiAvailabilityApi,
        clock = clock,
        isEnabled = {
            (apiConfig.enabled || deps.aiAvailability != null) && ApiAuth.bearerToken(account.session.value) != null
        },
    )

    val backendHealth: BackendHealthApi? = deps.backendHealth
        ?: if (apiConfig.enabled) createBackendHealthApi(apiConfig, clock) else null

    val events: SharedFlow<RealtimeEvent> get() = realtimeClient.events
    val connectionState: StateFlow<RealtimeConnectionState> get() = realtimeClient.state

    private val foreground = MutableStateFlow(true)
    private var lastUserId: String? = account.session.value?.userId
    private val realtimeEnabled: Boolean = apiConfig.enabled || deps.realtimeClient != null
    private val availabilityEnabled: Boolean = apiConfig.enabled || deps.aiAvailability != null

    fun start() {
        if (!realtimeEnabled && !availabilityEnabled) return
        scope.launch {
            combine(account.session, foreground) { session, inForeground -> session to inForeground }
                .collect { (session, inForeground) ->
                    val currentUserId = session?.userId
                    if (currentUserId != lastUserId) {
                        lastUserId = currentUserId
                        aiAvailabilityCache.clear()
                    }
                    if (!realtimeEnabled) return@collect
                    if (inForeground && session != null && ApiAuth.bearerToken(session) != null) {
                        realtimeClient.connect(session)
                    } else {
                        realtimeClient.disconnect()
                    }
                }
        }
        if (!realtimeEnabled) return
        scope.launch {
            realtimeClient.events.collect { event ->
                if (event is RealtimeEvent.SessionRevoked) {
                    realtimeClient.disconnect()
                    try {
                        account.signOut()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                    }
                    onSessionExpired()
                }
            }
        }
    }

    fun onForeground() {
        foreground.value = true
    }

    fun onBackground() {
        foreground.value = false
        realtimeClient.disconnect()
    }

    fun close() {
        realtimeClient.close()
        aiAvailabilityCache.close()
        backendHealth?.close()
    }
}
