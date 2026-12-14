package com.echinese.core.data.content

import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.learn.KIND_LEARN_CATALOG
import com.echinese.core.data.learn.KIND_LEARN_ENTRY
import com.echinese.core.data.learn.KIND_LEARN_KNOWLEDGE
import com.echinese.core.data.learn.KIND_LEARN_MANIFEST
import com.echinese.core.data.learn.parseLearnPackCacheId
import com.echinese.core.model.EJson
import com.echinese.core.model.learn.LearnCatalogCourse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * P1-12：启动后的后台内容缓存维护。
 *
 * - 课程包缓存 id 带 contentVersion；同一 packId 只保留当前目录版本与正在使用（pinned）的版本，
 *   其余旧版本删除（App 升级后旧包不再永久累积）；
 * - content_blob 超过上限（行数或 JSON 总字节）时按 lastAccess 从最旧淘汰未固定内容。
 *
 * 课程目录元数据（learn_catalog）很小，不参与容量淘汰，避免淘汰后丢失「当前目录版本」，
 * 导致下一次启动把课程包缓存误判为旧版本删掉。
 */
class ContentCacheMaintenance(
    private val db: EchineseDb,
    private val io: CoroutineDispatcher = dataIoDispatcher(),
    private val maxRows: Long = 2_000L,
    private val maxBytes: Long = 50L * 1024 * 1024,
) {
    private val queries get() = db.contentBlobQueries

    /** 后台执行；失败只影响这一次维护，不影响启动（下一次启动再试）。 */
    suspend fun prune() {
        try {
            withContext(io) {
                pruneLearnPackVersions()
                pruneByLimits()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 维护失败不影响使用；缓存下次启动再清理。
        }
    }

    private fun pruneLearnPackVersions() {
        val current = currentPackVersions()
        for (kind in LEARN_PACK_KINDS) {
            queries.versionsByKind(kind).executeAsList().forEach { row ->
                if (row.pinned != 0L) return@forEach
                val (packId, contentVersion) = parseLearnPackCacheId(kind, row.id) ?: return@forEach
                if (contentVersion !in current[packId].orEmpty()) {
                    queries.remove(row.id, row.version)
                }
            }
        }
    }

    /** packId → 当前目录里的 contentVersion 集合。 */
    private fun currentPackVersions(): Map<String, Set<String>> {
        val current = mutableMapOf<String, MutableSet<String>>()
        queries.byKind(KIND_LEARN_CATALOG).executeAsList().forEach { row ->
            val course = runCatching { EJson.decodeFromString(LearnCatalogCourse.serializer(), row.json) }
                .getOrNull() ?: return@forEach
            val version = course.contentVersion?.takeIf { it.isNotBlank() } ?: return@forEach
            current.getOrPut(course.packId) { mutableSetOf() } += version
        }
        return current
    }

    private fun pruneByLimits() {
        while (true) {
            var rows = queries.evictableCount(KIND_LEARN_CATALOG).executeAsOne()
            var bytes = queries.evictableBytes(KIND_LEARN_CATALOG).executeAsOne()
            if (rows <= maxRows && bytes <= maxBytes) return
            val candidates = queries.oldestUnpinnedLight(KIND_LEARN_CATALOG, BATCH).executeAsList()
            if (candidates.isEmpty()) return
            for (candidate in candidates) {
                if (rows <= maxRows && bytes <= maxBytes) break
                queries.remove(candidate.id, candidate.version)
                rows -= 1
                bytes -= candidate.bytes
            }
        }
    }

    private companion object {
        val LEARN_PACK_KINDS = listOf(KIND_LEARN_MANIFEST, KIND_LEARN_ENTRY, KIND_LEARN_KNOWLEDGE)
        const val BATCH = 100L
    }
}
