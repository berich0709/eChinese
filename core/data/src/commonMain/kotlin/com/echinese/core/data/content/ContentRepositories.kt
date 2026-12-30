package com.echinese.core.data.content

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.data.content.ContentCache
import com.echinese.core.data.content.defaultCacheClock
import com.echinese.core.data.content.fetchOrNull
import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.learn.LEARN_CONVERSION_REV
import com.echinese.core.data.learn.LearnCourseIndex
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.KnowledgePointSerializer
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.builtins.ListSerializer

/*
 * 界面用的 repos 内容仓库（本地优先）。
 *
 * - 有缓存（内存或 content_blob）时立即返回缓存，不把网络放在显示路径上；
 *   同时由壳注入的 appScope 在后台带 knownVersion 校验，版本变了更新缓存，下次读取拿到新值（PF-1 ③）。
 * - 接口抛异常且已有缓存时继续用缓存；没有缓存时才等网络，失败把异常抛给调用方。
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
 *
 * REQ-009：后端课程转换时按界面语言取译文（选项 / 词义），产物带语言维度：[lang] 非空时键为
 * `r<rev>@<lang>@<id>`，切换界面语言后读不到旧语言的转换产物，重新按新语言转换。
 */
internal fun convertedCacheKey(id: String, rev: Int = LEARN_CONVERSION_REV, lang: String = ""): String =
    if (lang.isBlank()) "r$rev@$id" else "r$rev@$lang@$id"

/** 内存 / content_blob 里转换产物的 id：带界面语言（空语言 = 不分语言，单测与演示内容用）。 */
internal fun langScopedId(id: String, lang: String): String = if (lang.isBlank()) id else "$lang@$id"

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
    io: CoroutineDispatcher = dataIoDispatcher(),
    /**
     * 当前界面语言（REQ-009）：后端课考点（字词快照组的 Word）按界面语言取释义，
     * 语言变了就丢掉逐个取来的考点索引，下次按新语言重新取。壳传 settings.uiLang。
     */
    private val lang: () -> String = { "" },
) : SyllabusRepository {

    private val cache = db?.let { ContentCache(it, defaultCacheClock(), io) }
    private val pointsSerializer = ListSerializer(KnowledgePointSerializer)
    private val pointLists = MutableStateFlow<Map<String, List<KnowledgePoint>>>(emptyMap())
    private val pointIndex = MutableStateFlow<Map<String, KnowledgePoint>>(emptyMap())
    /** [pointIndex] 建立时的界面语言；与当前语言不同时重建索引（只保留与语言无关的考点列表）。 */
    private val indexLang = MutableStateFlow<String?>(null)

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
        currentIndex()[pointId] ?: fetchOrNull { api.point(pointId) }?.also { rememberPoint(it) }

    override suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> {
        if (ids.isEmpty()) return emptyList()
        val result = ArrayList<KnowledgePoint>(ids.size)
        val index = currentIndex()
        for (id in ids) {
            val point = index[id] ?: fetchOrNull { api.point(id) }?.also { rememberPoint(it) }
            // 找不到的（接口返回 null 或网络失败）跳过，保持传入顺序。
            if (point != null) result += point
        }
        return result
    }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = api.questionTypes(level)

    private fun pointsKey(level: Int, kind: String?): String = "$level:${kind ?: "*"}"

    /**
     * 当前语言的考点索引：语言变了就用考点列表（考纲接口给的多语言考点，与界面语言无关）重建，
     * 丢掉按旧语言逐个取来的后端课考点。
     */
    private fun currentIndex(): Map<String, KnowledgePoint> {
        val current = lang()
        val previous = indexLang.value
        if (previous != current && indexLang.compareAndSet(previous, current)) {
            pointIndex.value = pointLists.value.values.flatten().associateBy { it.id }
        }
        return pointIndex.value
    }

    private suspend fun readPoints(key: String): List<KnowledgePoint>? {
        val stored = cache?.read(KIND_POINTS, key, pointsSerializer) ?: return null
        rememberPoints(key, stored)
        return stored
    }

    private suspend fun writePoints(key: String, points: List<KnowledgePoint>) {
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
 * 有缓存时立即返回缓存，[scope] 非空时在后台带 knownVersion 校验并更新缓存；没有缓存时才等网络。
 * 网络失败时用缓存；没有缓存时抛出接口的异常（或 [IllegalStateException]）。
 */
class CachedCourseRepository(
    private val api: ContentApi,
    db: EchineseDb? = null,
    /** 后台校验用的应用级作用域（壳传 AppGraph.appScope）；预览 / 单测不传时只读缓存。 */
    scope: CoroutineScope? = null,
    /** 调试包耗时日志（tag EchinesePerf，release 壳传 [NoopPerfLog]）。 */
    perf: PerfLog = NoopPerfLog,
    io: CoroutineDispatcher = dataIoDispatcher(),
    /**
     * 当前界面语言（REQ-009）：大纲 / 整课的转换产物按语言分开缓存（内存与 content_blob 都带语言），
     * 切换语言后再打开同一节后端课按新语言重新转换。壳传 settings.uiLang；不传时不分语言。
     */
    private val lang: () -> String = { "" },
) : CourseRepository {

    private val cache = db?.let { ContentCache(it, defaultCacheClock(), io) }
    private val outlineCache = VersionedCache(
        kind = KIND_OUTLINE,
        label = "outline",
        serializer = CourseOutline.serializer(),
        cache = cache,
        memory = MutableStateFlow(emptyMap()),
        versionOf = { it.version },
        keyOf = { convertedCacheKey(it) },
        scope = scope,
        perf = perf,
        io = io,
    )
    private val lessonCache = VersionedCache(
        kind = KIND_LESSON,
        label = "lesson",
        serializer = CourseLesson.serializer(),
        cache = cache,
        memory = MutableStateFlow(emptyMap()),
        versionOf = { it.version },
        keyOf = { convertedCacheKey(it) },
        scope = scope,
        perf = perf,
        io = io,
    )
    private val paperCache = VersionedCache(
        kind = KIND_PAPER,
        label = "paper",
        serializer = PaperContent.serializer(),
        cache = cache,
        memory = MutableStateFlow(emptyMap()),
        versionOf = { it.version },
        scope = scope,
        perf = perf,
        io = io,
    )

    override suspend fun courses(): List<CourseSummary> = api.courses()

    override suspend fun outline(courseId: String): CourseOutline =
        outlineCache.get(langScopedId(courseId, lang())) { known -> sourcedCourse(courseId, known) }
            .also { outline ->
                (api as? LearnCourseIndex)?.registerCourseLessons(
                    courseId = courseId,
                    lessonIds = outline.units.flatMap { unit -> unit.lessons.map { it.id } },
                )
            }

    override suspend fun lesson(lessonId: String): CourseLesson =
        lessonCache.get(langScopedId(lessonId, lang())) { known -> sourcedLesson(lessonId, known) }

    /** 下层能报告来源时按实际来源记（安装包 / 本机 / 内存），其余实现按 network 记。 */
    private suspend fun sourcedCourse(courseId: String, knownVersion: Int?): SourcedContent<CourseOutline>? {
        val api = api
        return if (api is SourceReportingContentApi) {
            api.courseWithSource(courseId, knownVersion)
        } else {
            api.course(courseId, knownVersion)?.let { SourcedContent(it, ContentSources.NETWORK) }
        }
    }

    private suspend fun sourcedLesson(lessonId: String, knownVersion: Int?): SourcedContent<CourseLesson>? {
        val api = api
        return if (api is SourceReportingContentApi) {
            api.lessonWithSource(lessonId, knownVersion, capabilities = null)
        } else {
            api.lesson(lessonId, knownVersion)?.let { SourcedContent(it, ContentSources.NETWORK) }
        }
    }

    override suspend fun items(ids: List<String>): List<Item> = api.items(ids)

    /**
     * 新课程包已经下载并校验成功（PF-2 ⑦）：清掉大纲 / 整课的转换缓存，下一次进入页面按新内容重新转换。
     * 正在播放的 LessonSession 持有自己的 CourseLesson / Lesson 对象，不会被替换；上报版本由
     * LearnCourseContent 的课时版本钉住。
     */
    suspend fun invalidateCachedContent() {
        outlineCache.clear()
        lessonCache.clear()
    }

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = api.papers(level, kind)

    override suspend fun paper(paperId: String): PaperContent =
        paperCache.get(paperId) { api.paper(paperId)?.let { SourcedContent(it, ContentSources.NETWORK) } }
}
