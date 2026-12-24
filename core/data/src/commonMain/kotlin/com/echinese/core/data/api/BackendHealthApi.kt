package com.echinese.core.data.api

/**
 * 后端健康检查结果（GET /health + GET /v1/delivery/ping，REQ-020）。
 */
data class BackendHealthStatus(
    val apiOk: Boolean,
    val deliveryOk: Boolean,
    val latencyMs: Long,
    val checkedAtMs: Long,
    val service: String? = null,
    val version: String? = null,
    val uptimeSeconds: Long? = null,
) {
    /** 核心 API 与内容交付探针均正常。 */
    val allOk: Boolean get() = apiOk && deliveryOk
}

/** 后端连通性与健康探针接口（匿名只读，单路失败不抛异常）。 */
interface BackendHealthApi {
    suspend fun check(): BackendHealthStatus
    fun close() {}
}
