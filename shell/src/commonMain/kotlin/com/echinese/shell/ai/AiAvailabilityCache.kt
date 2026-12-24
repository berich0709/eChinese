package com.echinese.shell.ai

import com.echinese.core.data.ai.AiAvailabilityApi
import com.echinese.core.data.ai.AiScenarioAvailability
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 默认内存 TTL：5 分钟（REQ-020）。 */
const val AI_AVAILABILITY_TTL_MS: Long = 5 * 60 * 1000L

/**
 * 客户端插槽 id -> 后端 AI 场景 id 规范化：
 * 后端 `AI_SCENARIO_ID_PATTERN`（`/^[a-z][a-z0-9-]*\.[a-z][a-z0-9-]*$/`）只允许连字符 `-`，
 * 将 `step.after_answer` 等下划线转换为 `step.after-answer`，避免触发 422 校验失败。
 */
internal fun aiSlotScenarioId(slot: String): String = slot.trim().replace('_', '-')

/**
 * 进程内带 TTL 的 AI 场景可用性缓存（REQ-020）：
 *
 * - 仅在 [isEnabled] 为 true（已配后端且已登录非游客）时请求 `GET /v1/ai/availability`；
 * - 成功探测结果在 [ttlMs]（默认 5 分钟）内复用；
 * - 403 / 404 / 离线 / 失败返回 null 时不覆盖既有缓存，也不置为不可用（保持本地配置降级）；
 * - 退出登录或切换账号时由 [clear] 清空缓存。
 */
class AiAvailabilityCache(
    private val api: AiAvailabilityApi,
    private val clock: Clock,
    private val ttlMs: Long = AI_AVAILABILITY_TTL_MS,
    private val isEnabled: () -> Boolean = { true },
) {
    private val lock = Mutex()
    private val _snapshot = MutableStateFlow<Map<String, AiScenarioAvailability>>(emptyMap())
    private var lastFetchedMs: Long? = null
    private var lastAttemptMs: Long? = null
    private var queriedIds: Set<String> = emptySet()

    /** 最近一次后端返回的场景可用性快照；离线 / 降级时为空 Map。 */
    val snapshot: StateFlow<Map<String, AiScenarioAvailability>> = _snapshot.asStateFlow()

    /**
     * 按需懒刷新场景可用性；TTL 内且已查询过所有目标场景时不重复发网络请求。
     */
    suspend fun refreshIfStale(scenarios: List<String>) {
        if (!isEnabled()) return
        val normalized = scenarios.map(::aiSlotScenarioId).filter { it.isNotEmpty() }.distinct()
        if (normalized.isEmpty()) return

        lock.withLock {
            if (!isEnabled()) return
            val now = clock.nowMs()
            val withinFetchTtl = lastFetchedMs != null && (now - lastFetchedMs!!) < ttlMs
            val withinAttemptTtl = lastAttemptMs != null && (now - lastAttemptMs!!) < ttlMs
            if (withinFetchTtl && normalized.all { it in queriedIds }) return
            if (lastFetchedMs == null && withinAttemptTtl && normalized.all { it in queriedIds }) return

            lastAttemptMs = now
            val fetched = try {
                api.availability(normalized)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            queriedIds = queriedIds + normalized
            if (fetched != null) {
                val merged = LinkedHashMap(_snapshot.value)
                merged.putAll(fetched)
                _snapshot.value = merged
                lastFetchedMs = clock.nowMs()
            }
        }
    }

    /** 账号切换或退出登录时清空缓存与 TTL，避免跨账号串状态。 */
    fun clear() {
        _snapshot.value = emptyMap()
        lastFetchedMs = null
        lastAttemptMs = null
        queriedIds = emptySet()
    }

    /** 释放底层 HTTP 客户端（AppGraph.close 调用）。 */
    fun close() {
        clear()
        api.close()
    }
}
