package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.BackendHealthApi
import com.echinese.core.data.api.BackendHealthStatus
import com.echinese.core.model.EJson
import com.echinese.core.platform.api.Clock
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable

/**
 * 后端健康探针 HTTP 实现（GET /health + GET /v1/delivery/ping，REQ-020）：
 *
 * - 两条公开只读探针并行发出，无需会话；
 * - 单路超时、非 2xx 或 JSON 字段不匹配仅将对应标志记为 false，绝不抛异常。
 */
class HttpBackendHealthApi(
    private val config: ApiConfig,
    private val client: HttpClient,
    private val clock: Clock,
) : BackendHealthApi {

    constructor(
        config: ApiConfig,
        engine: HttpClientEngine,
        clock: Clock,
    ) : this(config, apiClient(config, engine), clock)

    override fun close() {
        client.close()
    }

    override suspend fun check(): BackendHealthStatus {
        val startedAt = clock.nowMs()
        if (!config.enabled) {
            return BackendHealthStatus(
                apiOk = false,
                deliveryOk = false,
                latencyMs = 0L,
                checkedAtMs = startedAt,
            )
        }
        val base = config.baseUrl.trimEnd('/')
        val (health, deliveryOk) = coroutineScope {
            val healthDeferred = async { probeHealth("$base/health") }
            val deliveryDeferred = async { probeDelivery("$base/v1/delivery/ping") }
            healthDeferred.await() to deliveryDeferred.await()
        }
        val finishedAt = clock.nowMs()
        return BackendHealthStatus(
            apiOk = health != null,
            deliveryOk = deliveryOk,
            latencyMs = (finishedAt - startedAt).coerceAtLeast(0L),
            checkedAtMs = finishedAt,
            service = health?.service,
            version = health?.version,
            uptimeSeconds = health?.uptimeSeconds,
        )
    }

    private suspend fun probeHealth(url: String): HealthResponseDto? = try {
        val response = client.get(url)
        if (!response.status.isSuccess()) {
            null
        } else {
            val dto = EJson.decodeFromString(HealthResponseDto.serializer(), response.bodyAsText())
            dto.takeIf { it.status == STATUS_OK }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private suspend fun probeDelivery(url: String): Boolean = try {
        val response = client.get(url)
        if (!response.status.isSuccess()) {
            false
        } else {
            val dto = EJson.decodeFromString(DeliveryPingResponseDto.serializer(), response.bodyAsText())
            dto.status == STATUS_OK && dto.moduleId == MODULE_DELIVERY
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    private companion object {
        const val STATUS_OK = "ok"
        const val MODULE_DELIVERY = "delivery"
    }
}

@Serializable
private data class HealthResponseDto(
    val status: String = "",
    val service: String? = null,
    val version: String? = null,
    val uptimeSeconds: Long? = null,
)

@Serializable
private data class DeliveryPingResponseDto(
    val status: String = "",
    val moduleId: String? = null,
)

/** 壳层工厂函数：Ktor 类型留在 core:data 内部。 */
fun createBackendHealthApi(config: ApiConfig, clock: Clock): BackendHealthApi =
    HttpBackendHealthApi(config, apiClient(config, defaultApiEngine()), clock)
