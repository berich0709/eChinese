package com.echinese.core.data.learn

import com.echinese.core.data.api.DiscoveredCourse
import com.echinese.core.data.api.DiscoveredCourseDetail
import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.content.ContentCache
import com.echinese.core.data.content.defaultCacheClock
import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.learn.LearnCatalogCourse
import com.echinese.core.model.learn.LearnCourseVersion
import com.echinese.core.model.learn.LearnPackRelease
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer

/*
 * 后端课程目录动态发现（REQ-007）：
 * - 调用 GET /v1/catalog/courses 并把完整目录缓存到 SQLite content_blob（KIND_LEARN_CATALOG_LIST）；
 * - 离线或请求失败时自动兜底读取上次缓存（再无则读安装包 catalog.json）；
 * - 同时将每门已发布课程的元数据同步写入 LearnCatalogCache，支持按任意后端 courseId 直接拉课包与播课时，
 *   无需预先配置进 courseSlots，同时不改变 ContentApi.courses() / courseForLevel() 原有语义。
 */

internal const val KIND_LEARN_CATALOG_LIST = "learn_catalog_list"
private const val DEFAULT_CATALOG_SUBJECT = "zh"
private const val CATALOG_FRESH_TTL_MS = 45_000L

internal class LearnCatalogDiscovery(
    private val remote: LearnContentApi,
    db: EchineseDb?,
    private val bundle: BundledLearnContentApi? = null,
    private val onRecordCourse: suspend (LearnCatalogCourse) -> CatalogMeta,
    io: CoroutineDispatcher = dataIoDispatcher(),
    clock: Clock = defaultCacheClock(),
) {
    private val cache = db?.let { ContentCache(it, clock, io) }
    private val serializer = ListSerializer(LearnCatalogCourse.serializer())
    private val lock = Mutex()
    private val fetchLock = Mutex()
    private val known = LinkedHashMap<String, LearnCatalogCourse>()
    private val lastFetchedMs = mutableMapOf<String, Long>()
    private val nowClock = clock

    /**
     * 动态发现全部已发布后端课程：优先联网拉取并写入 SQLite 缓存；离线/失败时读缓存兜底。
     * 过滤掉未发布（contentVersion 为空）的课程，按标题解析 HSK 级别。
     */
    suspend fun catalogCourses(subject: String = DEFAULT_CATALOG_SUBJECT): List<DiscoveredCourse> =
        fetchCatalogList(subject).mapNotNull(::toDiscoveredCourse)

    /** 动态发现全部已发布后端课程（含 REQ-021 多语标题、简介、课数、预计时长与标签）。 */
    suspend fun catalogCourseDetails(subject: String = DEFAULT_CATALOG_SUBJECT): List<DiscoveredCourseDetail> =
        fetchCatalogList(subject).mapNotNull(::toDiscoveredCourseDetail)

    /** 仅读本地（内存 → SQLite 目录缓存 → 安装包内置目录），零网络等待，供首页毫秒级首屏快显。 */
    suspend fun cachedCatalogCourseDetails(subject: String = DEFAULT_CATALOG_SUBJECT): List<DiscoveredCourseDetail> {
        val mem = lock.withLock { known.values.toList() }
        if (mem.isNotEmpty()) return mem.mapNotNull(::toDiscoveredCourseDetail)
        val local = cache?.read(KIND_LEARN_CATALOG_LIST, subject, serializer)
            ?: bundle?.catalog()
            ?: return emptyList()
        lock.withLock {
            local.forEach { course -> known[course.courseId] = course }
        }
        return local.mapNotNull(::toDiscoveredCourseDetail)
    }

    /** 仅从内存取已缓存的课程详情（含 lessons 摘要时无需重复请求单课接口）。 */
    suspend fun cachedCatalogCourseDetail(courseId: String): DiscoveredCourseDetail? =
        lock.withLock { known[courseId] }?.let(::toDiscoveredCourseDetail)

    /** 拉取单门课程详情（含 lessons 大纲摘要）；内存已有 lessons 时直返，离线或 404 时回退本地缓存。 */
    suspend fun catalogCourseDetail(courseId: String): DiscoveredCourseDetail? {
        val memWithLessons = lock.withLock { known[courseId]?.takeIf { it.lessons.isNotEmpty() } }
        if (memWithLessons != null) return toDiscoveredCourseDetail(memWithLessons)
        val fetched = try {
            remote.catalogCourse(courseId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val course = if (fetched != null) {
            lock.withLock { known[fetched.courseId] = fetched }
            fetched
        } else {
            lock.withLock { known[courseId] }
        } ?: return null
        return toDiscoveredCourseDetail(course)
    }

    private suspend fun fetchCatalogList(subject: String): List<LearnCatalogCourse> = fetchLock.withLock {
        val now = nowClock.nowMs()
        val cachedFresh = lock.withLock {
            val prevAt = lastFetchedMs[subject]
            if (prevAt != null && (now - prevAt) in 0L until CATALOG_FRESH_TTL_MS && known.isNotEmpty()) {
                known.values.toList()
            } else {
                null
            }
        }
        if (cachedFresh != null) return@withLock cachedFresh

        val fetched = try {
            remote.catalog(subject)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val list = if (fetched != null) {
            cache?.put(KIND_LEARN_CATALOG_LIST, subject, version = 1, value = fetched, serializer = serializer)
            fetched
        } else {
            val cachedMemory = lock.withLock { known.values.toList() }
            if (cachedMemory.isNotEmpty()) {
                cachedMemory
            } else {
                cache?.read(KIND_LEARN_CATALOG_LIST, subject, serializer)
                    ?: bundle?.catalog()
                    ?: emptyList()
            }
        }
        if (list.isNotEmpty()) {
            val changed = mutableListOf<LearnCatalogCourse>()
            lock.withLock {
                if (fetched != null) lastFetchedMs[subject] = nowClock.nowMs()
                list.forEach { course ->
                    val prev = known[course.courseId]
                    known[course.courseId] = course
                    if (
                        !course.contentVersion.isNullOrBlank() &&
                        (prev == null || prev.contentVersion != course.contentVersion || prev.contentHash != course.contentHash)
                    ) {
                        changed += course
                    }
                }
            }
            for (course in changed) {
                try {
                    onRecordCourse(course)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
        }
        list
    }

    /** 已知的动态发现课程 id（先读内存，内存为空时尝试从 SQLite 目录缓存恢复）。 */
    suspend fun knownCourseIds(subject: String = DEFAULT_CATALOG_SUBJECT): List<String> {
        val mem = lock.withLock { known.keys.toList() }
        if (mem.isNotEmpty()) return mem
        val stored = cache?.read(KIND_LEARN_CATALOG_LIST, subject, serializer)
            ?: bundle?.catalog()
            ?: return emptyList()
        lock.withLock {
            stored.forEach { course -> known[course.courseId] = course }
        }
        return stored.map { it.courseId }
    }

    /** 同步检查某 courseId 是否已出现在内存发现表里（用于 isBackendCourse 快速判断）。 */
    fun containsInMemory(courseId: String): Boolean = known.containsKey(courseId)

    /** 同步取已发现课程的缓存标题（用于 levelOf 推导）。 */
    fun cachedTitle(courseId: String): String? = known[courseId]?.title

    /** 从已缓存的单课详情 lessons 摘要反查所属 courseId（O(1) 避免全课包遍历）。 */
    suspend fun courseIdOfLesson(lessonId: String): String? = lock.withLock {
        known.values.firstOrNull { course -> course.lessons.any { it.lessonId == lessonId } }?.courseId
    }

    /** 拉取课程已发布版本历史；离线或请求失败优雅返回空列表。 */
    suspend fun courseVersions(courseId: String, limit: Int = 20): List<LearnCourseVersion> = try {
        remote.courseVersions(courseId, limit)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    /** 拉取内容包发布历史摘要；离线或请求失败优雅返回空列表。 */
    suspend fun packReleases(packId: String, limit: Int = 20): List<LearnPackRelease> = try {
        remote.packReleases(packId, limit)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }
}

/** 课程标题多语言解析（REQ-021）：优先使用后端 `localizedTitle`，缺失源语言时回退 `title`。 */
internal fun LearnCatalogCourse.resolvedLocalizedTitle(): LocalizedText {
    val localized = normalizedLocalizedText(localizedTitle)
    val fallback = title?.trim().orEmpty()
    if (localized.values.isEmpty()) {
        return if (fallback.isNotEmpty()) LocalizedText.of(Langs.ZH to fallback) else LocalizedText.Empty
    }
    if (fallback.isEmpty() || localized.values.containsKey(Langs.ZH)) return localized
    return LocalizedText(localized.values + (Langs.ZH to fallback))
}

/** 课程简介多语言解析（REQ-021）。 */
internal fun LearnCatalogCourse.resolvedLocalizedSummary(): LocalizedText =
    normalizedLocalizedText(summary)

private fun parseHskLevelFromCourse(course: LearnCatalogCourse): Int {
    val label = course.levelLabel?.trim()
    if (!label.isNullOrEmpty()) {
        if (label.equals("L0", ignoreCase = true)) return 0
        parseHskLevelFromTitle(label).takeIf { it > 0 }?.let { return it }
    }
    if (course.tags.any { it.equals("level:l0", ignoreCase = true) || it.equals("level:hsk30-0", ignoreCase = true) }) {
        return 0
    }
    parseHskLevelFromTitle(course.title).takeIf { it > 0 }?.let { return it }
    for (text in course.localizedTitle.values) {
        parseHskLevelFromTitle(text).takeIf { it > 0 }?.let { return it }
    }
    for (tag in course.tags) {
        parseHskLevelFromTitle(tag).takeIf { it > 0 }?.let { return it }
    }
    return 0
}

/** 目录条目 → 对外暴露的动态发现课程模型；未发布（缺 contentVersion）返回 null。 */
internal fun toDiscoveredCourse(course: LearnCatalogCourse): DiscoveredCourse? {
    val versionStr = course.contentVersion?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return DiscoveredCourse(
        courseId = course.courseId,
        packId = course.packId,
        title = course.resolvedLocalizedTitle(),
        level = parseHskLevelFromCourse(course),
        contentVersion = versionStr,
        version = learnVersionInt(versionStr),
    )
}

/** 目录条目 → 富元数据发现模型（REQ-021）；未发布（缺 contentVersion）返回 null。 */
internal fun toDiscoveredCourseDetail(course: LearnCatalogCourse): DiscoveredCourseDetail? {
    val versionStr = course.contentVersion?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return DiscoveredCourseDetail(
        courseId = course.courseId,
        packId = course.packId,
        title = course.resolvedLocalizedTitle(),
        summary = course.resolvedLocalizedSummary(),
        level = parseHskLevelFromCourse(course),
        contentVersion = versionStr,
        version = learnVersionInt(versionStr),
        unitCount = course.unitCount,
        lessonCount = course.lessonCount,
        estimatedMinutes = course.estimatedMinutes,
        tags = course.tags,
        translationLocales = course.translationLocales,
        visibility = course.visibility,
        coverUrl = course.coverUrl,
        levelLabel = course.levelLabel,
        lessons = course.lessons,
    )
}

/**
 * 从课程标题或标签解析 HSK 级别（如 "HSK 1 · 问候" / "HSK2" / "level:hsk30-1" / "level:l2" → 1 / 2）；
 * L0 或无法识别返回 0。纯手工扫描，避免将 "HSK 3.0" 或 "hsk30-1" 的标准号 3 误判为三级。
 */
internal fun parseHskLevelFromTitle(title: String?): Int {
    val text = title?.trim()?.lowercase() ?: return 0
    if (text.isEmpty() || text == "l0" || text.startsWith("l0 ") || text.startsWith("l0·") || text == "level:l0") {
        return 0
    }
    if (text.startsWith("level:l") && text.length == 8 && text[7] in '1'..'9') {
        return text[7] - '0'
    }
    val hsk30Idx = text.indexOf("hsk30-")
    if (hsk30Idx >= 0) {
        val d = text.getOrNull(hsk30Idx + 6)
        if (d != null && d in '1'..'9') return d - '0'
    }
    var idx = text.indexOf("hsk")
    while (idx >= 0) {
        var pos = idx + 3
        while (pos < text.length && (text[pos] == ' ' || text[pos] == '-' || text[pos] == '_' || text[pos] == '·')) {
            pos++
        }
        if (pos < text.length && text[pos] in '1'..'9') {
            val digit = text[pos] - '0'
            val next = text.getOrNull(pos + 1)
            // 排除 "HSK 3.0" 与 "hsk30" 的标准号 3：继续往后找真正的级别号。
            if ((next == '.' && text.getOrNull(pos + 2) == '0') || (digit == 3 && next == '0')) {
                idx = text.indexOf("hsk", startIndex = pos + 1)
                continue
            }
            return digit
        }
        idx = text.indexOf("hsk", startIndex = idx + 3)
    }
    return 0
}
