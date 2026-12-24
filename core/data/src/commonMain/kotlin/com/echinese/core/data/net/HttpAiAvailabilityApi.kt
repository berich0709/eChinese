package com.echinese.core.data.net

import com.echinese.core.data.ai.AiAvailabilityApi
import com.echinese.core.data.ai.AiAvailabilityStatus
import com.echinese.core.data.ai.AiScenarioAvailability
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * 后端 AI 场景可用性探针 HTTP 实现（GET /v1/ai/availability?scenarios=...，REQ-020）：
 *
 * - 携带当前会话 `Authorization: Bearer <token>`；未登录/游客直接返回 null 不发请求；
 * - 兼容后端 `{status, reason, retryAt}` 契约（`available`/`degraded` 视为可用，其余视为不可用）
 *   以及简化 `{available, reason, retryAt}` 格式；
 * - 遇到 401/403/404/422/5xx 或网络/解析失败一律优雅降级返回 null，绝不抛异常。
 */
class HttpAiAvailabilityApi(
    private val config: ApiConfig,
    private val client: HttpClient,
    private val session: () -> Session?,
) : AiAvailabilityApi {

    constructor(
        config: ApiConfig,
        engine: HttpClientEngine,
        session: () -> Session?,
    ) : this(config, apiClient(config, engine), session)

    override fun close() {
        client.close()
    }

    override suspend fun availability(scenarios: List<String>): Map<String, AiScenarioAvailability>? {
        val clean = scenarios.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_SCENARIOS)
        if (clean.isEmpty()) return emptyMap()
        if (!config.enabled) return null
        val current = session()
        if (ApiAuth.bearerToken(current) == null) return null

        val response = try {
            client.get("${config.baseUrl.trimEnd('/')}/v1/ai/availability") {
                bearer(current)
                parameter("scenarios", clean.joinToString(","))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return null
        }

        if (!response.status.isSuccess()) return null

        val body = try {
            response.bodyAsText()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return null
        }

        return parseAiAvailabilityResponse(body)
    }

    private companion object {
        const val MAX_SCENARIOS = 50
    }
}

/** 解析 `GET /v1/ai/availability` JSON 响应体；非合法 JSON Object 返回 null。 */
internal fun parseAiAvailabilityResponse(raw: String): Map<String, AiScenarioAvailability>? {
    val root = runCatching { EJson.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
    val result = LinkedHashMap<String, AiScenarioAvailability>(root.size)
    for ((scenarioId, element) in root) {
        val obj = element as? JsonObject ?: continue
        val statusRaw = (obj["status"] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()
        val explicitAvailable = (obj["available"] as? JsonPrimitive)?.booleanOrNull
        val reason = (obj["reason"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val retryAt = (obj["retryAt"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val parsedStatus = when (statusRaw) {
            "available" -> AiAvailabilityStatus.Available
            "degraded" -> AiAvailabilityStatus.Degraded
            "unavailable" -> AiAvailabilityStatus.Unavailable
            "disabled" -> AiAvailabilityStatus.Disabled
            "unconfigured" -> AiAvailabilityStatus.Unconfigured
            else -> if (explicitAvailable == true) AiAvailabilityStatus.Available else AiAvailabilityStatus.Unavailable
        }
        val available = explicitAvailable
            ?: (parsedStatus == AiAvailabilityStatus.Available || parsedStatus == AiAvailabilityStatus.Degraded)
        result[scenarioId] = AiScenarioAvailability(
            available = available,
            status = parsedStatus,
            reason = reason,
            retryAt = retryAt,
        )
    }
    return result
}

/** 壳层工厂函数：Ktor 类型留在 core:data 内部。 */
fun createAiAvailabilityApi(config: ApiConfig, session: () -> Session?): AiAvailabilityApi =
    HttpAiAvailabilityApi(config, apiClient(config, defaultApiEngine()), session)
