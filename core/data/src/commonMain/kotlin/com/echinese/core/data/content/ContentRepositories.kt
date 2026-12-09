package com.echinese.core.data.content

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.content.ContentCache
import com.echinese.core.data.content.defaultCacheClock
import com.echinese.core.data.content.fetchOrNull
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.learn.LEARN_CONVERSION_REV
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.KnowledgePointSerializer
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer

/*
 * V-02：界面用的 repos 内容仓库（本地优先）。
 *
 * - 进程内缓存命中直接返回，不重复请求；冷启动（新实例）读 content_blob 的缓存版本，
 *   带 knownVersion 向接口校验，版本一致（返回 null）继续用缓存，版本变了替换。
 * - 接口抛异常时退回缓存；没有缓存时把异常抛给调用方（见任务卡「网络失败时用缓存，没有缓存时抛异常」）。
 * - [db] 为 null 时只用内存缓存（测试 / 预览）；有 db 时额外写 content_blob，key 与版本见文件底部常量。
 * - points 是 Flow：先发缓存、再发接口；接口失败只发缓存，二者都没有时发空列表，界面显示空状态而不是崩溃。
 * - 缓存时间戳走注入的 Clock（默认实现只用于没有平台服务的场景）。
 */

/** content_blob 的 kind：repos 内容与 v1 分开，避免同 id 的不同协议互相覆盖。 */
internal const val KIND_OUTLINE = "v2_outline"
internal const val KIND_LESSON = "v2_lesson"
internal const val KIND_PAPER = "v2_paper"
internal const val KIND_POINTS = "v2_points"

/**
 * 转换产物（v2_outline / v2_lesson）在 content_blob 的缓存键：带转换器版本。
 *
 * 课程包 contentVersion 没变时，转换逻辑升级也要让旧缓存失效，所以键里加 [LEARN_CONVERSION_REV]：
 * 升级前写的键（没有 rev 或 rev 不同）读不到，冷启动重新转换；同一 rev 内的版本比对逻辑不变
 * （缓存版本照旧传给接口，只有内容版本变了才重拉）。不把 rev 编进 Int 版本号，避免课程包版本号溢出。
 * [rev] 只给单测模拟旧缓存用，正式代码用默认值。
 */
internal fun convertedCacheKey(id: String, rev: Int = LEARN_CONVERSION_REV): String = "r$rev@$id"

/** 考点列表一次取多少条；与 openapi 的默认值一致。 */
private const val POINTS_PAGE_SIZE = 500

/** 防止接口 cursor 异常导致死循环。 */
private const val POINTS_MAX_PAGES = 100

/**
 * 考纲仓库：levels / point / questionTypes 直接走接口；points 与 pointsByIds 用内存 + content_blob 缓存。
 *
 * 考点列表按 (level, kind) 缓存；pointsByIds 先查已加载的考点索引，找不到的再逐个问接口，
 * 结果按传入顺序返回，找不到的跳过。
 */
class CachedSyllabusRepository(
    private val api: ContentApi,
    db: EchineseDb? = null,
) : SyllabusRepository {

    private val cache = db?.let { ContentCache(it, defaultCacheClock()) }
    private val pointsSerializer = ListSerializer(KnowledgePointSerializer)
    private val pointLists = MutableStateFlow<Map<String, List<KnowledgePoint>>>(emptyMap())
    private val pointIndex = MutableStateFlow<Map<String, KnowledgePoint>>(emptyMap())

    override suspend fun levels(): List<SyllabusLevel> = api.levels()

    override fun points(level: Int, kind: String?): Flow<List<KnowledgePoint>> = flow {
        val key = pointsKey(level, kind)
        val cached = pointLists.value[key] ?: readPoints(key)
        if (cached != null) emit(cached)

        // 接口失败不影响已经发出去的缓存；没有缓存时发空列表，界面显示空状态。
        val fresh = fetchOrNull { fetchAllPoints(level, kind) }
        if (fresh != null) {
            writePoints(key, fresh)
            if (fresh != cached) emit(fresh)
        } else if (cached == null) {
            emit(emptyList())
        }
    }

    override suspend fun point(pointId: String): KnowledgePoint? =
        pointIndex.value[pointId] ?: fetchOrNull { api.point(pointId) }?.also { rememberPoint(it) }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> {
        if (ids.isEmpty()) return emptyList()
        val result = ArrayList<KnowledgePoint>(ids.size)
        for (id in ids) {
            val point = pointIndex.value[id] ?: fetchOrNull { api.point(id) }?.also { rememberPoint(it) }
            // 找不到的（接口返回 null 或网络失败）跳过，保持传入顺序。
            if (point != null) result += point
        }
        return result
    }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = api.questionTypes(level)

    private fun pointsKey(level: Int, kind: String?): String = "$level:${kind ?: "*"}"

    private fun readPoints(key: String): List<KnowledgePoint>? {
        val stored = cache?.read(KIND_POINTS, key, pointsSerializer) ?: return null
        rememberPoints(key, stored)
        return stored
    }

    private fun writePoints(key: String, points: List<KnowledgePoint>) {
        rememberPoints(key, points)
        val version = points.maxOfOrNull { it.version } ?: 1
        cache?.put(KIND_POINTS, key, version, points, pointsSerializer)
    }

    private fun rememberPoints(key: String, points: List<KnowledgePoint>) {
        pointLists.update { it + (key to points) }
        val byId = points.associateBy { it.id }
        if (byId.isNotEmpty()) pointIndex.update { it + byId }
    }

    private fun rememberPoint(point: KnowledgePoint) {
        pointIndex.update { it + (point.id to point) }
    }

    /** 按 cursor 取完所有分页；接口抛异常时由 [fetchOrNull] 接住。 */
    private suspend fun fetchAllPoints(level: Int, kind: String?): List<KnowledgePoint> {
        val all = mutableListOf<KnowledgePoint>()
        var cursor: String? = null
        var pages = 0
        while (pages < POINTS_MAX_PAGES) {
            pages++
            val page = api.points(level = level, kind = kind, cursor = cursor, limit = POINTS_PAGE_SIZE)
            all += page.items
            val next = page.nextCursor ?: break
            // 空页或 cursor 不前进都说明服务端已经到底，避免死循环。
            if (page.items.isEmpty() || next == cursor) break
            cursor = next
        }
        return all
    }
}

/**
 * 课程仓库：outline / lesson / paper 按 version 缓存；其余列表与题组直接走接口。
 *
 * outline / lesson 的缓存键带转换器版本（见 [convertedCacheKey]）：App 升级后旧的转换产物读不到，
 * 会从课程包缓存重新转换（不用重新下载课程包）；同一转换器版本内仍按课程 contentVersion 校验。
 *
 * 进程内命中直接返回；冷启动读 content_blob 的版本，带 knownVersion 校验后替换。
 * 网络失败时用缓存；没有缓存时抛出接口的异常（或 [IllegalStateException]）。
 */
class CachedCourseRepository(
    private val api: ContentApi,
    db: EchineseDb? = null,
) : CourseRepository {

    private val cache = db?.let { ContentCache(it, defaultCacheClock()) }
    private val outlineCache = VersionedCache(
        kind = KIND_OUTLINE,
        serializer = CourseOutline.serializer(),
        cache = cache,
        memory = MutableStateFlow(emptyMap()),
        versionOf = { it.version },
        keyOf = { convertedCacheKey(it) },
    )
    private val lessonCache = VersionedCache(
        kind = KIND_LESSON,
        serializer = CourseLesson.serializer(),
        cache = cache,
        memory = MutableStateFlow(emptyMap()),
        versionOf = { it.version },
        keyOf = { convertedCacheKey(it) },
    )
    private val paperCache = VersionedCache(
        kind = KIND_PAPER,
        serializer = PaperContent.serializer(),
        cache = cache,
        memory = MutableStateFlow(emptyMap()),
        versionOf = { it.version },
    )

    override suspend fun courses(): List<CourseSummary> = api.courses()

    override suspend fun outline(courseId: String): CourseOutline =
        outlineCache.get(courseId) { known -> api.course(courseId, known) }

    override suspend fun lesson(lessonId: String): CourseLesson =
        lessonCache.get(lessonId) { known -> api.lesson(lessonId, known) }

    override suspend fun items(ids: List<String>): List<Item> = api.items(ids)

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = api.papers(level, kind)

    override suspend fun paper(paperId: String): PaperContent =
        paperCache.get(paperId) { api.paper(paperId) }
}

/**
 * 一个按 version 缓存的资源。
 *
 * - 内存命中直接返回（同一实例内第二次读不再请求）；
 * - 内存未命中时读 content_blob，带缓存版本向接口校验；接口返回 null 表示 304，继续用缓存；
 * - 接口抛异常且有缓存时用缓存，没有缓存时原样抛出；
 * - [keyOf] 决定 content_blob 的 id：转换产物带转换器版本（[convertedCacheKey]），升级后旧键不命中。
 */
private class VersionedCache<T>(
    private val kind: String,
    private val serializer: KSerializer<T>,
    private val cache: ContentCache?,
    private val memory: MutableStateFlow<Map<String, T>>,
    private val versionOf: (T) -> Int,
    private val keyOf: (String) -> String = { it },
) {
    suspend fun get(id: String, fetch: suspend (knownVersion: Int?) -> T?): T {
        memory.value[id]?.let { return it }

        val key = keyOf(id)
        val cached = cache?.read(kind, key, serializer)
        val fresh = try {
            fetch(cached?.let(versionOf))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return cached ?: throw e
        }

        if (fresh == null) {
            // 只有带 knownVersion 校验时 null 才合法；此时缓存必须存在，否则是接口/数据问题。
            val value = cached ?: throw IllegalStateException("no content for $kind:$id")
            memory.update { it + (id to value) }
            return value
        }

        cache?.put(kind, key, versionOf(fresh), fresh, serializer)
        memory.update { it + (id to fresh) }
        return fresh
    }
}
