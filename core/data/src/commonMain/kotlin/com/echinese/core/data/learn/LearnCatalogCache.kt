package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.content.PerfLog
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.learn.LearnCatalogCourse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

/*
 * 后端课程目录元数据（docs/sop/24 第 3.5 节）的缓存与单飞（PF-1 ③④）。
 *
 * - 显示路径只读本机（内存 → learn_catalog 的 content_blob）：所有格子都有缓存时课程列表立即返回，
 *   目录 / 单门课的 catalogCourse 哈希校验在后台做；没有缓存时才等网络。
 * - 每门课一把锁：同一门课的目录请求串行，不同课程互不排队；网络请求不持有全局锁。
 * - 同一实例里同一门课的目录校验只做一次（并发 5 次只发 1 次 catalogCourse）；版本变了更新缓存与内存，
 *   下一次读取拿到新值。
 * - 网络回来后在短暂的 state 锁里写回元数据（[record]），转换 / 建索引都在锁外。
 */

/** 选课表的一格：「级别/目的」→ 后端 courseId。 */
internal data class Slot(val level: Int, val purpose: String, val courseId: String)

/** 课程目录元数据。[republished]：同一 contentVersion 的内容 hash 变了（重发）；读文档时要跳过缓存。 */
internal data class CatalogMeta(val course: LearnCatalogCourse, val republished: Boolean = false)

internal class LearnCatalogCache(
    private val remote: LearnContentApi,
    private val store: LearnCatalogStore,
    private val scope: CoroutineScope?,
    private val perf: PerfLog,
) {
    /** 只保护内存表与簿记集合；目录网络、写库都不在这把锁里。 */
    private val state = Mutex()
    private val metas = mutableMapOf<String, CatalogMeta>()
    /** 同一门课的目录请求（没有缓存的前台读取 / 后台校验）串行；不同课程互不排队。 */
    private val courseLocks = mutableMapOf<String, Mutex>()
    private var catalog: List<LearnCatalogCourse>? = null
    private var catalogAttempted = false
    private var catalogRefreshStarted = false
    private val refreshedCourses = mutableSetOf<String>()
    private val refreshingCourses = mutableSetOf<String>()

    /**
     * 一门课的目录元数据（PF-1 ②③）：内存 → 本机缓存立即返回；[scope] 非空时哈希校验放到后台，
     * 网络回来后在短暂的锁里写回。没有本机缓存时才等网络。
     *
     * [awaitValidation] 只给仓库的后台校验用（带 knownVersion 的 course / lesson）：它本来就在
     * appScope 里跑，等这次哈希校验回来才能判断版本有没有变。前台读取（显示路径）永远传 false。
     *
     * 没有后台作用域（单测 / 桌面预览）时只能同步校验，否则版本变化在同一个实例里永远看不到。
     */
    internal suspend fun meta(courseId: String, awaitValidation: Boolean = false): CatalogMeta {
        state.withLock { metas[courseId] }?.let { cached ->
            if (awaitValidation) return fetchMeta(courseId, cached) ?: cached
            if (scope == null) fetchMeta(courseId, cached)?.let { return it }
            scheduleCourseRefresh(courseId, cached)
            return cached
        }

        val stored = store.read(courseId)?.let(::CatalogMeta)
        if (stored != null) {
            val meta = state.withLock { metas.getOrPut(courseId) { stored } }
            if (awaitValidation) return fetchMeta(courseId, meta) ?: meta
            if (scope == null) fetchMeta(courseId, meta)?.let { return it }
            scheduleCourseRefresh(courseId, meta)
            return meta
        }

        return fetchMeta(courseId, cached = null)
            ?: throw LearnContentException("no catalog entry for $courseId")
    }

    /** 只读本机（内存 / content_blob），不触发校验，也不问网络。 */
    internal suspend fun cachedMeta(courseId: String): CatalogMeta? {
        state.withLock { metas[courseId] }?.let { return it }
        val stored = store.read(courseId) ?: return null
        return state.withLock { metas.getOrPut(courseId) { CatalogMeta(stored) } }
    }

    /** 重发标记只能被消费一次：第一个拿到它的调用重拉课程包，后面的调用用新缓存。 */
    internal suspend fun consumeRepublish(meta: CatalogMeta): Boolean = state.withLock {
        val current = metas[meta.course.courseId]
        if (meta.republished || current?.republished == true) {
            if (current != null && current.republished) {
                metas[meta.course.courseId] = current.copy(republished = false)
            }
            true
        } else {
            false
        }
    }

    /** 写回目录元数据：state 锁只包住内存表的替换，写库在锁外。 */
    internal suspend fun record(course: LearnCatalogCourse): CatalogMeta {
        val stored = store.read(course.courseId)
        // 版本变了会落到新的缓存键；同版本但 hash 变了说明后端重发了内容，必须跳过缓存重拉。
        val republished = stored != null &&
            stored.contentVersion == course.contentVersion &&
            stored.contentHash != course.contentHash
        if (stored != course) store.put(course)
        return state.withLock {
            val current = metas[course.courseId]
            CatalogMeta(course, republished || current?.republished == true).also {
                metas[course.courseId] = it
            }
        }
    }

    /**
     * 网络取 / 校验一门课的目录元数据（每门课一把锁，不持有全局锁）。
     * 返回 null 表示「已校验过，这次不需要更新」或「网络失败且没有本机缓存」。
     */
    private suspend fun fetchMeta(courseId: String, cached: CatalogMeta?): CatalogMeta? {
        val lock = state.withLock { courseLocks.getOrPut(courseId) { Mutex() } }
        return lock.withLock {
            // 排队期间别的入口可能已经写回了更新的元数据，直接用。
            val current = state.withLock { metas[courseId] }
            if (current != null && (cached == null || current !== cached)) return@withLock current
            // 后台已经校验过：带缓存的调用不再重复请求，也不等它。
            if (cached != null && state.withLock { courseId in refreshedCourses }) return@withLock null

            val started = TimeSource.Monotonic.markNow()
            val fetched = try {
                remote.catalogCourse(courseId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            state.withLock { refreshedCourses += courseId }
            if (fetched == null) return@withLock cached
            perf.log("catalog $courseId network ${started.elapsedNow().inWholeMilliseconds}ms")
            record(fetched)
        }
    }

    /** 缓存命中后登记一次后台校验；同一个课程只登记一次，永远不挡前台读取。 */
    private suspend fun scheduleCourseRefresh(courseId: String, cached: CatalogMeta) {
        val background = scope ?: return
        val start = state.withLock {
            if (courseId in refreshedCourses || courseId in refreshingCourses) {
                false
            } else {
                refreshingCourses += courseId
                true
            }
        }
        if (!start) return

        background.launch {
            try {
                fetchMeta(courseId, cached)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 后台校验失败：保留本机缓存，不影响已显示的内容。
            } finally {
                state.withLock { refreshingCourses -= courseId }
            }
        }
    }

    /**
     * 课程列表：所有选课格子都有本机元数据时立即返回并后台刷新目录；
     * 没有完整缓存时才拉目录，失败时逐门退回本机缓存（再没有就抛给学习页错误态）。
     */
    internal suspend fun summaries(slots: List<Slot>): List<CourseSummary> {
        if (slots.isEmpty()) return emptyList()
        state.withLock { catalog }?.let { return summariesOf(it, slots, apply = false) }

        cachedSummaries(slots)?.let {
            scheduleCatalogRefresh()
            return it
        }

        val fetched = fetchCatalog()
        if (fetched != null) return summariesOf(fetched, slots, apply = true)

        val result = ArrayList<CourseSummary>(slots.size)
        for (slot in slots) {
            result += meta(slot.courseId).toSummary(slot) ?: continue
        }
        return result
    }

    private suspend fun cachedSummaries(slots: List<Slot>): List<CourseSummary>? {
        val result = ArrayList<CourseSummary>(slots.size)
        for (slot in slots) {
            val meta = cachedMeta(slot.courseId) ?: return null
            result += meta.toSummary(slot) ?: continue
        }
        return result
    }

    private suspend fun summariesOf(
        courses: List<LearnCatalogCourse>,
        slots: List<Slot>,
        apply: Boolean,
    ): List<CourseSummary> {
        val byId = courses.associateBy { it.courseId }
        val result = ArrayList<CourseSummary>(slots.size)
        for (slot in slots) {
            // 目录列表里没有的格子（课程被下架 / 还没发布）当作空格子，学习页显示「正在制作中」。
            val course = byId[slot.courseId] ?: continue
            val cached = cachedMeta(slot.courseId)
            val meta = if (apply || cached == null) record(course) else cached
            result += meta.toSummary(slot) ?: continue
        }
        return result
    }

    private suspend fun fetchCatalog(): List<LearnCatalogCourse>? = catalogLock.withLock {
        state.withLock { catalog }?.let { return@withLock it }
        if (catalogAttempted) return@withLock null
        catalogAttempted = true
        val started = TimeSource.Monotonic.markNow()
        val fetched = try {
            remote.catalog()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (fetched != null) {
            state.withLock { catalog = fetched }
            applyCatalog(fetched)
            perf.log("catalog list network ${started.elapsedNow().inWholeMilliseconds}ms")
        }
        fetched
    }

    private fun scheduleCatalogRefresh() {
        val background = scope ?: return
        background.launch {
            if (state.withLock { catalog != null || catalogRefreshStarted }) return@launch
            state.withLock { catalogRefreshStarted = true }
            refreshCatalog()
        }
    }

    private suspend fun refreshCatalog() = catalogLock.withLock {
        if (state.withLock { catalog != null }) return@withLock
        val started = TimeSource.Monotonic.markNow()
        val fetched = try {
            remote.catalog()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return@withLock
        }
        state.withLock { catalog = fetched }
        applyCatalog(fetched)
        perf.log("catalog list refresh ${started.elapsedNow().inWholeMilliseconds}ms")
    }

    private suspend fun applyCatalog(courses: List<LearnCatalogCourse>) {
        for (course in courses) {
            record(course)
            state.withLock { refreshedCourses += course.courseId }
        }
    }

    /** 目录列表刷新和单门课校验不共用锁：只有整表刷新需要合并。 */
    private val catalogLock = Mutex()
}

/** 目录元数据 → 学习页用的课程摘要；没有发布版本（还没内容）的格子跳过。 */
private fun CatalogMeta.toSummary(slot: Slot): CourseSummary? {
    val version = course.contentVersion?.let(::learnVersionInt) ?: return null
    return CourseSummary(
        id = course.courseId,
        level = slot.level,
        track = slot.purpose,
        title = courseTitle(),
        version = version,
    )
}

private fun CatalogMeta.courseTitle(): LocalizedText =
    course.title?.trim()?.takeIf { it.isNotEmpty() }?.let { LocalizedText.of(Langs.ZH to it) }
        ?: LocalizedText.Empty
