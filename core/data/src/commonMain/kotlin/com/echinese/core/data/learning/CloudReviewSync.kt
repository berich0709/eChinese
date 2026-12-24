package com.echinese.core.data.learning

import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.study.defaultStudyClock
import com.echinese.core.data.study.ownerScopedKey
import com.echinese.core.model.EJson
import com.echinese.core.model.account.LocalOwner
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlin.random.Random
import kotlin.time.Instant

/*
 * 云端 FSRS 复习评分离线补传队列（REQ-022）：
 *
 * - 当 POST /v1/learning/review/submit 因离线 / 超时 / 5xx 失败时，将待提交记录
 *   {reviewItemId, rating, clientReviewId, reviewedAt, durationMs?} 持久化进 SQLite kv 表，
 *   按 LocalOwner（`u/<userId>/learning.review_pending`）隔离，游客不入队；
 * - 联网或下次打开 3 分钟微复习时自动按 FIFO 幂等补传（后端以 `(userId, clientReviewId)` 去重）；
 * - 后端返回 404 / 409 / 422 永久拒绝时剔除该条，避免单条坏数据堵死后续补传。
 */

/** SQLite kv 读写抽象：生产环境走 [DbCloudReviewKvStore]，无数据库 / commonTest 走 [MemoryCloudReviewKvStore]。 */
interface CloudReviewKvStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
}

/** 基于 SQLDelight `kv` 表的持久化实现。 */
class DbCloudReviewKvStore(private val db: EchineseDb) : CloudReviewKvStore {
    override fun get(key: String): String? = db.kvQueries.get(key).executeAsOneOrNull()
    override fun put(key: String, value: String) {
        db.kvQueries.put(key, value)
    }
    override fun remove(key: String) {
        db.kvQueries.remove(key)
    }
}

/** 内存实现：单测或无数据库环境使用。 */
class MemoryCloudReviewKvStore : CloudReviewKvStore {
    private val map = LinkedHashMap<String, String>()
    override fun get(key: String): String? = map[key]
    override fun put(key: String, value: String) {
        map[key] = value
    }
    override fun remove(key: String) {
        map.remove(key)
    }
}

/** 持久化在 kv 中的一条待补传复习评分。 */
@Serializable
data class PendingCloudReview(
    val reviewItemId: String,
    val rating: Int,
    val clientReviewId: String,
    val reviewedAt: String,
    val durationMs: Long? = null,
)

/** 一次补传扫描的汇总结果。 */
data class CloudReviewFlushResult(
    val synced: Int = 0,
    val rejected: Int = 0,
    val remaining: Int = 0,
)

class CloudReviewSync(
    private val api: CloudLearningApi,
    private val kv: CloudReviewKvStore,
    private val owner: () -> String,
    private val clock: Clock = defaultStudyClock(),
    private val maxQueueSize: Int = DEFAULT_MAX_QUEUE_SIZE,
) {
    constructor(
        api: CloudLearningApi,
        db: EchineseDb,
        owner: () -> String,
        clock: Clock = defaultStudyClock(),
        maxQueueSize: Int = DEFAULT_MAX_QUEUE_SIZE,
    ) : this(api, DbCloudReviewKvStore(db), owner, clock, maxQueueSize)

    private val lock = Mutex()

    /**
     * 立即尝试提交一条云端复习评分；若因离线 / 超时 / 5xx 失败，持久化入待补传队列。
     * 返回 true 表示已成功送达服务端（含服务端幂等去重 duplicate = true）。
     */
    suspend fun submitOrQueue(
        reviewItemId: String,
        rating: Int,
        clientReviewId: String = generateClientReviewId(clock.nowMs()),
        reviewedAt: String = Instant.fromEpochMilliseconds(clock.nowMs()).toString(),
        durationMs: Long? = null,
    ): Boolean {
        val currentOwner = owner()
        if (currentOwner == LocalOwner.GUEST || reviewItemId.isBlank()) return false
        val clampedRating = rating.coerceIn(CloudReviewRating.AGAIN, CloudReviewRating.EASY)
        val pending = PendingCloudReview(
            reviewItemId = reviewItemId,
            rating = clampedRating,
            clientReviewId = clientReviewId,
            reviewedAt = reviewedAt,
            durationMs = durationMs?.takeIf { it >= 0L },
        )
        val result = try {
            api.submitReviewDetailed(pending.toRequest())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            CloudReviewSubmitResult.RetryableFailure
        }
        return when (result) {
            is CloudReviewSubmitResult.Accepted -> true
            is CloudReviewSubmitResult.Rejected -> false
            CloudReviewSubmitResult.RetryableFailure -> {
                lock.withLock { enqueueLocked(currentOwner, pending) }
                false
            }
        }
    }

    /**
     * 按 FIFO 顺序补传当前登录账号的离线待提交复习记录。
     * 遇到离线 / 临时失败时保留剩余记录并提前停止，避免无谓超时风暴。
     */
    suspend fun flush(): CloudReviewFlushResult {
        val currentOwner = owner()
        if (currentOwner == LocalOwner.GUEST) return CloudReviewFlushResult()
        val snapshot = lock.withLock { loadLocked(currentOwner) }
        if (snapshot.isEmpty()) return CloudReviewFlushResult()

        val doneIds = mutableSetOf<String>()
        var synced = 0
        var rejected = 0

        for (item in snapshot) {
            if (owner() != currentOwner) break
            val result = try {
                api.submitReviewDetailed(item.toRequest())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                CloudReviewSubmitResult.RetryableFailure
            }
            when (result) {
                is CloudReviewSubmitResult.Accepted -> {
                    doneIds += item.clientReviewId
                    synced++
                }
                is CloudReviewSubmitResult.Rejected -> {
                    doneIds += item.clientReviewId
                    rejected++
                }
                CloudReviewSubmitResult.RetryableFailure -> break
            }
        }

        val remaining = lock.withLock {
            if (doneIds.isNotEmpty()) {
                val latest = loadLocked(currentOwner).filterNot { it.clientReviewId in doneIds }
                saveLocked(currentOwner, latest)
                latest.size
            } else {
                loadLocked(currentOwner).size
            }
        }
        return CloudReviewFlushResult(synced = synced, rejected = rejected, remaining = remaining)
    }

    /** 当前登录账号的待补传条数；游客恒为 0。 */
    suspend fun pendingCount(): Int {
        val currentOwner = owner()
        if (currentOwner == LocalOwner.GUEST) return 0
        return lock.withLock { loadLocked(currentOwner).size }
    }

    /** 当前登录账号的待补传明细快照（按入队顺序）；游客为空列表。 */
    suspend fun pendingItems(): List<PendingCloudReview> {
        val currentOwner = owner()
        if (currentOwner == LocalOwner.GUEST) return emptyList()
        return lock.withLock { loadLocked(currentOwner) }
    }

    private fun enqueueLocked(currentOwner: String, item: PendingCloudReview) {
        val existing = loadLocked(currentOwner)
        if (existing.any { it.clientReviewId == item.clientReviewId }) return
        val updated = (existing + item).takeLast(maxQueueSize.coerceAtLeast(1))
        saveLocked(currentOwner, updated)
    }

    private fun loadLocked(currentOwner: String): List<PendingCloudReview> {
        val raw = kv.get(queueKey(currentOwner)) ?: return emptyList()
        return runCatching { EJson.decodeFromString(PendingListSerializer, raw) }
            .getOrDefault(emptyList())
    }

    private fun saveLocked(currentOwner: String, items: List<PendingCloudReview>) {
        val key = queueKey(currentOwner)
        if (items.isEmpty()) {
            kv.remove(key)
        } else {
            kv.put(key, EJson.encodeToString(PendingListSerializer, items))
        }
    }

    private fun queueKey(currentOwner: String): String = ownerScopedKey(currentOwner, KEY_PENDING_REVIEWS)

    private fun PendingCloudReview.toRequest(): SubmitCloudReviewRequestDto = SubmitCloudReviewRequestDto(
        clientReviewId = clientReviewId,
        reviewItemId = reviewItemId,
        rating = rating,
        durationMs = durationMs,
        reviewedAt = reviewedAt,
    )

    companion object {
        internal const val KEY_PENDING_REVIEWS: String = "learning.review_pending"
        const val DEFAULT_MAX_QUEUE_SIZE: Int = 200
        private val PendingListSerializer = ListSerializer(PendingCloudReview.serializer())
    }
}

/**
 * 生成符合后端 clientReviewIdSchema（8..64 位 `[A-Za-z0-9._:-]+`）的全局唯一幂等键。
 * commonMain 禁 java.util.UUID，用毫秒时间戳 + 序号 + 32 位随机 hex 拼装。
 */
fun generateClientReviewId(atMs: Long, seq: Int = 0): String {
    val bytes = ByteArray(4)
    Random.nextBytes(bytes)
    val hex = "0123456789abcdef"
    val suffix = buildString(8) {
        for (b in bytes) {
            val v = b.toInt() and 0xff
            append(hex[v ushr 4]).append(hex[v and 0x0f])
        }
    }
    return "rev_${atMs}_${seq}_$suffix"
}
