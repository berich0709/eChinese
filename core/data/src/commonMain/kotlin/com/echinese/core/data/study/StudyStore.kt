package com.echinese.core.data.study

import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext

/**
 * 学习记录的本机存储（契约 repos）。
 *
 * - 作答写 attempt 表（只增不改，synced = 0 表示待上传）；
 * - 小数据（目标、已熟悉、收藏、每课进度）以 JSON 存 kv 表。
 *
 * 抽成接口是为了单测与没有数据库的预览使用 [MemoryStudyStore]；SQLDelight 的驱动由壳传入。
 */
interface StudyStore {
    /** 写入一条作答；相同 id 重复写入被忽略（服务端按 id 幂等）。 */
    fun put(attempt: Attempt)
    /** 全部作答，按发生时间升序。 */
    fun all(): List<Attempt>
    /** [atMs] 之后（含）的作答，按发生时间升序。 */
    fun since(atMs: Long): List<Attempt>
    /** 待上传作答，按发生时间升序，最多 [limit] 条。 */
    fun pending(limit: Int): List<Attempt>
    /** 标记已上传（幂等）。 */
    fun markSynced(ids: List<String>)
    /** 读小数据；没有时返回 null。 */
    fun get(key: String): String?
    /** 写小数据（覆盖）。 */
    fun put(key: String, value: String)
    /**
     * 清空本机学习记录：attempt 表 + 全部 `study.*` / `score:*` kv。
     * 设置、会话、断点等其它 kv 不属于学习记录，保留。
     */
    fun clear()
    /**
     * 监听学习数据被写入（同进程内跨仓库实例，例如演示数据工具直接写 store）。
     * 返回取消监听的函数；实现不支持时返回空操作，此时只影响同一仓库实例内的流。
     * `score:<日期>` 快照只被 scoreHistory 读取，没有 Flow 依赖它，写入时不通知。
     */
    fun observe(listener: () -> Unit): () -> Unit = { }
}

/** [StudyStore] 的数据库实现：attempt 表 + kv 表。 */
class DbStudyStore(private val db: EchineseDb) : StudyStore {

    private val listeners = mutableListOf<() -> Unit>()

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
        )
        notifyChanged()
    }

    override fun all(): List<Attempt> = db.attemptQueries.all().executeAsList().mapNotNull { row ->
        decode(row.json, row.id, row.atMs, row.itemId, row.pointIds, row.source, row.correct)
    }

    override fun since(atMs: Long): List<Attempt> = db.attemptQueries.since(atMs).executeAsList().mapNotNull { row ->
        decode(row.json, row.id, row.atMs, row.itemId, row.pointIds, row.source, row.correct)
    }

    override fun pending(limit: Int): List<Attempt> =
        db.attemptQueries.pending(limit.toLong()).executeAsList().mapNotNull { row ->
            decode(row.json, row.id, row.atMs, row.itemId, row.pointIds, row.source, row.correct)
        }

    override fun markSynced(ids: List<String>) {
        if (ids.isNotEmpty()) db.attemptQueries.markSynced(ids)
    }

    override fun get(key: String): String? = db.kvQueries.get(key).executeAsOneOrNull()

    override fun put(key: String, value: String) {
        db.kvQueries.put(key, value)
        // score:<日期> 快照只被 scoreHistory 读取，没有 Flow 依赖它；通知反而会让
        // 「重算并覆盖当天快照」与监听回流互相触发，所以快照写入不通知。
        if (!key.startsWith(SCORE_KEY_PREFIX)) notifyChanged()
    }

    override fun clear() {
        db.transaction {
            db.attemptQueries.deleteAll()
            db.kvQueries.all().executeAsList()
                .filter { isStudyKey(it.key) }
                .forEach { db.kvQueries.remove(it.key) }
        }
        notifyChanged()
    }

    override fun observe(listener: () -> Unit): () -> Unit = addListener(listeners, listener)

    private fun notifyChanged() {
        listeners.toList().forEach { it() }
    }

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
 * （按 id 幂等、按时间升序、待上传队列）。
 */
class MemoryStudyStore(initialAttempts: List<Attempt> = emptyList()) : StudyStore {

    private class Entry(val attempt: Attempt, var synced: Boolean = false)

    private val attempts = LinkedHashMap<String, Entry>()
    private val values = mutableMapOf<String, String>()
    private val listeners = mutableListOf<() -> Unit>()

    init {
        initialAttempts.forEach { attempts[it.id] = Entry(it) }
    }

    override fun put(attempt: Attempt) {
        if (attempt.id !in attempts) {
            attempts[attempt.id] = Entry(attempt)
            notifyChanged()
        }
    }

    override fun all(): List<Attempt> = attempts.values.sortedBy { it.attempt.atMs }.map { it.attempt }

    override fun since(atMs: Long): List<Attempt> = all().filter { it.atMs >= atMs }

    override fun pending(limit: Int): List<Attempt> =
        attempts.values.filter { !it.synced }.sortedBy { it.attempt.atMs }.take(limit).map { it.attempt }

    override fun markSynced(ids: List<String>) {
        if (ids.isEmpty()) return
        val targets = ids.toSet()
        attempts.values.forEach { if (it.attempt.id in targets) it.synced = true }
    }

    override fun get(key: String): String? = values[key]

    override fun put(key: String, value: String) {
        values[key] = value
        if (!key.startsWith(SCORE_KEY_PREFIX)) notifyChanged()
    }

    override fun clear() {
        attempts.clear()
        values.keys.filter { isStudyKey(it) }.forEach { values.remove(it) }
        notifyChanged()
    }

    override fun observe(listener: () -> Unit): () -> Unit = addListener(listeners, listener)

    private fun notifyChanged() {
        listeners.toList().forEach { it() }
    }
}

/** 注册监听并返回取消函数；监听器在通知时复制，允许在回调里取消。 */
private fun addListener(listeners: MutableList<() -> Unit>, listener: () -> Unit): () -> Unit {
    listeners += listener
    return { listeners -= listener }
}
