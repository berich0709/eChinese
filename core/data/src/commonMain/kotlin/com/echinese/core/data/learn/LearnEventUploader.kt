package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnProgressApi
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.content.PerfLog
import com.echinese.core.model.account.LocalOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * 学习记录上传（CT-3）：把当前账号队列里的事件按 ≤100 一批发给后端。
 *
 * - accepted / duplicates / rejected 都从队列删除（rejected 是后端判定为坏数据，不再重试）；
 * - 网络错误、401 等异常原样保留队列，下次登录 / 回前台 / 下课再试；
 * - 只有登录账号有队列（游客的本地学习记录不上报）；
 * - 用 Mutex 串行化：登录、回前台、下课可能同时触发上传。
 */
class LearnEventUploader(
    private val api: LearnProgressApi,
    private val queue: LearnEventQueue,
    private val owner: () -> String,
    private val isLoggedIn: () -> Boolean = { true },
    /** 调试包上传结果日志（tag EchinesePerf，release 壳传 [NoopPerfLog]）。 */
    private val perf: PerfLog = NoopPerfLog,
) {
    private val lock = Mutex()

    /** 上传当前账号的待发队列；没有登录 / 游客 / 网络失败时安静返回。 */
    suspend fun upload() {
        if (!isLoggedIn()) return
        val current = owner()
        if (current == LocalOwner.GUEST) return
        lock.withLock {
            var batches = 0
            while (batches++ < MAX_BATCHES_PER_UPLOAD) {
                val pending = queue.pending(current, LEARN_EVENT_BATCH_LIMIT)
                if (pending.isEmpty()) return@withLock
                val result = try {
                    api.sendEvents(pending.map { it.event })
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    // 可重试：队列原样保留，下一次触发再发。
                    perf.log("learn upload failed ${failure::class.simpleName ?: "Exception"}")
                    return@withLock
                }
                perf.log(
                    "learn upload sent=${pending.size} accepted=${result.accepted.size} " +
                        "duplicates=${result.duplicates.size} rejected=${result.rejected.size}",
                )
                val delivered = (result.accepted + result.duplicates + result.rejected).toSet()
                val inBatch = pending.map { it.eventId }.filter { it in delivered }
                if (inBatch.isEmpty()) return@withLock
                queue.remove(current, inBatch)
                // 后端只接受了其中一部分时继续下一批；整批都在队列外时上面的 inBatch 已兜底。
                if (queue.count(current) == 0) return@withLock
            }
        }
    }

    private companion object {
        /** 队列上限 2000 / 每批 100，一次触发最多排空 20 批；防止异常数据导致死循环。 */
        const val MAX_BATCHES_PER_UPLOAD = 20
    }
}
