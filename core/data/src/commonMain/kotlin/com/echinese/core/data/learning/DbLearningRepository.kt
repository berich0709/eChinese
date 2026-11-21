package com.echinese.core.data.learning

import app.cash.sqldelight.Query
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.LearningRepository
import com.echinese.core.data.api.SyncApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.learning.ItemRef
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.learning.ReviewQueue
import com.echinese.core.model.learning.TodayPlan
import com.echinese.core.model.score.ScoreUpdate
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.TimeZone

/**
 * 学习仓库的本地实现：record 先落 learning_event（synced = 0）再交给 [SyncWorker] 调度上传。
 * 学习统计（XP、今日分钟、连续天数、已学词数、累计时长）、知识点掌握度、
 * 按来源出练习课（warmup / unit / weak / due / wrong）和「今天的学习」计划都从本机事件现算；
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
    /** 课程仓库（本机编排：按课程树找课时、下一课）；纯预览 / 没有内容缓存时为空。 */
    private val courses: CourseRepository? = null,
) : LearningRepository {
    private val sync = SyncWorker(db, api, online, scope)

    private val eventQuery = db.learningEventQueries.all()

    /** learning_event 每变化一次 +1：SQLDelight 的查询通知是「本机事件变化」的唯一来源。 */
    private val revision = MutableStateFlow(0L)

    /**
     * 最近浏览过的课程（最新在前）。practiceLesson 只拿到来源字符串（warmup: / unit: / weak …），
     * 事件里不一定有 courseId（复习事件没有），用它找课程树；保留几个是为了课程切换面板
     * 同时订阅多门课的进度后，仍能找到目标课时 / 单元所在的那棵树。
     */
    private val recentCourseIds = MutableStateFlow<List<String>>(emptyList())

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
        rememberCourse(courseId)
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
            val events = localEvents()
            val stats = computeStats(events, clock.nowMs(), zone, snapshot)
            // 待复习数至少包含本机还没答对的错题（服务端的数也可能已经算进去，取较大值避免重复）
            return stats.copy(reviewDue = maxOf(stats.reviewDue, localWrongItems(events).size))
        }

        return combine(base, revision) { snapshot, _ -> stats(snapshot) }
            .stateIn(scope, SharingStarted.Eagerly, stats(base.value))
    }

    private fun localEvents(): List<LearningEvent> = eventQuery.executeAsList().map(LearningEventCodec::toEvent)

    private fun rememberCourse(courseId: String) {
        if (courseId.isBlank()) return
        recentCourseIds.update { current ->
            (listOf(courseId) + current.filterNot { it == courseId }).take(MAX_REMEMBERED_COURSES)
        }
    }

    /** 本机错题随事件变化（最后一次答错、之后没答对的题）。 */
    private val localWrong: Flow<List<ItemRef>> =
        revision.map { localWrongItems(localEvents()) }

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

    /** 知识点掌握度从本机事件现算；事件变化（[revision]）时重新发值。 */
    override fun mastery(): Flow<Map<String, Float>> =
        revision.map { computeMastery(localEvents(), zone) }.distinctUntilChanged()

    override suspend fun practiceLesson(source: String): Lesson {
        if (!isLocalPracticeSource(source)) return delegate.practiceLesson(source)
        return selectPracticeLesson(
            source = source,
            events = localEvents(),
            courses = courses,
            zone = zone,
            courseIdHints = recentCourseIds.value,
        )
    }

    override suspend fun todayPlan(courseId: String): TodayPlan {
        rememberCourse(courseId)
        return buildTodayPlan(courseId, localEvents(), courses, zone)
    }

    private companion object {
        /** 记住最近几门课：课程切换面板会同时订阅多门课的进度。 */
        const val MAX_REMEMBERED_COURSES = 8
    }
}
