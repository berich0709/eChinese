package com.echinese.core.data.paths

/**
 * 分阶段微路径目录、个人主路径进度与搜索缺词反哺接口。
 */
interface LearningPathsApi : AutoCloseable {
    suspend fun publicPaths(
        subject: String = "zh",
        level: String? = null,
        tag: String? = null,
    ): List<PublicLearningPathSummaryDto>

    suspend fun publicPathDetail(slug: String): PublicLearningPathDetailDto?

    suspend fun activePath(): ActiveUserLearningPathDto?

    suspend fun activatePath(slug: String, applyPlacementSkips: Boolean = false): ActiveUserLearningPathDto?

    suspend fun updateStageSkip(slug: String, stageId: String, skipped: Boolean): ActiveUserLearningPathDto?

    suspend fun deactivatePath(slug: String): Boolean

    suspend fun reportSearchGap(query: String, locale: String): Boolean

    override fun close() = Unit
}

object NoopLearningPathsApi : LearningPathsApi {
    override suspend fun publicPaths(subject: String, level: String?, tag: String?): List<PublicLearningPathSummaryDto> =
        emptyList()
    override suspend fun publicPathDetail(slug: String): PublicLearningPathDetailDto? = null
    override suspend fun activePath(): ActiveUserLearningPathDto? = null
    override suspend fun activatePath(slug: String, applyPlacementSkips: Boolean): ActiveUserLearningPathDto? = null
    override suspend fun updateStageSkip(slug: String, stageId: String, skipped: Boolean): ActiveUserLearningPathDto? =
        null
    override suspend fun deactivatePath(slug: String): Boolean = false
    override suspend fun reportSearchGap(query: String, locale: String): Boolean = false
}
