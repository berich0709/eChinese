package com.echinese.core.data.content

import com.echinese.core.data.dataIoDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/*
 * 一个按 version 缓存的资源（PF-1 ③）。
 *
 * - 有缓存（内存或 content_blob）时**立即返回缓存**，同时在 [scope]（壳传 appScope）里带 knownVersion
 *   后台校验；版本变了写回缓存并更新内存，下次读取 / 观察者拿到新值。没有缓存时才等网络。
 * - 前台缓存读取永远不碰「加载锁」：后台校验进行中时，第二次读同一个 id 也不会排队等它。
 * - 没有缓存时的并发读取按 id 单飞（[loads]）：5 个页面同时读同一门课只发一次网络。
 * - 网络失败且已有缓存时保留缓存；没有缓存时把异常抛给调用方（学习页错误态）。
 * - 每个 id 每个实例只后台校验一次，避免每次内存命中都打一次网络。
 * - [keyOf] 决定 content_blob 的 id：转换产物带转换器版本（[convertedCacheKey]），升级后旧键不命中。
 */
internal class VersionedCache<T>(
    private val kind: String,
    /** 日志里的资源名（outline / lesson / paper）。 */
    private val label: String,
    private val serializer: KSerializer<T>,
    private val cache: ContentCache?,
    private val memory: MutableStateFlow<Map<String, T>>,
    private val versionOf: (T) -> Int,
    private val keyOf: (String) -> String = { it },
    private val scope: CoroutineScope? = null,
    private val perf: PerfLog = NoopPerfLog,
    private val io: CoroutineDispatcher = dataIoDispatcher(),
) {
    /** 只保护下面的簿记集合；缓存读写、网络请求都不持这把锁。 */
    private val state = Mutex()

    /** 没有缓存时必须走网络的并发请求：同一个 id 共用一个结果。 */
    private val loads = mutableMapOf<String, CompletableDeferred<T>>()

    /** 后台校验去重：同一个 id 同时只校验一次，尝试过就不再重复。 */
    private val validating = mutableSetOf<String>()
    private val validated = mutableSetOf<String>()

    suspend fun get(id: String, fetch: suspend (knownVersion: Int?) -> SourcedContent<T>?): T {
        val started = TimeSource.Monotonic.markNow()

        // 1. 内存命中：直接返回，不等任何锁。
        memory.value[id]?.let { value ->
            perf.log("$label $id ${ContentSources.MEMORY} ${started.elapsedNow().inWholeMilliseconds}ms")
            scheduleValidation(id, value, fetch)
            return value
        }

        // 2. content_blob 命中：直接返回；网络校验在后台跑。
        val key = keyOf(id)
        cache?.let { withContext(io) { it.read(kind, key, serializer) } }?.let { cached ->
            memory.update { it + (id to cached) }
            perf.log("$label $id ${ContentSources.LOCAL} ${started.elapsedNow().inWholeMilliseconds}ms")
            scheduleValidation(id, cached, fetch)
            return cached
        }

        // 3. 没有任何缓存：才合并并发请求、等网络（与旧行为一致，失败时把异常交给调用方）。
        return loadFromNetwork(id, key, fetch, started)
    }

    private suspend fun loadFromNetwork(
        id: String,
        key: String,
        fetch: suspend (knownVersion: Int?) -> SourcedContent<T>?,
        started: TimeMark,
    ): T {
        val (pending, owner) = state.withLock {
            loads[id]?.let { it to false } ?: run {
                val deferred = CompletableDeferred<T>()
                loads[id] = deferred
                deferred to true
            }
        }
        if (!owner) return pending.await()

        try {
            // 排队期间别的请求可能已经写好了缓存（比如另一个入口先完成了加载）。
            memory.value[id]?.let { value ->
                pending.complete(value)
                perf.log("$label $id ${ContentSources.MEMORY} ${started.elapsedNow().inWholeMilliseconds}ms")
                return value
            }

            val fresh = fetch(null) ?: throw IllegalStateException("no content for $kind:$id")
            cache?.let { withContext(io) { it.put(kind, key, versionOf(fresh.value), fresh.value, serializer) } }
            memory.update { it + (id to fresh.value) }
            state.withLock { validated += id }
            pending.complete(fresh.value)
            perf.log("$label $id ${fresh.source} ${started.elapsedNow().inWholeMilliseconds}ms")
            return fresh.value
        } catch (e: CancellationException) {
            pending.completeExceptionally(e)
            throw e
        } catch (e: Exception) {
            pending.completeExceptionally(e)
            throw e
        } finally {
            state.withLock { loads.remove(id) }
        }
    }

    /**
     * 清掉这类内容的全部转换产物（内存 + content_blob）与校验状态（PF-2 ⑦）：
     * 新课程包下载成功后调用，下一次进入页面按新内容重新转换；当前页面已经拿到的对象不受影响。
     */
    suspend fun clear() {
        cache?.let { withContext(io) { it.clear(kind) } }
        state.withLock {
            memory.value = emptyMap()
            validated.clear()
            validating.clear()
        }
    }

    /** 缓存命中后登记一次后台校验；同一个 id 只登记一次，且永远不挡前台读取。 */
    private suspend fun scheduleValidation(
        id: String,
        cached: T,
        fetch: suspend (knownVersion: Int?) -> SourcedContent<T>?,
    ) {
        val background = scope ?: return
        val start = state.withLock {
            if (id in validated || id in validating) {
                false
            } else {
                validating += id
                true
            }
        }
        if (!start) return

        background.launch {
            val started = TimeSource.Monotonic.markNow()
            try {
                val fresh = fetch(versionOf(cached)) ?: return@launch
                // 校验期间前台可能已经拿到新内容；内存值变了就不再拿旧版本的结果覆盖。
                if (memory.value[id] != cached) return@launch
                cache?.let {
                    withContext(io) { it.put(kind, keyOf(id), versionOf(fresh.value), fresh.value, serializer) }
                }
                memory.update { it + (id to fresh.value) }
                perf.log("$label $id ${fresh.source} ${started.elapsedNow().inWholeMilliseconds}ms refresh")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 后台校验失败：保留缓存，不把异常抛给界面。
            } finally {
                state.withLock {
                    validating -= id
                    validated += id
                }
            }
        }
    }
}
