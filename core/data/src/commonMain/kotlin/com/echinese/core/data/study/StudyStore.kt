package com.echinese.core.data.study

import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.account.LocalOwner
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext

/**
 * 学习记录的本机存储（契约 repos）。
 *
 * - 作答写 attempt 表（只增不改，synced = 0 表示待上传）；
 * - 小数据（目标、已熟悉、收藏、每课进度）以 JSON 存 kv 表；
 * - 本机数据按 [LocalOwner] 分开：游客一份、每个登录账号各一份，彼此看不到。
 *
 * 抽成接口是为了单测与没有数据库的预览使用 [MemoryStudyStore]；SQLDelight 的驱动由壳传入。
 */
interface StudyStore {
    /** 写入当前 owner 的一条作答；相同 id 重复写入被忽略（服务端按 id 幂等）。 */
    fun put(attempt: Attempt)
    /** 当前 owner 的全部作答，按发生时间升序。 */
    fun all(): List<Attempt>
    /** 当前 owner 是否已有作答记录（REQ-015）：默认退回 all()，数据库实现走轻量 count 查询。 */
    fun hasAttempts(): Boolean = all().isNotEmpty()
    /** 当前 owner 在 [atMs] 之后（含）的作答，按发生时间升序。 */
    fun since(atMs: Long): List<Attempt>
    /** 当前 owner 的待上传作答，按发生时间升序，最多 [limit] 条。 */
    fun pending(limit: Int): List<Attempt>
    /** 标记当前 owner 的作答已上传（幂等）。 */
    fun markSynced(ids: List<String>)
    /** 读当前 owner 的小数据；没有时返回 null。 */
    fun get(key: String): String?
    /** 写当前 owner 的小数据（覆盖）。 */
    fun put(key: String, value: String)
    /**
     * 清空当前 owner 的学习记录：attempt 表 + 全部 `study.*` / `score:*` kv。
     * 设置、会话、断点等其它 kv，以及其它 owner 的数据都不属于这次清空范围。
     */
    fun clear()
    /**
     * 监听学习数据被写入（同进程内跨仓库实例，例如演示数据工具直接写 store）。
     * 返回取消监听的函数；实现不支持时返回空操作，此时只影响同一仓库实例内的流。
     * `score:<日期>` 快照只被 scoreHistory 读取，没有 Flow 依赖它，写入时不通知。
     */
    fun observe(listener: () -> Unit): () -> Unit = { }
    /**
     * 把一批写入合并到同一事务、只通知一次（P1-13）。
     * 默认实现直接执行；数据库与内存实现会推迟到整批写完再通知。
     */
    fun <T> transaction(block: () -> T): T = block()
    /**
     * 会话（学习数据归属）变化后调用：让依赖 [observe] 的仓库（目标 / 收藏 / 环节记录 /
     * 作答派生流）丢掉上一个 owner 的内存缓存并重新读当前 owner 的数据。
     */
    fun notifyChanged()
}

/** [StudyStore] 的数据库实现：attempt 表 + kv 表；读写都限定在构造时注入的 [owner]。 */
class DbStudyStore(
    private val db: EchineseDb,
    private val owner: () -> String = { LocalOwner.GUEST },
) : StudyStore {

    private val listeners = mutableListOf<() -> Unit>()
    private var batchDepth = 0
    private var batchNotify = false

    override fun put(attempt: Attempt) {
        // pointIds 列是逗号分隔的快照（主考点在前）；json 列存整条 Attempt，字段以后扩展不用迁移。
        db.attemptQueries.put(
            attempt.id,
            attempt.atMs,
            attempt.itemId,
            attempt.pointIds.joinToString(POINT_SEPARATOR),
            attempt.context.source,
            attempt.correct?.let { if (it) 1L else 0L },
            EJson.encodeToString(Attempt.serializer(), attempt),
            owner(),
        )
        signalChanged()
    }

    override fun all(): List<Attempt> = db.attemptQueries.all(owner()).executeAsList().mapNotNull { row ->
        decode(row.json, row.id, row.atMs, row.itemId, row.pointIds, row.source, row.correct)
    }

    override fun hasAttempts(): Boolean = db.attemptQueries.count(owner()).executeAsOne() > 0L

    override fun since(atMs: Long): List<Attempt> =
        db.attemptQueries.since(owner(), atMs).executeAsList().mapNotNull { row ->
            decode(row.json, row.id, row.atMs, row.itemId, row.pointIds, row.source, row.correct)
        }

    override fun pending(limit: Int): List<Attempt> =
        db.attemptQueries.pending(owner(), limit.toLong()).executeAsList().mapNotNull { row ->
            decode(row.json, row.id, row.atMs, row.itemId, row.pointIds, row.source, row.correct)
        }

    override fun markSynced(ids: List<String>) {
        if (ids.isNotEmpty()) db.attemptQueries.markSynced(owner(), ids)
    }

    override fun get(key: String): String? = db.kvQueries.get(scoped(key)).executeAsOneOrNull()

    override fun put(key: String, value: String) {
        db.kvQueries.put(scoped(key), value)
        // 只有学习键（目标 / 收藏 / 练熟 / 环节）变化才通知；score 快照、设置、视频续播位置不通知。
        if (isLearningKey(key)) signalChanged()
    }

    override fun clear() {
        val current = owner()
        db.transaction {
            db.attemptQueries.deleteAll(current)
            db.kvQueries.all().executeAsList()
                .filter { isOwnerScopedKey(it.key, current) }
                .forEach { db.kvQueries.remove(it.key) }
        }
        signalChanged()
    }

    override fun observe(listener: () -> Unit): () -> Unit = addListener(listeners, listener)

    override fun <T> transaction(block: () -> T): T {
        if (batchDepth > 0) return block()
        batchDepth = 1
        var committed = false
        try {
            val result = db.transactionWithResult { block() }
            committed = true
            return result
        } finally {
            batchDepth = 0
            if (committed && batchNotify) notifyChanged()
            batchNotify = false
        }
    }

    override fun notifyChanged() {
        listeners.toList().forEach { it() }
    }

    private fun signalChanged() {
        if (batchDepth > 0) batchNotify = true else notifyChanged()
    }

    /** 学习键按 owner 加前缀；设置 / 会话 / 断点等整机共用的键保持原样。 */
    private fun scoped(key: String): String = if (isOwnedKey(key)) ownerScopedKey(owner(), key) else key

    /**
     * 行 → Attempt：优先解 json 列；json 坏掉时从各列降级还原（判分结果可能丢失），
     * 不因为一条坏数据让整份学习记录读不出来。
     */
    private fun decode(
        json: String,
        id: String,
        atMs: Long,
        itemId: String,
        pointIds: String,
        source: String,
        correct: Long?,
    ): Attempt = runCatching { EJson.decodeFromString(Attempt.serializer(), json) }.getOrNull() ?: Attempt(
        id = id,
        atMs = atMs,
        itemId = itemId,
        pointIds = pointIds.split(POINT_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() },
        correct = correct?.let { it != 0L },
        context = AttemptContext(source = source),
    )

    private companion object {
        const val POINT_SEPARATOR = ","
    }
}

/**
 * 内存实现：单测、预览、以及没有数据库时使用。行为与 [DbStudyStore] 一致
 * （按 id 幂等、按时间升序、待上传队列、按 owner 隔离）。
 */
class MemoryStudyStore(
    initialAttempts: List<Attempt> = emptyList(),
    private val owner: () -> String = { LocalOwner.GUEST },
) : StudyStore {

    private class Entry(val owner: String, val attempt: Attempt, var synced: Boolean = false)

    private val attempts = LinkedHashMap<String, Entry>()
    private val values = mutableMapOf<String, String>()
    private val listeners = mutableListOf<() -> Unit>()
    private var batchDepth = 0
    private var batchNotify = false

    init {
        val initialOwner = owner()
        initialAttempts.forEach { attempts[it.id] = Entry(initialOwner, it) }
    }

    override fun put(attempt: Attempt) {
        if (attempt.id !in attempts) {
            attempts[attempt.id] = Entry(owner(), attempt)
            signalChanged()
        }
    }

    override fun all(): List<Attempt> {
        val current = owner()
        return attempts.values.filter { it.owner == current }.sortedBy { it.attempt.atMs }.map { it.attempt }
    }

    override fun hasAttempts(): Boolean {
        val current = owner()
        return attempts.values.any { it.owner == current }
    }

    override fun since(atMs: Long): List<Attempt> = all().filter { it.atMs >= atMs }

    override fun pending(limit: Int): List<Attempt> {
        val current = owner()
        return attempts.values
            .filter { it.owner == current && !it.synced }
            .sortedBy { it.attempt.atMs }
            .take(limit)
            .map { it.attempt }
    }

    override fun markSynced(ids: List<String>) {
        if (ids.isEmpty()) return
        val current = owner()
        val targets = ids.toSet()
        attempts.values.forEach {
            if (it.owner == current && it.attempt.id in targets) it.synced = true
        }
    }

    override fun get(key: String): String? = values[scoped(key)]

    override fun put(key: String, value: String) {
        values[scoped(key)] = value
        if (isLearningKey(key)) signalChanged()
    }

    override fun clear() {
        val current = owner()
        attempts.entries.removeAll { it.value.owner == current }
        values.keys.filter { isOwnerScopedKey(it, current) }.forEach { values.remove(it) }
        signalChanged()
    }

    override fun observe(listener: () -> Unit): () -> Unit = addListener(listeners, listener)

    override fun <T> transaction(block: () -> T): T {
        if (batchDepth > 0) return block()
        batchDepth = 1
        try {
            return block()
        } finally {
            batchDepth = 0
            if (batchNotify) notifyChanged()
            batchNotify = false
        }
    }

    override fun notifyChanged() {
        listeners.toList().forEach { it() }
    }

    private fun signalChanged() {
        if (batchDepth > 0) batchNotify = true else notifyChanged()
    }

    private fun scoped(key: String): String = if (isOwnedKey(key)) ownerScopedKey(owner(), key) else key
}

/** 注册监听并返回取消函数；监听器在通知时复制，允许在回调里取消。 */
private fun addListener(listeners: MutableList<() -> Unit>, listener: () -> Unit): () -> Unit {
    listeners += listener
    return { listeners -= listener }
}
