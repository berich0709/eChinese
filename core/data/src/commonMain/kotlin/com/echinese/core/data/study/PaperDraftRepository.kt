package com.echinese.core.data.study

import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.dataIoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * RB-5（P0-4 / P0-5）：试卷草稿与待提交成绩的本机存取（kv，按 owner 作用域）。
 * 内容 JSON 由考试板块定义，这里只按 paperId 原样读写整张表，写同值时跳过通知；
 * 从 [StudyRepository] 拆出来，避免 LocalStudyRepository 超过单文件行数上限。
 */
abstract class PaperDraftRepository(
    private val store: StudyStore,
    private val io: CoroutineDispatcher = dataIoDispatcher(),
) : StudyRepository {
    private val lock = Mutex()

    override suspend fun paperDraft(paperId: String): String? =
        withContext(io) { lock.withLock { loadStringMap(store, KEY_PAPER_DRAFTS)[paperId] } }

    override suspend fun putPaperDraft(paperId: String, json: String?) =
        withContext(io) { lock.withLock { putEntry(KEY_PAPER_DRAFTS, paperId, json) } }

    override suspend fun pendingPaperResults(): Map<String, String> =
        withContext(io) { lock.withLock { loadStringMap(store, KEY_PENDING_PAPER_RESULTS) } }

    override suspend fun putPendingPaperResult(paperId: String, json: String?) =
        withContext(io) { lock.withLock { putEntry(KEY_PENDING_PAPER_RESULTS, paperId, json) } }

    private fun putEntry(key: String, paperId: String, json: String?) {
        val current = loadStringMap(store, key)
        val updated = if (json == null) current - paperId else current + (paperId to json)
        if (updated != current) saveStringMap(store, key, updated)
    }
}
