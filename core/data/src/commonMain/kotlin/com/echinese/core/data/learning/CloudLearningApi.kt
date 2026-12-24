package com.echinese.core.data.learning

/*
 * 云端学习总览、偏好、三源错题本与 FSRS 复习队列接口（REQ-022）。
 *
 * 所有方法在未登录、游客、404、离线或服务端异常时均优雅返回 null（不崩溃 UI），
 * 由业务层无缝降级到本地模式；协程取消照常向上抛出。
 */

/** 提交复习评分的结构化结果：区分已接受、永久拒绝（404/409/422）与可重试失败（离线/超时/5xx）。 */
sealed interface CloudReviewSubmitResult {
    data class Accepted(val response: SubmitCloudReviewResponseDto) : CloudReviewSubmitResult
    data class Rejected(val status: Int, val code: String? = null) : CloudReviewSubmitResult
    data object RetryableFailure : CloudReviewSubmitResult
}

interface CloudLearningApi : AutoCloseable {
    /** 1. GET /v1/learning/overview — 跨课学习概览（今日课数/分钟、7 日足迹、在学课程、轻偏好）。 */
    suspend fun overview(): CloudLearningOverviewDto?

    /** 2. PUT /v1/learning/preferences — 更新学习场景重心、置顶课本、每日目标、讲解语偏好。 */
    suspend fun updatePreferences(request: UpdateCloudPreferencesRequestDto): CloudLearningPreferencesDto?

    /** 3. GET /v1/learning/mistakes — 分页拉取本人三源错题本（课内 / 模考 / 摸底）。 */
    suspend fun mistakes(
        subject: String? = null,
        sourceKind: String? = null,
        status: String? = null,
        courseId: String? = null,
        locale: String? = null,
        cursor: String? = null,
        limit: Int = DEFAULT_PAGE_LIMIT,
    ): CloudMistakeListDto?

    /** 4. PATCH /v1/learning/mistakes/{mistakeId} — 更新错题状态（active / mastered / archived）。 */
    suspend fun updateMistakeStatus(mistakeId: String, status: String): CloudMistakeEntryDto?

    /** 5. GET /v1/learning/review/summary — 复习摘要（待复习/新词/学习中/今日已复习/连续天数/下次到期）。 */
    suspend fun reviewSummary(subject: String? = null): CloudReviewSummaryDto?

    /** 6. GET /v1/learning/review/queue — 到期复习队列（字词快照、补强课次与 4 档间隔预览）。 */
    suspend fun reviewQueue(
        subject: String? = null,
        locale: String? = null,
        limit: Int = DEFAULT_PAGE_LIMIT,
    ): CloudReviewQueueDto?

    /** 7. POST /v1/learning/review/submit — 提交复习评分（按 clientReviewId 幂等）。 */
    suspend fun submitReview(request: SubmitCloudReviewRequestDto): SubmitCloudReviewResponseDto?

    /** 7b. 带错误分类的提交复习评分，供离线队列区分永久拒绝与离线重试。 */
    suspend fun submitReviewDetailed(request: SubmitCloudReviewRequestDto): CloudReviewSubmitResult =
        submitReview(request)?.let(CloudReviewSubmitResult::Accepted) ?: CloudReviewSubmitResult.RetryableFailure

    /** 8. PATCH /v1/learning/review/items/{reviewItemId} — 暂停或恢复本人复习卡片。 */
    suspend fun setReviewItemSuspended(reviewItemId: String, suspended: Boolean): CloudReviewItemDto?

    /** 8b. 暂停或恢复本人复习卡片别名（便于微复习直接调 patchReviewItem）。 */
    suspend fun patchReviewItem(reviewItemId: String, suspended: Boolean): CloudReviewItemDto? =
        setReviewItemSuspended(reviewItemId, suspended)

    /** 9. GET /v1/learning/dictionary — 三合一词典查询（无需强制登录，已登录时附带 Bearer）。 */
    suspend fun searchDictionary(
        query: String? = null,
        locale: String? = null,
        subject: String = "zh",
        limit: Int = DEFAULT_PAGE_LIMIT,
    ): CloudDictionaryResponseDto? = null

    /** 10. GET /v1/learning/speaking/scenarios — 2 分钟 AI 情景开口场景列表。 */
    suspend fun speakingScenarios(
        category: String? = null,
        locale: String? = null,
    ): CloudSpeakingScenariosResponseDto? = null

    /** 11. POST /v1/learning/ai/speaking-turn — 提交一轮情景对话并获取教练点评与下一轮回复。 */
    suspend fun speakingTurn(request: CloudSpeakingTurnRequestDto): CloudSpeakingTurnResponseDto? = null

    override fun close() = Unit

    companion object {
        const val DEFAULT_PAGE_LIMIT: Int = 20
        const val MAX_PAGE_LIMIT: Int = 50
    }
}

/** 空实现（离线 / Mock 模式 / 未配置后端时使用）。 */
object NoopCloudLearningApi : CloudLearningApi {
    override suspend fun overview(): CloudLearningOverviewDto? = null
    override suspend fun updatePreferences(request: UpdateCloudPreferencesRequestDto): CloudLearningPreferencesDto? = null
    override suspend fun mistakes(
        subject: String?,
        sourceKind: String?,
        status: String?,
        courseId: String?,
        locale: String?,
        cursor: String?,
        limit: Int,
    ): CloudMistakeListDto? = null
    override suspend fun updateMistakeStatus(mistakeId: String, status: String): CloudMistakeEntryDto? = null
    override suspend fun reviewSummary(subject: String?): CloudReviewSummaryDto? = null
    override suspend fun reviewQueue(subject: String?, locale: String?, limit: Int): CloudReviewQueueDto? = null
    override suspend fun submitReview(request: SubmitCloudReviewRequestDto): SubmitCloudReviewResponseDto? = null
    override suspend fun setReviewItemSuspended(reviewItemId: String, suspended: Boolean): CloudReviewItemDto? = null
}
