package com.echinese.core.data.ai

/**
 * 后端 AI 场景可用性状态（对应 `GET /v1/ai/availability` 契约）。
 * - [Available] / [Degraded] 表示可调用；
 * - [Unavailable] / [Disabled] / [Unconfigured] 表示当前不可用，客户端应隐藏或降级对应插槽。
 */
enum class AiAvailabilityStatus {
    Available,
    Degraded,
    Unavailable,
    Disabled,
    Unconfigured,
}

/** 单个 AI 场景的可用性探针结果。 */
data class AiScenarioAvailability(
    val available: Boolean,
    val status: AiAvailabilityStatus = if (available) AiAvailabilityStatus.Available else AiAvailabilityStatus.Unavailable,
    val reason: String? = null,
    val retryAt: String? = null,
)

/**
 * AI 场景可用性探针接口（GET /v1/ai/availability?scenarios=...，REQ-020）。
 *
 * 约定：401/403/404/422/网络失败或离线时优雅返回 null（绝不抛异常崩溃），
 * 调用方在收到 null 或场景未被后端声明时完全保留既有本地配置行为。
 */
interface AiAvailabilityApi {
    suspend fun availability(scenarios: List<String>): Map<String, AiScenarioAvailability>?
    fun close() {}
}

/** 离线 / Demo / 单测用空实现：始终返回 null，保持本地配置行为不变。 */
object NoopAiAvailabilityApi : AiAvailabilityApi {
    override suspend fun availability(scenarios: List<String>): Map<String, AiScenarioAvailability>? = null
}
