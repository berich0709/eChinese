package com.echinese.core.data.learn

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.DiscoveredCourse
import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.api.RichCourseCatalogDiscovery
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.content.PerfLog
import com.echinese.core.data.content.SourcedContent
import com.echinese.core.data.content.SourceReportingContentApi
import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.PackageManifest
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.study.Page
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.platform.api.Analytics
import com.echinese.core.platform.api.MediaAsset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * 后端课程来源（docs/sop/24 第 3 节）：实现现有 ContentApi，壳在配了服务器地址时用它替换 MockContentApi。
 *
 * - courses()：读选课表（AppConfig.courseSlots + BuildConfig COURSE_SLOTS，本地值优先），
 *   每个「级别/目的」格子产出一条 CourseSummary（同一个 courseId 可以出现在多个格子）；
 * - course / lesson：按课程包（packId + contentVersion）拉课程文档，转成 core:model 结构；
 *   启动后首次用到某门课时用 catalogCourse 的 contentHash 判断内容有没有变，没变就用缓存；
 * - mediaUrls / unitMediaUrls：从已转换的步骤里列出图片 / 音频地址和类型，壳据此提前下载（CT-4 / CT-8）；
 * - 后端没有考纲 / 试卷 / 题型 / 离线包清单：委托给构造时传入的 fallback（壳传 MockContentApi）。
 *
 * PF-1 ④：网络请求不在课程锁里。目录 / 元数据由 [LearnCatalogCache] 按课程分锁；内存表只在 state.withLock 里读写。
 */
class LearnCourseContent(
    private val remote: LearnContentApi,
    private val fallback: ContentApi,
    db: EchineseDb? = null,
    private val localSlots: Map<String, String> = emptyMap(),
    private val remoteSlots: () -> Map<String, String> = { emptyMap() },
    private val uiLang: () -> LangCode = { Langs.ID },
    scope: CoroutineScope? = null,
    private val perf: PerfLog = NoopPerfLog,
    private val analytics: Analytics? = null,
    bundle: BundledLearnContentApi? = null,
    io: CoroutineDispatcher = dataIoDispatcher(),
) : ContentApi, LearnCourseIndex, SourceReportingContentApi, RichCourseCatalogDiscovery {

    private val packs = LearnPackStore(remote, db, bundle, perf, io = io)
    private val updater = LearnPackUpdater(remote, packs)
    private val catalog = LearnCatalogCache(remote, LearnCatalogStore(db, io = io), scope, perf, bundle, updater::prefetch)
    /** 动态目录发现（REQ-007）：不依赖 courseSlots，离线走 content_blob 缓存。 */
    private val discovery = LearnCatalogDiscovery(remote, db, bundle, catalog::record, io = io)
    /** 只保护内存表；网络请求与转换都不在锁里。 */
    private val state = Mutex()
    /** 课程文档与它的最初来源（安装包 / 本机缓存 / 网络）；仓库层日志按这个来源记，不记成 memory。 */
    private val documents = mutableMapOf<String, SourcedContent<CourseDocument>>()
    private val lessonCourses = mutableMapOf<String, String>()
    /** 按题 id 的转换产物；界面语言变了自动清空（REQ-009，见 LearnItemIndex）。 */
    private val itemIndex = LearnItemIndex(uiLang)
    /** 已算过的媒体清单（key = 课时 / 单元 + 内容版本）；同一个实例里重复打开不重复转换。 */
    private val mediaLists = mutableMapOf<String, List<MediaAsset>>()
    /** 正在上的课钉住的课程版本（PF-2 ⑦）：后台更新不改变它，下课 / 重新进入时才释放。 */
    private val activeRefs = mutableMapOf<String, LearnLessonRef>()
    private var lastLessonCourseId: String? = null
    private var lastOutlineCourseId: String? = null
    private val itemsLock = Mutex()
    /** 课程文档按 packId@contentVersion 单飞：没有缓存时同一门课只下载 / 转换一次。 */
    private val documentLocks = mutableMapOf<String, Mutex>()
    private val coursePoints = LearnCoursePoints(
        openCourseIds = {
            state.withLock {
                (listOfNotNull(lastLessonCourseId) + activeRefs.values.map { it.courseId } + listOfNotNull(lastOutlineCourseId)).distinct()
            }
        },
        fallbackLocalCourseIds = {
            val known = state.withLock { lessonCourses.values.toList().asReversed().distinct() }
            (known + allKnownCourseIds()).distinct()
        },
        meta = { catalog.meta(it) },
        cachedMeta = { catalog.cachedMeta(it) },
        knowledge = { m, f, localOnly -> loadKnowledgeSnapshot(packs, m, f, localOnly) },
        mediaUrl = ::mediaUrlFor,
        lang = uiLang,
        levelOf = ::levelOf,
    )

    /** P0-1 ②：关闭远端 HTTP 客户端（AppGraph.close 调用）。 */
    fun close() { remote.close() }

    // ── 后端没有、委托给本地数据的部分 ──

    override suspend fun levels(): List<SyllabusLevel> = fallback.levels()

    override suspend fun points(
        level: Int?,
        kind: String?,
        updatedSince: Long?,
        cursor: String?,
        limit: Int,
    ): Page<KnowledgePoint> = fallback.points(level, kind, updatedSince, cursor, limit)

    /** 后端课的考点：大纲 newPointIds 用字词 entryId 或 partId；本地考纲查不到时从课程字词快照组 Word。 */
    override suspend fun point(pointId: String): KnowledgePoint? {
        fallback.point(pointId)?.let { return it }
        return coursePoints.resolve(pointId)
    }

    /** 按 id 批量取考点：本地考纲优先，其余从课程字词快照组；找不到的跳过，顺序同 [ids]。 */
    suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint> =
        if (ids.isEmpty()) emptyList() else ids.mapNotNull { point(it) }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = fallback.questionTypes(level)

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = fallback.papers(level, kind)

    override suspend fun paper(paperId: String, capabilities: String?): PaperContent? =
        fallback.paper(paperId, capabilities)

    override suspend fun packageManifest(courseId: String): PackageManifest? = fallback.packageManifest(courseId)

    // ── 课程目录 ──
    override suspend fun courses(): List<CourseSummary> = catalog.summaries(slots())
    override suspend fun catalogCourses(): List<DiscoveredCourse> = discovery.catalogCourses()
    override suspend fun catalogCourseDetails() = discovery.catalogCourseDetails()
    override suspend fun cachedCatalogCourseDetails() = discovery.cachedCatalogCourseDetails()
    override suspend fun catalogCourseDetail(courseId: String) = discovery.catalogCourseDetail(courseId)
    override suspend fun cachedCatalogCourseDetail(courseId: String) = discovery.cachedCatalogCourseDetail(courseId)
    override suspend fun courseVersions(courseId: String, limit: Int) = discovery.courseVersions(courseId, limit)
    override suspend fun packReleases(packId: String, limit: Int) = discovery.packReleases(packId, limit)

    // ── 课程结构 ──
    override suspend fun course(courseId: String, knownVersion: Int?): CourseOutline? =
        courseWithSource(courseId, knownVersion)?.value

    override suspend fun courseWithSource(courseId: String, knownVersion: Int?): SourcedContent<CourseOutline>? {
        val meta = catalog.meta(courseId, awaitValidation = knownVersion != null)
        val version = versionInt(meta)
        if (knownVersion == version && !meta.republished) return null
        val document = document(meta)
        val index = mutableMapOf<String, String>()
        document.value.indexLessonCourses(index, courseId)
        state.withLock {
            lessonCourses.putAll(index)
            lastOutlineCourseId = courseId
        }
        return SourcedContent(
            document.value.toCourseOutline(courseId, levelOf(courseId, meta.course.title), version),
            document.source,
        )
    }

    override suspend fun lesson(lessonId: String, knownVersion: Int?, capabilities: String?): CourseLesson? =
        lessonWithSource(lessonId, knownVersion, capabilities)?.value

    override suspend fun lessonWithSource(
        lessonId: String,
        knownVersion: Int?,
        capabilities: String?,
    ): SourcedContent<CourseLesson>? {
        val courseId = findCourseOfLesson(lessonId) ?: return null
        state.withLock { lastLessonCourseId = courseId }
        val meta = catalog.meta(courseId, awaitValidation = knownVersion != null)
        val version = versionInt(meta)
        if (knownVersion == version && !meta.republished) return null
        // document() 会在新包下载成功后消费 republished 标记，字词快照要用同一份「是否重发」。
        val republished = meta.republished
        val sourced = document(meta)
        val document = sourced.value
        val lesson = document.lessonDocument(lessonId) ?: return null
        val knowledge = if (lesson.needsKnowledge(document.showTargets)) loadKnowledge(packs, meta, republished) else emptyMap()
        val items = mutableMapOf<String, Item>()
        val conversion = document.convertLesson(
            lessonId = lessonId,
            version = version,
            mediaUrl = mediaUrlFor(meta),
            knowledge = knowledge,
            uiLang = uiLang,
            intoItemIndex = items,
        ) ?: return null
        reportSkippedComponents(perf, analytics, courseId, lessonId, conversion.skipped)
        if (items.isNotEmpty()) state.withLock { itemIndex.putAll(items) }
        return SourcedContent(conversion.lesson, sourced.source)
    }

    override suspend fun items(ids: List<String>, capabilities: String?): List<Item> {
        val wanted = ids.distinct()
        val found = state.withLock { wanted.mapNotNull { itemIndex[it] } }
        if (found.size == wanted.size || state.withLock { itemIndex.indexed }) return found
        itemsLock.withLock {
            if (!state.withLock { itemIndex.indexed }) {
                indexAllItems()
                state.withLock { itemIndex.indexed = true }
            }
        }
        return state.withLock { wanted.mapNotNull { itemIndex[it] } }
    }

    // ── 离线媒体清单（CT-4） ──
    suspend fun mediaUrls(lessonId: String): List<MediaAsset> {
        if (!lessonId.startsWith(BACKEND_LESSON_PREFIX)) return emptyList()
        val courseId = findCourseOfLesson(lessonId) ?: return emptyList()
        val meta = catalog.meta(courseId)
        val version = versionInt(meta)
        val key = "$lessonId@$version"
        if (!meta.republished) state.withLock { mediaLists[key] }?.let { return it }
        val republished = meta.republished
        val document = document(meta).value
        val lesson = document.lessonDocument(lessonId) ?: return emptyList()
        val knowledge = if (lesson.needsKnowledge(document.showTargets)) loadKnowledge(packs, meta, republished) else emptyMap()
        val assets = document.convertLesson(lessonId, version, mediaUrlFor(meta), knowledge, uiLang)?.lesson?.mediaUrls().orEmpty()
        state.withLock { mediaLists[key] = assets }
        return assets
    }

    suspend fun unitMediaUrls(courseId: String, unitId: String): List<MediaAsset> {
        val meta = catalog.meta(courseId)
        val version = versionInt(meta)
        val key = "$courseId/$unitId@$version"
        if (!meta.republished) state.withLock { mediaLists[key] }?.let { return it }
        val republished = meta.republished
        val document = document(meta).value
        val unit = document.unitDocument(unitId) ?: return emptyList()
        val knowledge = if (unit.lessons.any { it.needsKnowledge(document.showTargets) }) loadKnowledge(packs, meta, republished) else emptyMap()
        val mediaUrl = mediaUrlFor(meta)
        val assets = unit.lessons.flatMap { lesson ->
            document.convertLesson(lesson.id, version, mediaUrl, knowledge, uiLang)?.lesson?.mediaUrls().orEmpty()
        }.distinctBy { it.url }
        state.withLock { mediaLists[key] = assets }
        return assets
    }

    // ── 学习记录上报用的后端课程索引 ──
    override fun isBackendCourse(courseId: String): Boolean =
        courseId.startsWith(BACKEND_COURSE_PREFIX) &&
            (slots().any { it.courseId == courseId } || discovery.containsInMemory(courseId))

    override suspend fun lessonRef(lessonId: String): LearnLessonRef? {
        if (!lessonId.startsWith(BACKEND_LESSON_PREFIX)) return null
        state.withLock { activeRefs[lessonId] }?.let { return it }
        val courseId = findCourseOfLesson(lessonId) ?: return null
        val meta = catalog.meta(courseId)
        val version = meta.course.contentVersion?.takeIf { it.isNotBlank() } ?: return null
        return state.withLock {
            activeRefs.getOrPut(lessonId) { LearnLessonRef(courseId = courseId, lessonId = lessonId, contentVersion = version) }
        }
    }

    /** 课时开始：重新钉住当前版本（只读本机，不在播放路径上等网络）。 */
    override suspend fun lessonOpened(lessonId: String) {
        state.withLock { activeRefs.remove(lessonId) }
        val courseId = state.withLock { lessonCourses[lessonId] } ?: return
        val version = catalog.cachedMeta(courseId)?.course?.contentVersion?.takeIf { it.isNotBlank() } ?: return
        state.withLock { activeRefs[lessonId] = LearnLessonRef(courseId, lessonId, version) }
    }

    /** 课时结束：释放钉住的版本，下一次进入按当时的最新内容上报。 */
    override suspend fun lessonFinished(lessonId: String) { state.withLock { activeRefs.remove(lessonId) } }

    override suspend fun registerCourseLessons(courseId: String, lessonIds: Collection<String>) {
        if (courseId.isBlank() || lessonIds.isEmpty()) return
        state.withLock {
            lessonIds.forEach { id -> if (id.isNotBlank()) lessonCourses[id] = courseId }
            lastOutlineCourseId = courseId
        }
    }

    /** 冷启动 / 回前台 ≥30 分钟 / 登录后由壳调用（PF-2 ⑦）：后台检查选课表里的课有没有新版本。 */
    suspend fun checkForUpdates(): Boolean = catalog.check(slots())

    // ── 文档 ──
    private suspend fun document(meta: CatalogMeta): SourcedContent<CourseDocument> {
        val course = meta.course
        val version = course.contentVersion
            ?: throw LearnContentException("course ${course.courseId} has no published content version")
        val key = "${course.packId}@$version"
        if (!meta.republished) state.withLock { documents[key] }?.let { return it }
        val lock = state.withLock { documentLocks.getOrPut(key) { Mutex() } }
        return lock.withLock {
            // P0-6：重发标记要等新清单 / entry 下载、校验并写入缓存成功后才消费；失败时保留，下次读取再试。
            val force = catalog.republishPending(meta)
            if (!force) state.withLock { documents[key] }?.let { return@withLock it }

            val manifest = packs.manifest(course.packId, version, force = force)
            val documentId = manifest.manifestDocumentId()
                ?: throw LearnContentException("manifest ${course.packId}@$version missing documentId")
            if (documentId != course.courseId) {
                throw LearnContentException(
                    "manifest documentId $documentId does not match course ${course.courseId}",
                )
            }
            val entry = packs.entrySourced(course.packId, version, force = force)
            val document = try {
                EJson.decodeFromJsonElement(CourseDocument.serializer(), entry.value)
            } catch (e: Exception) {
                throw LearnContentException("invalid course document for ${course.courseId}", e)
            }
            if (!document.supportsLearnClient()) {
                throw LearnContentException("unsupported course document schema for ${course.courseId}")
            }
            if (document.id != course.courseId) {
                throw LearnContentException("course document id ${document.id} does not match ${course.courseId}")
            }
            if (document.contentVersion != null && document.contentVersion != version) {
                throw LearnContentException("course document version ${document.contentVersion} does not match $version")
            }
            val sourced = SourcedContent(document, entry.source)
            state.withLock { documents[key] = sourced }
            if (force) catalog.consumeRepublish(course.courseId)
            sourced
        }
    }

    private fun versionInt(meta: CatalogMeta): Int {
        val version = meta.course.contentVersion
            ?: throw LearnContentException("course ${meta.course.courseId} has no published content version")
        return learnVersionInt(version)
    }

    private fun mediaUrlFor(meta: CatalogMeta): (String) -> String {
        val packId = meta.course.packId
        val version = meta.course.contentVersion.orEmpty()
        return { assetId -> remote.mediaUrl(packId, version, assetId) }
    }

    // ── 索引 ──
    private suspend fun findCourseOfLesson(lessonId: String): String? {
        state.withLock { lessonCourses[lessonId] }?.let { return it }
        discovery.courseIdOfLesson(lessonId)?.let { cid ->
            state.withLock { lessonCourses[lessonId] = cid }
            return cid
        }
        var failure: Exception? = null
        for (courseId in allKnownCourseIds()) {
            try {
                val meta = catalog.meta(courseId)
                val document = document(meta).value
                val index = mutableMapOf<String, String>()
                document.indexLessonCourses(index, courseId)
                state.withLock { lessonCourses.putAll(index) }
                index[lessonId]?.let { return it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (failure == null) failure = e
            }
        }
        failure?.let { throw it }
        return null
    }
    private suspend fun indexAllItems() {
        for (courseId in allKnownCourseIds()) {
            val meta = catalog.meta(courseId)
            val document = document(meta).value
            val version = versionInt(meta)
            val republished = meta.republished
            val index = mutableMapOf<String, String>()
            document.indexLessonCourses(index, courseId)
            state.withLock { lessonCourses.putAll(index) }
            val mediaUrl = mediaUrlFor(meta)
            val items = mutableMapOf<String, Item>()
            for (lesson in document.allLessonDocuments()) {
                val knowledge = if (lesson.needsKnowledge()) loadKnowledge(packs, meta, republished) else emptyMap()
                document.convertLesson(lesson.id, version, mediaUrl, knowledge, uiLang, items)
            }
            if (items.isNotEmpty()) state.withLock { itemIndex.putAll(items) }
        }
    }
    private fun slots(): List<Slot> = (remoteSlots() + localSlots).mapNotNull { (key, courseId) ->
        val level = key.substringBefore('/', "").trim().toIntOrNull() ?: return@mapNotNull null
        val purpose = Purpose.normalize(key.substringAfter('/', "").trim())
        if (purpose.isEmpty() || courseId.isBlank()) null else Slot(level, purpose, courseId)
    }
    private fun distinctSlotCourseIds(): List<String> = slots().map { it.courseId }.distinct()
    private suspend fun allKnownCourseIds(): List<String> = (distinctSlotCourseIds() + discovery.knownCourseIds()).distinct()
    private fun levelOf(courseId: String, title: String? = null): Int =
        slots().firstOrNull { it.courseId == courseId }?.level
            ?: parseHskLevelFromTitle(title ?: discovery.cachedTitle(courseId))
}
