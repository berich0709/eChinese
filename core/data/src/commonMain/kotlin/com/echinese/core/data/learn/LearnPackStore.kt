package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.content.ContentCache
import com.echinese.core.data.content.ContentSources
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.content.PerfLog
import com.echinese.core.data.content.SourcedContent
import com.echinese.core.data.content.defaultCacheClock
import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonObject
import kotlin.time.TimeSource

/*
 * 课程包缓存（docs/sop/24 第 3.5 节，PF-2 ②）：
 * - 取数顺序：内存 → content_blob → 安装包 → 网络；
 * - 后端课程包按「packId@contentVersion」不可变，缓存键就是这两段，永久有效；
 * - 存 content_blob 的三个 kind（learn_manifest / learn_entry / learn_knowledge），
 *   进程内再存一份内存，避免同一节课重复读库；
 * - 缓存 / 安装包里的旧格式（v4 清单、v1 课程文档、v1 字词快照）一律视为不支持、丢弃后重新拉取：
 *   manifest 必须是 v5 课程包，entry 必须是课程文档 v2，knowledge 必须是 schemaVersion = 2；
 * - 课程没有 knowledge 制品（artifacts 里没有 role = knowledge）时不请求字词快照；
 * - 没网时读缓存 / 安装包；都没有时把异常交给上层（学习页错误态）。
 *
 * PF-1 ④：网络请求不由 LearnCourseContent 的全局锁串行化，内存表是 StateFlow（原子替换），
 * 不同课程 / 不同页面可以同时读包缓存，读表不阻塞网络。
 */

internal const val KIND_LEARN_MANIFEST = "learn_manifest"
internal const val KIND_LEARN_ENTRY = "learn_entry"
internal const val KIND_LEARN_KNOWLEDGE = "learn_knowledge"

internal class LearnPackStore(
    private val api: LearnContentApi,
    db: EchineseDb?,
    /** 安装包里的同一套课程（PF-2）；null = 不读安装包。 */
    private val bundle: BundledLearnContentApi? = null,
    private val perf: PerfLog = NoopPerfLog,
    clock: Clock = defaultCacheClock(),
    io: CoroutineDispatcher = dataIoDispatcher(),
) {
    private val cache = db?.let { ContentCache(it, clock, io) }
    private val manifests = MutableStateFlow<Map<String, JsonObject>>(emptyMap())
    private val entries = MutableStateFlow<Map<String, JsonObject>>(emptyMap())
    private val knowledge = MutableStateFlow<Map<String, JsonObject?>>(emptyMap())

    /** 包清单；[force] = true 时跳过缓存与安装包重新拉（同一版本内容 hash 变了的重发场景）。 */
    suspend fun manifest(packId: String, contentVersion: String, force: Boolean = false): JsonObject {
        val key = key(packId, contentVersion)
        val started = TimeSource.Monotonic.markNow()
        if (!force) manifests.value[key]?.let { return it }
        // P0-6：重发（同版本 hash 变了）时先让实现里的清单缓存失效再取，否则 entry 仍按旧清单 hash 校验。
        if (force) api.invalidateManifestCache(packId, contentVersion)
        val cached = if (force) {
            null
        } else {
            cache?.read(KIND_LEARN_MANIFEST, learnPackCacheId(KIND_LEARN_MANIFEST, packId, contentVersion), JsonObject.serializer())
                ?.takeIf { it.supportsLearnClient() }
        }
        val bundled = if (!force && cached == null) {
            bundle?.manifestOrNull(packId, contentVersion)?.takeIf { it.supportsLearnClient() }
        } else {
            null
        }
        val value = cached ?: bundled ?: api.manifest(packId, contentVersion).also {
            if (!it.supportsLearnClient()) {
                throw LearnContentException("unsupported pack schema for $packId@$contentVersion")
            }
            cache?.put(
                KIND_LEARN_MANIFEST,
                learnPackCacheId(KIND_LEARN_MANIFEST, packId, contentVersion),
                versionOf(contentVersion),
                it,
                JsonObject.serializer(),
            )
        }
        manifests.update { it + (key to value) }
        perf.log("manifest $key ${source(cached, bundled)} ${started.elapsedNow().inWholeMilliseconds}ms")
        return value
    }

    /** 整门课课程文档；HTTP 实现已经校验 sha256 = manifest.artifacts[role=entry].hash。 */
    suspend fun entry(packId: String, contentVersion: String, force: Boolean = false): JsonObject =
        entrySourced(packId, contentVersion, force).value

    /** 整门课课程文档 + 本次实际来源（内存 / 本机缓存 / 安装包 / 网络），仓库层 outline / lesson 日志用。 */
    suspend fun entrySourced(
        packId: String,
        contentVersion: String,
        force: Boolean = false,
    ): SourcedContent<JsonObject> {
        val key = key(packId, contentVersion)
        val started = TimeSource.Monotonic.markNow()
        if (!force) entries.value[key]?.let { return SourcedContent(it, ContentSources.MEMORY) }
        val cached = if (force) {
            null
        } else {
            cache?.read(KIND_LEARN_ENTRY, learnPackCacheId(KIND_LEARN_ENTRY, packId, contentVersion), JsonObject.serializer())
                ?.takeIf { it.supportsLearnClientDocument() }
        }
        val bundled = if (!force && cached == null) {
            bundle?.entryOrNull(packId, contentVersion)?.takeIf { it.supportsLearnClientDocument() }
        } else {
            null
        }
        val value = cached ?: bundled ?: api.entry(packId, contentVersion).also {
            cache?.put(
                KIND_LEARN_ENTRY,
                learnPackCacheId(KIND_LEARN_ENTRY, packId, contentVersion),
                versionOf(contentVersion),
                it,
                JsonObject.serializer(),
            )
        }
        entries.update { it + (key to value) }
        perf.log("entry $key ${source(cached, bundled)} ${started.elapsedNow().inWholeMilliseconds}ms")
        return SourcedContent(value, source(cached, bundled))
    }

    /** 包清单（仅读内存 / SQLite / 安装包，零网络等待）。 */
    suspend fun cachedManifest(packId: String, contentVersion: String): JsonObject? {
        val key = key(packId, contentVersion)
        manifests.value[key]?.let { return it }
        val local = cache?.read(KIND_LEARN_MANIFEST, learnPackCacheId(KIND_LEARN_MANIFEST, packId, contentVersion), JsonObject.serializer())
            ?.takeIf { it.supportsLearnClient() }
            ?: bundle?.manifestOrNull(packId, contentVersion)?.takeIf { it.supportsLearnClient() }
            ?: return null
        manifests.update { it + (key to local) }
        return local
    }

    /** 字词快照；课程没有引用字词时返回 null（404 / 安装包里没有），缓存里用空对象标记「已知没有」。 */
    suspend fun knowledge(
        packId: String,
        contentVersion: String,
        force: Boolean = false,
        localOnly: Boolean = false,
    ): JsonObject? {
        val key = key(packId, contentVersion)
        val started = TimeSource.Monotonic.markNow()
        val known = knowledge.value
        if (!force && known.containsKey(key)) return known[key]
        // 有没有字词快照看 manifest.artifacts 有没有 role = knowledge；没有就不请求 /knowledge。
        val manifest = if (localOnly) {
            cachedManifest(packId, contentVersion) ?: return null
        } else {
            manifests.value[key] ?: manifest(packId, contentVersion, force)
        }
        if (!manifest.hasLearnArtifact(LEARN_ARTIFACT_KNOWLEDGE)) {
            knowledge.update { it + (key to null) }
            cache?.put(
                KIND_LEARN_KNOWLEDGE,
                learnPackCacheId(KIND_LEARN_KNOWLEDGE, packId, contentVersion),
                versionOf(contentVersion),
                JsonObject(emptyMap()),
                JsonObject.serializer(),
            )
            perf.log("knowledge $key none ${started.elapsedNow().inWholeMilliseconds}ms")
            return null
        }
        val cached = if (force) {
            null
        } else {
            cache?.read(KIND_LEARN_KNOWLEDGE, learnPackCacheId(KIND_LEARN_KNOWLEDGE, packId, contentVersion), JsonObject.serializer())
                ?.takeIf { it.supportsLearnClientKnowledge() }
        }
        if (cached != null) {
            val value = cached.takeUnless { it.isEmpty() }
            knowledge.update { it + (key to value) }
            perf.log("knowledge $key local ${started.elapsedNow().inWholeMilliseconds}ms")
            return value
        }
        val bundled = if (!force) {
            bundle?.knowledgeOrNull(packId, contentVersion)?.takeIf { it.supportsLearnClientKnowledge() }
        } else {
            null
        }
        if (bundled != null) {
            knowledge.update { it + (key to bundled) }
            perf.log("knowledge $key bundle ${started.elapsedNow().inWholeMilliseconds}ms")
            return bundled
        }
        if (localOnly) return null
        val fresh = api.knowledge(packId, contentVersion)
        cache?.put(
            KIND_LEARN_KNOWLEDGE,
            learnPackCacheId(KIND_LEARN_KNOWLEDGE, packId, contentVersion),
            versionOf(contentVersion),
            fresh ?: JsonObject(emptyMap()),
            JsonObject.serializer(),
        )
        knowledge.update { it + (key to fresh) }
        perf.log("knowledge $key network ${started.elapsedNow().inWholeMilliseconds}ms")
        return fresh
    }

    /** 后台下载完并校验过的包写进内存 + content_blob（PF-2 ②）；下次读取直接命中。 */
    internal suspend fun storeManifest(packId: String, contentVersion: String, value: JsonObject) {
        manifests.update { it + (key(packId, contentVersion) to value) }
        cache?.put(
            KIND_LEARN_MANIFEST,
            learnPackCacheId(KIND_LEARN_MANIFEST, packId, contentVersion),
            versionOf(contentVersion),
            value,
            JsonObject.serializer(),
        )
    }

    internal suspend fun storeEntry(packId: String, contentVersion: String, value: JsonObject) {
        entries.update { it + (key(packId, contentVersion) to value) }
        cache?.put(
            KIND_LEARN_ENTRY,
            learnPackCacheId(KIND_LEARN_ENTRY, packId, contentVersion),
            versionOf(contentVersion),
            value,
            JsonObject.serializer(),
        )
    }

    internal suspend fun storeKnowledge(packId: String, contentVersion: String, value: JsonObject?) {
        knowledge.update { it + (key(packId, contentVersion) to value) }
        cache?.put(
            KIND_LEARN_KNOWLEDGE,
            learnPackCacheId(KIND_LEARN_KNOWLEDGE, packId, contentVersion),
            versionOf(contentVersion),
            value ?: JsonObject(emptyMap()),
            JsonObject.serializer(),
        )
    }

    private fun source(cached: JsonObject?, bundled: JsonObject?): String = when {
        cached != null -> ContentSources.LOCAL
        bundled != null -> ContentSources.BUNDLE
        else -> ContentSources.NETWORK
    }

    private fun key(packId: String, contentVersion: String): String = "$packId@$contentVersion"

    private fun versionOf(contentVersion: String): Int = learnVersionInt(contentVersion)
}

/**
 * content_blob 的主键是 (id, version)：同一个课程包的三种产物必须用不同 id，否则互相覆盖。
 * 同一 packId 的旧 contentVersion 由启动淘汰（ContentCacheMaintenance）清掉。
 */
internal fun learnPackCacheId(kind: String, packId: String, contentVersion: String): String =
    "$kind:$packId@$contentVersion"

/** 从课程包缓存 id 还原 (packId, contentVersion)；不是这个格式（旧缓存）返回 null。 */
internal fun parseLearnPackCacheId(kind: String, id: String): Pair<String, String>? {
    val prefix = "$kind:"
    if (!id.startsWith(prefix)) return null
    val rest = id.removePrefix(prefix)
    val at = rest.lastIndexOf('@')
    if (at <= 0 || at == rest.length - 1) return null
    return rest.substring(0, at) to rest.substring(at + 1)
}
