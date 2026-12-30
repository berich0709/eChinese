package com.echinese.core.data.discovery

/**
 * Discovery 在线推荐展示面与三合一公开全局搜索接口：
 * - 登录态自动请求 `/v1/discovery/surfaces/{surface}`，游客态请求 `/v1/discovery/public/surfaces/{surface}`；
 * - 搜索统一走公开只读 `/v1/discovery/public/search`；
 * - 离线、限流或异常优雅返回 null，不阻断学习主链路。
 */
interface DiscoveryApi : AutoCloseable {
    suspend fun surface(
        surface: String,
        locale: String,
        scenario: String? = null,
        fresh: Boolean = false,
    ): DiscoverySurfaceResponseDto?

    suspend fun publicSearch(
        query: String,
        locale: String,
        type: String = "all",
        level: String? = null,
        limit: Int = 12,
    ): PublicSearchResponseDto?

    override fun close() = Unit
}

object NoopDiscoveryApi : DiscoveryApi {
    override suspend fun surface(
        surface: String,
        locale: String,
        scenario: String?,
        fresh: Boolean,
    ): DiscoverySurfaceResponseDto? = null

    override suspend fun publicSearch(
        query: String,
        locale: String,
        type: String,
        level: String?,
        limit: Int,
    ): PublicSearchResponseDto? = null
}
