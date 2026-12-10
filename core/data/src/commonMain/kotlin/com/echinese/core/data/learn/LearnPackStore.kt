package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.content.ContentCache
import com.echinese.core.data.content.defaultCacheClock
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject

/*
 * 课程包缓存（docs/sop/24 第 3.5 节）：
 * - 后端课程包按「packId@contentVersion」不可变，缓存键就是这两段，永久有效；
 * - 存 content_blob 的三个新 kind（learn_manifest / learn_entry / learn_knowledge），
 *   进程内再存一份内存，避免同一节课重复读库；
 * - 没网时读缓存；没有缓存时把异常交给上层（学习页错误态）。
 *
 * PF-1 ④：网络请求不再由 LearnCourseContent 的全局锁串行化，内存表改成 StateFlow（原子替换），
 * 不同课程 / 不同页面可以同时读包缓存，读表不阻塞网络。
 */

internal const val KIND_LEARN_MANIFEST = "learn_manifest"
internal const val KIND_LEARN_ENTRY = "learn_entry"
internal const val KIND_LEARN_KNOWLEDGE = "learn_knowledge"

internal class LearnPackStore(
    private val api: LearnContentApi,
    db: EchineseDb?,
    clock: Clock = defaultCacheClock(),
) {
    private val cache = db?.let { ContentCache(it, clock) }
    private val manifests = MutableStateFlow<Map<String, JsonObject>>(emptyMap())
    private val entries = MutableStateFlow<Map<String, JsonObject>>(emptyMap())
    private val knowledge = MutableStateFlow<Map<String, JsonObject?>>(emptyMap())

    /** 包清单；[force] = true 时跳过缓存重新拉（同一版本内容 hash 变了的重发场景）。 */
    suspend fun manifest(packId: String, contentVersion: String, force: Boolean = false): JsonObject {
        val key = key(packId, contentVersion)
        if (!force) manifests.value[key]?.let { return it }
        val cached = if (force) {
            null
        } else {
            cache?.read(KIND_LEARN_MANIFEST, cacheId(KIND_LEARN_MANIFEST, packId, contentVersion), JsonObject.serializer())
        }
        val value = cached ?: api.manifest(packId, contentVersion).also {
            cache?.put(
                KIND_LEARN_MANIFEST,
                cacheId(KIND_LEARN_MANIFEST, packId, contentVersion),
                versionOf(contentVersion),
                it,
                JsonObject.serializer(),
            )
        }
        manifests.update { it + (key to value) }
        return value
    }

    /** 整门课课程文档；HTTP 实现已经校验 sha256 = manifest.entryHash。 */
    suspend fun entry(packId: String, contentVersion: String, force: Boolean = false): JsonObject {
        val key = key(packId, contentVersion)
        if (!force) entries.value[key]?.let { return it }
        val cached = if (force) {
            null
        } else {
            cache?.read(KIND_LEARN_ENTRY, cacheId(KIND_LEARN_ENTRY, packId, contentVersion), JsonObject.serializer())
        }
        val value = cached ?: api.entry(packId, contentVersion).also {
            cache?.put(
                KIND_LEARN_ENTRY,
                cacheId(KIND_LEARN_ENTRY, packId, contentVersion),
                versionOf(contentVersion),
                it,
                JsonObject.serializer(),
            )
        }
        entries.update { it + (key to value) }
        return value
    }

    /** 字词快照；课程没有引用字词时返回 null（404），缓存里用空对象标记「已知没有」。 */
    suspend fun knowledge(packId: String, contentVersion: String, force: Boolean = false): JsonObject? {
        val key = key(packId, contentVersion)
        val known = knowledge.value
        if (!force && known.containsKey(key)) return known[key]
        val cached = if (force) {
            null
        } else {
            cache?.read(KIND_LEARN_KNOWLEDGE, cacheId(KIND_LEARN_KNOWLEDGE, packId, contentVersion), JsonObject.serializer())
        }
        if (cached != null) {
            val value = cached.takeUnless { it.isEmpty() }
            knowledge.update { it + (key to value) }
            return value
        }
        val fresh = api.knowledge(packId, contentVersion)
        cache?.put(
            KIND_LEARN_KNOWLEDGE,
            cacheId(KIND_LEARN_KNOWLEDGE, packId, contentVersion),
            versionOf(contentVersion),
            fresh ?: JsonObject(emptyMap()),
            JsonObject.serializer(),
        )
        knowledge.update { it + (key to fresh) }
        return fresh
    }

    private fun key(packId: String, contentVersion: String): String = "$packId@$contentVersion"

    /** content_blob 的主键是 (id, version)：同一个课程包的三种产物必须用不同 id，否则互相覆盖。 */
    private fun cacheId(kind: String, packId: String, contentVersion: String): String =
        "$kind:$packId@$contentVersion"

    private fun versionOf(contentVersion: String): Int = learnVersionInt(contentVersion)
}
