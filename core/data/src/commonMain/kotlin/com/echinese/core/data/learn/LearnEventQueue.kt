package com.echinese.core.data.learn

import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.learn.LearnEvent

/*
 * 学习记录上报队列（CT-3）：事件先写本机，登录后由 LearnEventUploader 批量发送。
 *
 * - 按 LocalOwner 隔离：游客不入队，每个账号各一条队列；
 * - 队列上限 2000 条，超出丢最旧（onboarding 前离线刷题也不至于无限占空间）；
 * - 读取时坏 JSON 直接丢掉，不让一条坏数据堵住整条队列。
 */
interface LearnEventQueue {
    suspend fun enqueue(owner: String, event: LearnEvent)
    suspend fun pending(owner: String, limit: Int): List<QueuedLearnEvent>
    suspend fun remove(owner: String, eventIds: Collection<String>)
    suspend fun count(owner: String): Int
}

/** 队列里的一条事件：[eventId] 与 [event] 冗余保存，删除时不用重新解析 JSON。 */
data class QueuedLearnEvent(val eventId: String, val event: LearnEvent)

/** 每条 owner 的队列上限（任务卡 CT-3）。 */
const val LEARN_EVENT_QUEUE_LIMIT: Int = 2000

/** 一次上传的批量上限（后端 learningEventBatchRequestSchema：≤100）。 */
const val LEARN_EVENT_BATCH_LIMIT: Int = 100

/** 数据库实现：learn_event 表；读写都限定在调用方传入的 owner。 */
class DbLearnEventQueue(
    private val db: EchineseDb,
    private val limit: Int = LEARN_EVENT_QUEUE_LIMIT,
) : LearnEventQueue {

    override suspend fun enqueue(owner: String, event: LearnEvent) {
        val json = EJson.encodeToString(LearnEvent.serializer(), event)
        db.transaction {
            db.learnEventQueries.enqueue(owner, event.eventId, json)
            val size = db.learnEventQueries.count(owner).executeAsOne()
            if (size > limit) db.learnEventQueries.trimOldest(owner, size - limit)
        }
    }

    override suspend fun pending(owner: String, limit: Int): List<QueuedLearnEvent> {
        if (limit <= 0) return emptyList()
        val rows = db.learnEventQueries.pending(owner, limit.toLong()).executeAsList()
        val result = ArrayList<QueuedLearnEvent>(rows.size)
        val broken = mutableListOf<String>()
        for (row in rows) {
            val event = runCatching { EJson.decodeFromString(LearnEvent.serializer(), row.json) }.getOrNull()
            if (event == null) broken += row.eventId else result += QueuedLearnEvent(row.eventId, event)
        }
        if (broken.isNotEmpty()) remove(owner, broken)
        return result
    }

    override suspend fun remove(owner: String, eventIds: Collection<String>) {
        if (eventIds.isEmpty()) return
        db.learnEventQueries.deleteByIds(owner, eventIds.toList())
    }

    override suspend fun count(owner: String): Int = db.learnEventQueries.count(owner).executeAsOne().toInt()
}

/** 内存实现：没有数据库（截图 / 预览）、以及单测用。行为与 [DbLearnEventQueue] 一致。 */
class MemoryLearnEventQueue(
    private val limit: Int = LEARN_EVENT_QUEUE_LIMIT,
) : LearnEventQueue {

    private val queues = mutableMapOf<String, LinkedHashMap<String, LearnEvent>>()

    override suspend fun enqueue(owner: String, event: LearnEvent) {
        val queue = queues.getOrPut(owner) { LinkedHashMap() }
        queue[event.eventId] = event
        while (queue.size > limit) {
            val oldest = queue.keys.firstOrNull() ?: break
            queue.remove(oldest)
        }
    }

    override suspend fun pending(owner: String, limit: Int): List<QueuedLearnEvent> {
        if (limit <= 0) return emptyList()
        return queues[owner].orEmpty().entries.take(limit).map { QueuedLearnEvent(it.key, it.value) }
    }

    override suspend fun remove(owner: String, eventIds: Collection<String>) {
        if (eventIds.isEmpty()) return
        val queue = queues[owner] ?: return
        eventIds.forEach { queue.remove(it) }
    }

    override suspend fun count(owner: String): Int = queues[owner]?.size ?: 0
}
