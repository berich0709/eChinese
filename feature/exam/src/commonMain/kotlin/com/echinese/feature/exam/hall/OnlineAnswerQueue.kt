package com.echinese.feature.exam.hall

import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.exam.ExamApiException
import com.echinese.core.data.exam.ExamAttemptStateDto
import com.echinese.core.data.exam.SaveAnswerItemDto
import com.echinese.core.data.exam.SaveAnswersRequestDto
import com.echinese.core.data.exam.formatIsoMillis
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/*
 * 正式考试节流批量答卷保存队列（REQ-006）：
 * - 同一题多次作答只保留最新一次（递增 clientSeq），节流合并为单次 PUT /v1/exam/attempts/{id}/answers；
 * - 网络失败把未成功送达的条目保留回队列（若期间没有更新的修改）并触发重试；
 * - 遇到 409 exam_session_replaced 立即回调 [onSessionReplaced]，待接管拿到新 sessionId 后继续发送。
 */

internal const val ANSWER_THROTTLE_MS = 1_200L
private const val SAVE_BATCH_LIMIT = 200

internal sealed interface FlushOutcome {
    data object Idle : FlushOutcome
    data class Saved(val attempt: ExamAttemptStateDto?) : FlushOutcome
    data object SessionReplaced : FlushOutcome
    data class Failed(val error: Throwable) : FlushOutcome
}

internal class OnlineAnswerQueue(
    private val api: ExamApi,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val throttleMs: Long = ANSWER_THROTTLE_MS,
    private val onStatus: (AnswerSyncStatus) -> Unit,
    private val onAttemptUpdated: (ExamAttemptStateDto) -> Unit,
    private val onSessionReplaced: () -> Unit,
) {
    private val lock = Mutex()
    private val pending = LinkedHashMap<String, SaveAnswerItemDto>()
    private var attemptId: String = ""
    private var sessionId: String = ""
    private var clientSeq: Int = 0
    private var pausedForReplace: Boolean = false
    private var scheduledJob: Job? = null

    suspend fun bind(attemptId: String, sessionId: String, initialSeq: Int) {
        lock.withLock {
            this.attemptId = attemptId
            this.sessionId = sessionId
            if (initialSeq > clientSeq) clientSeq = initialSeq
            pausedForReplace = false
        }
    }

    suspend fun updateSession(newSessionId: String) {
        lock.withLock {
            sessionId = newSessionId
            pausedForReplace = false
        }
    }

    suspend fun hasPending(): Boolean = lock.withLock { pending.isNotEmpty() }

    /** 入队一道题的最新作答（null 表示清空），自动递增 clientSeq 并触发节流批量保存。 */
    suspend fun enqueue(questionId: String, response: JsonObject?) {
        val shouldSchedule = lock.withLock {
            clientSeq += 1
            pending[questionId] = SaveAnswerItemDto(
                questionId = questionId,
                response = response,
                clientSeq = clientSeq,
                answeredAt = formatIsoMillis(clock.nowMs()),
            )
            !pausedForReplace
        }
        if (shouldSchedule) scheduleFlush()
    }

    private fun scheduleFlush() {
        scheduledJob?.cancel()
        scheduledJob = scope.launch {
            if (throttleMs > 0L) delay(throttleMs)
            flush()
        }
    }

    /** 立即把队列里全部待保存作答按 200 条一批发出（交分部 / 交卷 / 退出前调用）。 */
    suspend fun flush(): FlushOutcome {
        scheduledJob?.cancel()
        var latestAttempt: ExamAttemptStateDto? = null
        while (true) {
            val snapshot = lock.withLock {
                if (pausedForReplace || pending.isEmpty() || attemptId.isEmpty() || sessionId.isEmpty()) {
                    null
                } else {
                    val batch = pending.values.take(SAVE_BATCH_LIMIT)
                    batch.forEach { pending.remove(it.questionId) }
                    Triple(attemptId, sessionId, batch)
                }
            } ?: return if (latestAttempt != null) FlushOutcome.Saved(latestAttempt) else FlushOutcome.Idle

            val (id, sid, batch) = snapshot
            onStatus(AnswerSyncStatus.Syncing)
            try {
                val resp = api.saveAnswers(id, SaveAnswersRequestDto(sid, batch))
                resp.attempt?.let {
                    latestAttempt = it
                    onAttemptUpdated(it)
                }
                val more = lock.withLock { pending.isNotEmpty() }
                if (!more) {
                    onStatus(AnswerSyncStatus.Saved)
                    return FlushOutcome.Saved(latestAttempt)
                }
            } catch (e: CancellationException) {
                requeueIfOlder(batch)
                throw e
            } catch (e: ExamApiException) {
                requeueIfOlder(batch)
                if (e.isSessionReplaced) {
                    lock.withLock { pausedForReplace = true }
                    onStatus(AnswerSyncStatus.Failed)
                    onSessionReplaced()
                    return FlushOutcome.SessionReplaced
                }
                onStatus(AnswerSyncStatus.Failed)
                return FlushOutcome.Failed(e)
            } catch (e: Exception) {
                requeueIfOlder(batch)
                onStatus(AnswerSyncStatus.Failed)
                return FlushOutcome.Failed(e)
            }
        }
    }

    fun cancel() {
        scheduledJob?.cancel()
    }

    private suspend fun requeueIfOlder(batch: List<SaveAnswerItemDto>) {
        lock.withLock {
            for (item in batch) {
                val newer = pending[item.questionId]
                if (newer == null || newer.clientSeq < item.clientSeq) {
                    pending[item.questionId] = item
                }
            }
        }
    }
}
