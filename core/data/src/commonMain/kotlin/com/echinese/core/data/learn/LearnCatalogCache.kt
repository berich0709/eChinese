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
 * 后端课程目录元数据（docs/sop/24 第 3.5 节，PF-1 ③④ / PF-2 ②）的缓存与单飞。
 *
 * - 显示路径只读本机（内存 → content_blob → 安装包）：所有格子都有缓存 / 安装包内容时课程列表立即返回，
 *   目录 / 单门课的 catalogCourse 哈希校验在后台做；没有本机内容时才等网络。
 * - 安装包里的版本比 content_blob 新时用安装包（App 升级带来新课）；比缓存旧时用缓存。
 * - 每门课一把锁：同一门课的目录请求串行，不同课程互不排队；网络请求不持有全局锁。
 * - 后台目录校验发现 contentHash 变了：先由 [onUpdate] 下载并校验新包，成功后才写回目录元数据；
 *   失败（哈希 / 解析 / 结构版本）保留旧版本，下次检查再试。
 * - 新版本不会替换页面已经拿到的 CourseOutline / CourseLesson；壳在下载成功后清掉转换缓存，
 *   下一次进入页面才按新内容重新转换（docs/sop/25 第 2.3 节）。
 */

/** 课程列表的来源；安装包的条目要落本机，网络的条目要等 onUpdate 校验通过才落。 */
private enum class CatalogSource { Bundle, Network }
internal class LearnCatalogCache(
    private val remote: LearnContentApi,
    private val store: LearnCatalogStore,
    private val scope: CoroutineScope?,
    private val perf: PerfLog,
    /** 安装包里的同一套课程（PF-2）；null = 不读安装包。 */
    private val bundle: BundledLearnContentApi? = null,
    /** 后台发现新版本时先下载 / 校验包，返回 true 才切换目录版本。 */
    private val onUpdate: (suspend (LearnCatalogCourse) -> Boolean)? = null,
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
     * 一门课的目录元数据（PF-1 ②③）：内存 → content_blob → 安装包立即返回；[scope] 非空时哈希校验放到后台，
     * 网络回来后在短暂的锁里写回。没有本机内容时才等网络。
     *
     * [awaitValidation] 只给仓库的后台校验用（带 knownVersion 的 course / lesson）：它本来就在
     * appScope 里跑，等这次哈希校验回来才能判断版本有没有变。前台读取（显示路径）永远传 false。
     *
     * 没有后台作用域（单测 / 桌面预览）时只能同步校验，否则版本变化在同一个实例里永远看不到；
     * 安装包内容本身就是本机内容，没有作用域时直接返回，不额外等网络。
     */
    internal suspend fun meta(courseId: String, awaitValidation: Boolean = false): CatalogMeta {
        state.withLock { metas[courseId] }?.let { cached ->
            if (awaitValidation) return fetchMeta(courseId, cached) ?: cached
            if (scope == null) fetchMeta(courseId, cached)?.let { return it }
            scheduleCourseRefresh(courseId, cached)
            return cached
        }

        val local = localMeta(courseId)
        if (local != null) {
            val meta = state.withLock { metas.getOrPut(courseId) { local } }
            if (awaitValidation) return fetchMeta(courseId, meta) ?: meta
            if (scope == null) return meta
            scheduleCourseRefresh(courseId, meta)
            return meta
        }

        return fetchMeta(courseId, cached = null)
            ?: throw LearnContentException("no catalog entry for $courseId")
    }

    /** 只读本机（内存 → content_blob → 安装包），不触发校验，也不问网络。 */
    internal suspend fun cachedMeta(courseId: String): CatalogMeta? {
        state.withLock { metas[courseId] }?.let { return it }
        val stored = store.read(courseId)?.let(::CatalogMeta)
        val bundled = bundleMeta(courseId)
        if (bundled == null) return stored?.let { state.withLock { metas.getOrPut(courseId) { it } } }
        if (stored != null && !isNewer(bundled.course, stored.course)) {
            return state.withLock { metas.getOrPut(courseId) { stored } }
        }
        // 安装包带来的课比本机缓存新（App 升级）：采用安装包的元数据，并写回本机。
        return adoptLocal(bundled.course)
    }

    /** 重发标记是否还在（只读）：新包下载、校验并写入缓存成功之前不消费（P0-6）。 */
    internal suspend fun republishPending(meta: CatalogMeta): Boolean = state.withLock {
        meta.republished || metas[meta.course.courseId]?.republished == true
    }

    /** 重发包已下载并写入缓存：清掉标记；下载失败时不调用，下一次读取或下一轮目录刷新再试。 */
    internal suspend fun consumeRepublish(courseId: String) {
        state.withLock {
            val current = metas[courseId] ?: return@withLock
            if (current.republished) metas[courseId] = current.copy(republished = false)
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
     * 冷启动 / 回前台 ≥30 分钟 / 登录后由壳调用（PF-2 ⑦）：拉一次目录，只处理选课表里的课；
     * 有变化的课先下载并校验新包，成功才切换。返回 true 表示至少一门课切到了新版本，
     * 壳据此清掉旧的转换缓存（下一次进入页面显示新内容，当前页面不跳变）。
     */
    internal suspend fun check(slots: List<Slot>): Boolean {
        if (slots.isEmpty()) return false
        return refreshCatalog(slots, force = true)
    }

    /**
     * 课程列表：所有选课格子都有本机内容时立即返回并后台刷新目录；
     * 没有完整本机内容时才拉目录，失败时逐门退回本机缓存（再没有就抛给学习页错误态）。
     */
    internal suspend fun summaries(slots: List<Slot>): List<CourseSummary> {
        if (slots.isEmpty()) return emptyList()
        state.withLock { catalog }?.let { return summariesOf(it, slots, CatalogSource.Network) }

        cachedSummaries(slots)?.let {
            scheduleCatalogRefresh(slots)
            return it
        }

        val started = TimeSource.Monotonic.markNow()
        val bundled = bundle?.catalog()
        if (!bundled.isNullOrEmpty() && slots.all { slot -> bundled.any { it.courseId == slot.courseId } }) {
            // 安装包覆盖所有格子：立即返回；后台再问网络（发版后才上线的新课不在包里，
            // 有格子缺课时不能只返回包里的那几门，要等一次目录把缺的格子也拿到）。
            val result = summariesOf(bundled, slots, CatalogSource.Bundle)
            perf.log("catalog list bundle ${started.elapsedNow().inWholeMilliseconds}ms")
            scheduleCatalogRefresh(slots)
            return result
        }

        val fetched = fetchCatalog()
        if (fetched != null) return summariesOf(fetched, slots, CatalogSource.Network)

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
        source: CatalogSource,
    ): List<CourseSummary> {
        val byId = courses.associateBy { it.courseId }
        val result = ArrayList<CourseSummary>(slots.size)
        for (slot in slots) {
            // 目录列表里没有的格子（课程被下架 / 还没发布）当作空格子，学习页显示「正在制作中」。
            val course = byId[slot.courseId] ?: continue
            val cached = cachedMeta(slot.courseId)
            val meta = when {
                cached == null && source == CatalogSource.Bundle -> adoptLocal(course)
                cached == null -> record(course)
                source == CatalogSource.Bundle && isNewer(course, cached.course) -> adoptLocal(course)
                else -> cached
            }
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
            // 显示路径只记元数据，不在前台下载 / 校验新包：已有本机内容的格子继续用旧版本，
            // 后台的 checkForUpdates / 单课哈希校验发现变化后再切换（docs/sop/25 第 2.2 节）。
            state.withLock { catalog = fetched }
            perf.log("catalog list network ${started.elapsedNow().inWholeMilliseconds}ms")
        }
        fetched
    }

    private fun scheduleCatalogRefresh(slots: List<Slot>) {
        val background = scope ?: return
        background.launch {
            try {
                refreshCatalog(slots)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 后台目录校验失败：保留当前内容。
            }
        }
    }

    private suspend fun refreshCatalog(slots: List<Slot>, force: Boolean = false): Boolean = catalogLock.withLock {
        if (!force) {
            if (state.withLock { catalog != null || catalogRefreshStarted }) return@withLock false
        }
        state.withLock { catalogRefreshStarted = true }
        val started = TimeSource.Monotonic.markNow()
        val fetched = try {
            remote.catalog()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return@withLock false
        }
        state.withLock { catalog = fetched }
        val updated = applyCatalog(fetched, slots)
        perf.log("catalog list refresh ${started.elapsedNow().inWholeMilliseconds}ms")
        updated
    }

    /** 只处理选课表里的课：不为了目录里其它课下载 / 转换内容（PF-2 ③）。 */
    private suspend fun applyCatalog(courses: List<LearnCatalogCourse>, slots: List<Slot>): Boolean {
        val byId = courses.associateBy { it.courseId }
        var updated = false
        for (id in slots.map { it.courseId }.distinct()) {
            val course = byId[id] ?: continue
            if (applyCourse(course)) updated = true
        }
        return updated
    }

    /** 网络目录里的一门课：没有本机内容时只记元数据；有变化时先下载 / 校验新包，成功才切换。 */
    private suspend fun applyCourse(course: LearnCatalogCourse): Boolean {
        val current = cachedMeta(course.courseId)
        if (current == null) {
            record(course)
            state.withLock { refreshedCourses += course.courseId }
            return true
        }
        if (!isChanged(current.course, course)) {
            state.withLock { refreshedCourses += course.courseId }
            return false
        }
        if (!runUpdate(course)) return false
        record(course)
        state.withLock { refreshedCourses += course.courseId }
        return true
    }

    /**
     * 网络取 / 校验一门课的目录元数据（每门课一把锁，不持有全局锁）。
     * 返回 null 表示「已校验过，这次不需要更新」或「网络失败且没有本机缓存」。
     */
    private suspend fun fetchMeta(courseId: String, cached: CatalogMeta?, force: Boolean = false): CatalogMeta? {
        val lock = state.withLock { courseLocks.getOrPut(courseId) { Mutex() } }
        return lock.withLock {
            // 排队期间别的入口可能已经写回了更新的元数据，直接用。
            val current = state.withLock { metas[courseId] }
            if (current != null && (cached == null || current !== cached)) return@withLock current
            // 后台已经校验过：带缓存的调用不再重复请求，也不等它。
            if (!force && cached != null && state.withLock { courseId in refreshedCourses }) return@withLock null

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
            val previous = current ?: cached
            if (previous != null && isChanged(previous.course, fetched) && !runUpdate(fetched)) {
                // 新包下载 / 校验失败：保留当前版本，下次检查再试。
                return@withLock previous
            }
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

    private suspend fun runUpdate(course: LearnCatalogCourse): Boolean {
        val update = onUpdate ?: return true
        return try {
            update(course)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /** 用安装包的课程元数据（不标记重发）：写回 content_blob，下一次冷启动读缓存即可。 */
    private suspend fun adoptLocal(course: LearnCatalogCourse): CatalogMeta {
        if (store.read(course.courseId) != course) store.put(course)
        return state.withLock { CatalogMeta(course).also { metas[course.courseId] = it } }
    }

    private suspend fun localMeta(courseId: String): CatalogMeta? {
        val stored = store.read(courseId)?.let(::CatalogMeta)
        val bundled = bundleMeta(courseId)
        return when {
            stored == null -> bundled?.let { adoptLocal(it.course) }
            bundled == null -> stored
            isNewer(bundled.course, stored.course) -> adoptLocal(bundled.course)
            else -> stored
        }
    }

    private suspend fun bundleMeta(courseId: String): CatalogMeta? =
        bundle?.catalogCourse(courseId)?.let(::CatalogMeta)

    private fun isChanged(previous: LearnCatalogCourse, fetched: LearnCatalogCourse): Boolean =
        previous.contentVersion != fetched.contentVersion || previous.contentHash != fetched.contentHash

    private fun isNewer(course: LearnCatalogCourse, than: LearnCatalogCourse): Boolean =
        versionOf(course) > versionOf(than)

    private fun versionOf(course: LearnCatalogCourse): Int =
        course.contentVersion?.let(::learnVersionInt) ?: Int.MIN_VALUE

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
