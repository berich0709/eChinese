package com.echinese.core.data.cms

/**
 * 内容运营公开只读接口（`/v1/cms` 系列端点，REQ-021）。
 * 全部端点无需 Bearer 凭证；404 / 离线 / 服务端异常优雅降级返回空列表或 null，绝不阻断主流程。
 */
interface CmsApi {
    /** GET /v1/cms/channels?locale= ：课程广场频道列表与置顶课程编排。 */
    suspend fun channels(locale: String? = null): List<CmsChannel>

    /** GET /v1/cms/placements?slot=&locale=&scenario=&limit= ：指定槽位的当前生效运营展位。 */
    suspend fun placements(
        slot: String,
        locale: String? = null,
        scenario: String? = null,
        limit: Int = 1,
    ): List<CmsPlacement>

    /** GET /v1/cms/pages/{slug}?locale=&legalVersion= ：已发布的静态或法务全文（支持历史 legalVersion 快照）。 */
    suspend fun page(
        slug: String,
        locale: String? = null,
        legalVersion: String? = null,
    ): CmsPage?

    /** GET /v1/cms/notifications?locale=&scenario=&limit= ：已发布的通知中心公告列表。 */
    suspend fun notifications(
        locale: String? = null,
        scenario: String? = null,
        limit: Int = 12,
    ): List<CmsNotification> = emptyList()

    /** POST /v1/cms/feedback ：提交题目纠错或产品意见反馈（支持游客与已登录态）。 */
    suspend fun submitFeedback(request: CmsFeedbackRequest): CmsFeedbackResponse? = null

    /** 拼接公开只读配图地址 `$baseUrl/v1/cms/media/$assetId`；兼容已是相对或完整路径的输入。 */
    fun mediaUrl(assetId: String): String

    fun close() {}
}

/** 演示 / 未配置后端时的空实现：所有读操作静默返回空或 null。 */
object NoopCmsApi : CmsApi {
    override suspend fun channels(locale: String?): List<CmsChannel> = emptyList()
    override suspend fun placements(
        slot: String,
        locale: String?,
        scenario: String?,
        limit: Int,
    ): List<CmsPlacement> = emptyList()

    override suspend fun page(slug: String, locale: String?, legalVersion: String?): CmsPage? = null
    override fun mediaUrl(assetId: String): String = ""
}
