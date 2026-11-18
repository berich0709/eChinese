package com.echinese.core.data.learning

import com.echinese.core.data.api.LearningRepository
import com.echinese.core.data.api.SyncApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.learning.ItemRef
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.learning.ReviewQueue
import com.echinese.core.model.score.ScoreUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * 学习仓库的本地实现：record 先落 learning_event（synced = 0）再交给 [SyncWorker] 调度上传。
 * 进度、复习队列、错题本等仍由 [delegate] 提供，后续卡片替换为服务端/本地实现。
 */
class DbLearningRepository(
    db: EchineseDb,
    api: SyncApi,
    online: StateFlow<Boolean>,
    scope: CoroutineScope,
    private val delegate: LearningRepository,
) : LearningRepository {
    private val sync = SyncWorker(db, api, online, scope)

    /** 待同步事件数（「我的」页以后显示「N 条待同步」）。 */
    val pendingCount: StateFlow<Int> = sync.pendingCount

    override suspend fun record(event: LearningEvent) {
        sync.enqueue(event)
    }

    override fun progress(courseId: String): StateFlow<ProgressSnapshot> = delegate.progress(courseId)

    override fun reviewQueue(): Flow<ReviewQueue> = delegate.reviewQueue()

    override fun wrongBook(): Flow<List<ItemRef>> = delegate.wrongBook()

    override fun wordBook(): Flow<List<ItemRef>> = delegate.wordBook()

    override suspend fun addWord(item: ItemRef) = delegate.addWord(item)

    override fun scoreUpdates(): Flow<ScoreUpdate> = delegate.scoreUpdates()

    override suspend fun practiceLesson(source: String): Lesson = delegate.practiceLesson(source)
}
