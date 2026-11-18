package com.echinese.core.data.learning

import com.echinese.core.data.api.SyncApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.learning.LearningEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 学习事件上传队列。
 *
 * - [enqueue]：写 learning_event（synced = 0），在线时合并 300ms 内的多次写入后上传；
 * - [flush]：按 ts 从早到晚分批（每批最多 50 条）上报，只把服务端回执里的 acceptedIds 标记已同步；
 * - 失败保留未同步并指数退避（1s、2s、4s… 上限 60s），联网状态 false → true 时立即重试。
 *
 * 协程作用域由调用方传入：生产环境跟 App 生命周期，测试用 TestScope 的虚拟时间。
 */
internal class SyncWorker(
    private val db: EchineseDb,
    private val api: SyncApi,
    private val online: StateFlow<Boolean>,
    private val scope: CoroutineScope,
) {
    private val queries = db.learningEventQueries
    private val _pendingCount = MutableStateFlow(queries.pendingCount().executeAsOne().toInt())
    val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()

    /**
     * 调度相关的状态（debounceJob / retryJob / backoffMs）只在这个单线程视图上读写：
     * App 作用域是多线程调度器，直接改会有竞态；limitedParallelism(1) 只是串行化，测试的虚拟时间照常生效。
     */
    @OptIn(ExperimentalCoroutinesApi::class, ExperimentalStdlibApi::class)
    private val serial: CoroutineContext =
        (scope.coroutineContext[CoroutineDispatcher] ?: Dispatchers.Default).limitedParallelism(1)

    private val flushMutex = Mutex()
    private var debounceJob: Job? = null
    private var retryJob: Job? = null
    private var backoffMs = INITIAL_BACKOFF_MS

    init {
        scope.launch(serial) {
            var wasOnline = online.value
            if (wasOnline) requestImmediateFlush()
            // StateFlow 本身就会去重，只在值变化时收到新值。
            online.collect { isOnline ->
                if (isOnline && !wasOnline) requestImmediateFlush()
                wasOnline = isOnline
            }
        }
    }

    /** 写入一条事件并调度上传；在线时合并 300ms 内的多次写入。 */
    fun enqueue(event: LearningEvent) {
        queries.put(
            id = event.id,
            ts = event.atMs,
            kind = event.kind,
            itemId = event.itemId,
            itemVersion = event.itemVersion?.toLong(),
            contextJson = LearningEventCodec.contextJson(event),
            responseJson = LearningEventCodec.responseJson(event.response),
            resultJson = LearningEventCodec.resultJson(event.result),
            synced = 0L,
        )
        refreshPendingCount()
        scope.launch(serial) {
            if (online.value && retryJob?.isActive != true) scheduleFlush(COALESCE_MS)
        }
    }

    /** 立即上传一批或多批；供联网恢复和测试调用。 */
    suspend fun flush() {
        flushOnce()
    }

    private fun requestImmediateFlush() {
        backoffMs = INITIAL_BACKOFF_MS
        retryJob?.cancel()
        retryJob = null
        debounceJob?.cancel()
        debounceJob = null
        scope.launch(serial) { flushOnce() }
    }

    private fun scheduleFlush(delayMs: Long) {
        debounceJob?.cancel()
        debounceJob = scope.launch(serial) {
            delay(delayMs)
            debounceJob = null
            flushOnce()
        }
    }

    private suspend fun flushOnce() {
        if (!online.value) return
        val complete = try {
            flushMutex.withLock { drain() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
        if (complete) {
            backoffMs = INITIAL_BACKOFF_MS
            retryJob?.cancel()
            retryJob = null
        } else if (online.value) {
            scheduleRetry()
        }
    }

    /** 按时间顺序循环取批上传；返回是否已清空待上传队列。 */
    private suspend fun drain(): Boolean {
        while (online.value) {
            val rows = queries.pending(BATCH_SIZE).executeAsList()
            if (rows.isEmpty()) return true

            val ack = api.uploadEvents(rows.map(LearningEventCodec::toEvent))
            val batchIds = rows.mapTo(HashSet()) { it.id }
            val accepted = ack.acceptedIds.filterTo(HashSet()) { it in batchIds }
            if (accepted.isNotEmpty()) {
                queries.markSynced(accepted.toList())
                refreshPendingCount()
            }
            // 服务端没有全部接收（部分回执）时停止本次循环，交给退避重试，避免空转。
            if (accepted.size < rows.size) {
                return queries.pendingCount().executeAsOne() == 0L
            }
        }
        return false
    }

    private fun scheduleRetry() {
        retryJob?.cancel()
        val waitMs = backoffMs
        backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
        retryJob = scope.launch(serial) {
            delay(waitMs)
            retryJob = null
            flushOnce()
        }
    }

    private fun refreshPendingCount() {
        _pendingCount.value = queries.pendingCount().executeAsOne().toInt()
    }

    private companion object {
        const val BATCH_SIZE = 50L
        const val COALESCE_MS = 300L
        const val INITIAL_BACKOFF_MS = 1_000L
        const val MAX_BACKOFF_MS = 60_000L
    }
}
