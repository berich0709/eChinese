package com.echinese.core.data.content

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.PaperRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 缓存优先的试卷仓库：只把 [paper] 换成 content_blob 缓存，列表、成绩回写、预估分、
 * 定级卷和定级结果全部转给 [delegate]（本卡不改成绩相关逻辑）。
 */
class CachedPaperRepository(
    db: EchineseDb,
    private val api: ContentApi,
    private val scope: CoroutineScope,
    private val delegate: PaperRepository,
    clock: Clock = defaultCacheClock(),
) : PaperRepository {

    private val cache = ContentCache(db, clock)
    private val paperSerializer = Paper.serializer()
    private val refreshingPapers = MutableStateFlow<Set<String>>(emptySet())

    override fun papers(subjectId: String, level: String?): Flow<List<PaperSummary>> =
        delegate.papers(subjectId, level)

    override suspend fun paper(paperId: String): Paper {
        val cached = cache.read(KIND_PAPER, paperId, paperSerializer)
        if (cached != null) {
            launchPaperRefresh(paperId)
            return cached
        }
        val fresh = fetchOrNull { api.paper(paperId, null) }
        if (fresh != null) {
            cache.put(KIND_PAPER, paperId, fresh.version, fresh, paperSerializer)
            return fresh
        }
        return delegate.paper(paperId)
    }

    override suspend fun recordResult(paperId: String, score: Int, passed: Boolean) =
        delegate.recordResult(paperId, score, passed)

    override fun predictedScore(level: String): Flow<Int?> = delegate.predictedScore(level)

    override suspend fun placementPaper(): Paper = delegate.placementPaper()

    override suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome =
        delegate.placementOutcome(paperId, sectionScores)

    private fun launchPaperRefresh(paperId: String) {
        while (true) {
            val current = refreshingPapers.value
            if (paperId in current) return
            if (refreshingPapers.compareAndSet(current, current + paperId)) break
        }
        scope.launch {
            try {
                val known = cache.latestVersion(KIND_PAPER, paperId) ?: return@launch
                val fresh = fetchOrNull { api.paper(paperId, known) }
                if (fresh != null) cache.put(KIND_PAPER, paperId, fresh.version, fresh, paperSerializer)
            } finally {
                refreshingPapers.update { it - paperId }
            }
        }
    }
}
