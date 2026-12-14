package com.echinese.core.data.content

import com.echinese.core.data.db.Content_blob
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.model.EJson
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer

/*
 * content_blob 的读写封装：协议 JSON 按 (kind, id, version) 存。
 * 读取时优先返回固定（pinned）的版本，否则返回最新版本；固定版本用于「正在学的课时不被新版本打断」。
 */

/** 缓存时间戳走注入的 Clock；默认实现只用于没有平台服务的单测/预览。 */
internal fun defaultCacheClock(): Clock = Clock { kotlin.time.Clock.System.now().toEpochMilliseconds() }

internal class ContentCache(
    private val db: EchineseDb,
    private val clock: Clock,
    private val io: CoroutineDispatcher = dataIoDispatcher(),
) {
    private val queries get() = db.contentBlobQueries

    suspend fun <T> read(kind: String, id: String, serializer: KSerializer<T>): T? = withContext(io) {
        val row = selectedRow(kind, id) ?: return@withContext null
        val value = runCatching { EJson.decodeFromString(serializer, row.json) }.getOrNull()
            ?: return@withContext null
        queries.touch(clock.nowMs(), id, row.version)
        value
    }

    suspend fun <T> put(
        kind: String,
        id: String,
        version: Int,
        value: T,
        serializer: KSerializer<T>,
        pinned: Boolean = false,
    ) = withContext(io) {
        val json = EJson.encodeToString(serializer, value)
        val keyVersion = version.toLong()
        val existing = queries.get(id, keyVersion).executeAsOneOrNull()
        // 同一版本已经固定时，刷新不能把固定状态覆盖掉。
        val pinnedFlag = when {
            existing != null && existing.pinned != 0L -> existing.pinned
            pinned -> 1L
            else -> 0L
        }
        queries.put(id, kind, keyVersion, json, json.hashCode().toString(), pinnedFlag, clock.nowMs())
        // 同一 id 的旧版本只保留固定中的那个，其余在写新版本时删掉，避免缓存无限增长。
        rows(kind, id)
            .filter { it.version != keyVersion && it.pinned == 0L }
            .forEach { queries.remove(it.id, it.version) }
    }

    /** 已缓存的最新版本（用于向 ContentApi 传 knownVersion；固定中的旧版本不算）。 */
    suspend fun latestVersion(kind: String, id: String): Int? = withContext(io) {
        rows(kind, id).maxOfOrNull { it.version }?.toInt()
    }

    /** 固定当前正在使用的版本；固定后即使缓存里已有新版本，读取仍返回被固定的旧版本。 */
    suspend fun setPinned(kind: String, id: String, pinned: Boolean) = withContext(io) {
        val rows = rows(kind, id)
        if (rows.isEmpty()) return@withContext
        if (!pinned) {
            rows.filter { it.pinned != 0L }.forEach { setRowPinned(it, 0L) }
            return@withContext
        }
        val target = rows.filter { it.pinned != 0L }.maxByOrNull { it.version }
            ?: rows.maxByOrNull { it.version }
            ?: return@withContext
        rows.filter { it.version != target.version && it.pinned != 0L }.forEach { setRowPinned(it, 0L) }
        setRowPinned(target, 1L)
    }

    private fun selectedRow(kind: String, id: String): Content_blob? {
        val rows = rows(kind, id)
        return rows.firstOrNull { it.pinned != 0L } ?: rows.firstOrNull()
    }

    private fun rows(kind: String, id: String): List<Content_blob> =
        queries.byKindAndId(kind, id).executeAsList()

    private fun setRowPinned(row: Content_blob, pinned: Long) {
        queries.put(row.id, row.kind, row.version, row.json, row.hash, pinned, clock.nowMs())
    }

    /** 清掉某类内容的全部版本（PF-2：新课程包下载后让旧转换产物失效）。 */
    suspend fun clear(kind: String) = withContext(io) {
        queries.versionsByKind(kind).executeAsList().forEach { queries.remove(it.id, it.version) }
    }
}

/** 网络失败一律当作「这次没拿到新内容」；协程取消要原样抛出。 */
internal suspend fun <T> fetchOrNull(block: suspend () -> T?): T? =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
