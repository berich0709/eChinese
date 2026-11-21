package com.echinese.core.data.learning

import app.cash.sqldelight.Query
import com.echinese.core.data.api.LearningRepository
import com.echinese.core.data.api.SyncApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.learning.ItemRef
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.learning.ReviewQueue
import com.echinese.core.model.score.ScoreUpdate
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.TimeZone

/**
 * 学习仓库的本地实现：record 先落 learning_event（synced = 0）再交给 [SyncWorker] 调度上传。
 * 学习统计（XP、今日分钟、连续天数、已学词数、累计时长）从本机事件现算，
 * 其余（复习队列、错题本等）仍由 [delegate] 提供。
 */
class DbLearningRepository(
    db: EchineseDb,
    api: SyncApi,
    online: StateFlow<Boolean>,
    private val scope: CoroutineScope,
    private val delegate: LearningRepository,
    private val clock: Clock = defaultStatsClock(),
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) : LearningRepository {
    private val sync = SyncWorker(db, api, online, scope)

    private val eventQuery = db.learningEventQueries.all()

    /** learning_event 每变化一次 +1：SQLDelight 的查询通知是「本机事件变化」的唯一来源。 */
    private val revision = MutableStateFlow(0L)

    /** 每个 courseId 复用一条进度流（HUD、课程面板、完成页会反复订阅同一个课程）。 */
    private val statsFlows = MutableStateFlow<Map<String, StateFlow<ProgressSnapshot>>>(emptyMap())

    init {
        eventQuery.addListener(object : Query.Listener {
            override fun queryResultsChanged() {
                revision.value += 1L
            }
        })
    }

    /** 待同步事件数（「我的」页以后显示「N 条待同步」）。 */
    val pendingCount: StateFlow<Int> = sync.pendingCount

    override suspend fun record(event: LearningEvent) {
        sync.enqueue(event)
    }

    override fun progress(courseId: String): StateFlow<ProgressSnapshot> {
        statsFlows.value[courseId]?.let { return it }
        val created = createStatsFlow(courseId)
        // 并发首次订阅同一个 courseId 时只保留先写入的那条；后创建的那条不会被引用。
        while (true) {
            val current = statsFlows.value
            current[courseId]?.let { return it }
            if (statsFlows.compareAndSet(current, current + (courseId to created))) return created
        }
    }

    private fun createStatsFlow(courseId: String): StateFlow<ProgressSnapshot> {
        val base = delegate.progress(courseId)

        fun stats(snapshot: ProgressSnapshot): ProgressSnapshot {
            val events = eventQuery.executeAsList().map(LearningEventCodec::toEvent)
            val stats = computeStats(events, clock.nowMs(), zone, snapshot)
            // 待复习数至少包含本机还没答对的错题（服务端的数也可能已经算进去，取较大值避免重复）
            return stats.copy(reviewDue = maxOf(stats.reviewDue, localWrongItems(events).size))
        }

        return combine(base, revision) { snapshot, _ -> stats(snapshot) }
            .stateIn(scope, SharingStarted.Eagerly, stats(base.value))
    }

    /** 本机错题随事件变化（最后一次答错、之后没答对的题）。 */
    private val localWrong: Flow<List<ItemRef>> =
        revision.map { localWrongItems(eventQuery.executeAsList().map(LearningEventCodec::toEvent)) }

    /** 今日复习 = 服务端下发的队列 + 本机错题（还没同步的错题也要能马上复习）。 */
    override fun reviewQueue(): Flow<ReviewQueue> = combine(delegate.reviewQueue(), localWrong) { queue, wrong ->
        queue.copy(dueToday = (queue.dueToday + wrong).distinctBy { it.itemId })
    }

    /** 错题本 = 服务端错题 + 本机错题，按题目去重。 */
    override fun wrongBook(): Flow<List<ItemRef>> = combine(delegate.wrongBook(), localWrong) { server, wrong ->
        (wrong + server).distinctBy { it.itemId }
    }

    override fun wordBook(): Flow<List<ItemRef>> = delegate.wordBook()

    override suspend fun addWord(item: ItemRef) = delegate.addWord(item)

    override fun scoreUpdates(): Flow<ScoreUpdate> = delegate.scoreUpdates()

    override suspend fun practiceLesson(source: String): Lesson = delegate.practiceLesson(source)
}
