package com.echinese.core.data.learn

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.PackageManifest
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.learn.LearnCatalogCourse
import com.echinese.core.model.study.Page
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/*
 * 后端课程来源（docs/sop/24 第 3 节）：实现现有 ContentApi，壳在配了服务器地址时用它替换 MockContentApi。
 *
 * - courses()：读选课表（AppConfig.courseSlots + BuildConfig COURSE_SLOTS，本地值优先），
 *   每个「级别/目的」格子产出一条 CourseSummary（同一个 courseId 可以出现在多个格子）；
 * - course / lesson：按课程包（packId + contentVersion）拉课程文档，转成 core:model 结构；
 *   启动后首次用到某门课时用 catalogCourse 的 contentHash 判断内容有没有变，没变就用缓存；
 * - mediaUrls / unitMediaUrls：从已转换的步骤里列出图片 / 音频地址和类型，壳据此提前下载（CT-4 / CT-8）；
 * - 后端没有考纲 / 试卷 / 题型 / 离线包清单：委托给构造时传入的 fallback（壳传 MockContentApi）。
 */
class LearnCourseContent(
    private val remote: LearnContentApi,
    private val fallback: ContentApi,
    db: EchineseDb? = null,
    /** local.properties 的 COURSE_SLOTS（已解析）；与远端配置合并时本地优先。 */
    private val localSlots: Map<String, String> = emptyMap(),
    /** AppConfig.courseSlots 的当前值；每次取用，配置更新后不重建实例。 */
    private val remoteSlots: () -> Map<String, String> = { emptyMap() },
    /** 当前界面语言：选项 optionsLanguage = translatable 时取译文。 */
    private val uiLang: () -> LangCode = { Langs.ID },
) : ContentApi, LearnCourseIndex {

    private val packs = LearnPackStore(remote, db)
    private val catalogStore = LearnCatalogStore(db)
    /** 同一实例的内容读取串行化：索引 / 文档缓存是普通 Map，页面多个 Flow 同时取内容时不并发写。 */
    private val access = Mutex()
    private val metas = mutableMapOf<String, CatalogMeta>()
    private val documents = mutableMapOf<String, CourseDocument>()
    private val lessonCourses = mutableMapOf<String, String>()
    private val itemIndex = mutableMapOf<String, Item>()
    /** 已算过的媒体清单（key = 课时 / 单元 + 内容版本）；同一个实例里重复打开不重复转换。 */
    private val mediaLists = mutableMapOf<String, List<MediaAsset>>()
    private var catalogAttempted = false
    private var catalog: List<LearnCatalogCourse>? = null
    private var itemsIndexed = false

    // ── 后端没有、委托给本地数据的部分 ──

    override suspend fun levels(): List<SyllabusLevel> = fallback.levels()

    override suspend fun points(
        level: Int?,
        kind: String?,
        updatedSince: Long?,
        cursor: String?,
        limit: Int,
    ): Page<KnowledgePoint> = fallback.points(level, kind, updatedSince, cursor, limit)

    override suspend fun point(pointId: String): KnowledgePoint? = fallback.point(pointId)

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> = fallback.questionTypes(level)

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = fallback.papers(level, kind)

    override suspend fun paper(paperId: String, capabilities: String?): PaperContent? =
        fallback.paper(paperId, capabilities)

    override suspend fun packageManifest(courseId: String): PackageManifest? = fallback.packageManifest(courseId)

    // ── 课程目录 ──

    override suspend fun courses(): List<CourseSummary> = access.withLock {
        val slots = slots()
        if (slots.isEmpty()) return emptyList()
        val known = catalogOrNull()?.associateBy { it.courseId }
        val result = ArrayList<CourseSummary>(slots.size)
        for (slot in slots) {
            val course = if (known != null) {
                // 目录列表里没有的格子（课程被下架 / 还没发布）当作空格子，学习页显示「正在制作中」。
                known[slot.courseId]?.let { recordMeta(it).course } ?: continue
            } else {
                // 没网：用本机缓存里的课程元数据；没有缓存时抛异常（现有仓库显示错误态）。
                metaFor(slot.courseId).course
            }
            val version = course.contentVersion?.let(::learnVersionInt) ?: continue
            result += CourseSummary(
                id = course.courseId,
                level = slot.level,
                track = slot.purpose,
                title = titleOf(course),
                version = version,
            )
        }
        result
    }

    // ── 课程结构 ──

    override suspend fun course(courseId: String, knownVersion: Int?): CourseOutline? = access.withLock {
        val meta = metaFor(courseId)
        val version = versionInt(meta)
        if (knownVersion == version && !meta.republished) return null
        val document = document(meta)
        document.indexLessonCourses(lessonCourses, courseId)
        document.toCourseOutline(courseId, levelOf(courseId), version)
    }

    override suspend fun lesson(lessonId: String, knownVersion: Int?, capabilities: String?): CourseLesson? = access.withLock {
        val courseId = findCourseOfLesson(lessonId) ?: return null
        val meta = metaFor(courseId)
        val version = versionInt(meta)
        if (knownVersion == version && !meta.republished) return null
        // document() 会消费 republished 标记，字词快照要用同一份「是否重发」。
        val republished = meta.republished
        val document = document(meta)
        val lesson = document.lessonDocument(lessonId) ?: return null
        val knowledge = if (lesson.needsKnowledge()) loadKnowledge(meta, force = republished) else emptyMap()
        document.toCourseLesson(
            lessonId = lessonId,
            version = version,
            mediaUrl = mediaUrlFor(meta),
            knowledge = knowledge,
            uiLang = uiLang,
            intoItemIndex = itemIndex,
        )
    }

    override suspend fun items(ids: List<String>, capabilities: String?): List<Item> = access.withLock {
        val wanted = ids.distinct()
        val found = wanted.mapNotNull { itemIndex[it] }
        if (found.size == wanted.size || itemsIndexed) return found
        indexAllItems()
        itemsIndexed = true
        wanted.mapNotNull { itemIndex[it] }
    }

    // ── 离线媒体清单（CT-4：壳在打开课时 / 完成课时时按它预取） ──

    /**
     * 一节课里的图片 / 音频（从已转换的步骤取：题干图片 / 音频、字词卡读音、图片选项…），按 url 出现顺序去重。
     * 不是后端课时的 id 直接返回空列表，不会为了演示课去加载后端目录；没有缓存又没有网络时也返回空列表。
     */
    suspend fun mediaUrls(lessonId: String): List<MediaAsset> {
        if (!lessonId.startsWith(BACKEND_LESSON_PREFIX)) return emptyList()
        return access.withLock {
            val courseId = findCourseOfLesson(lessonId) ?: return emptyList()
            val meta = metaFor(courseId)
            val version = versionInt(meta)
            val key = "$lessonId@$version"
            if (!meta.republished) mediaLists[key]?.let { return it }
            val republished = meta.republished
            val document = document(meta)
            val lesson = document.lessonDocument(lessonId) ?: return emptyList()
            val knowledge = if (lesson.needsKnowledge()) loadKnowledge(meta, force = republished) else emptyMap()
            val assets = document
                .toCourseLesson(lessonId, version, mediaUrlFor(meta), knowledge, uiLang)
                ?.mediaUrls()
                .orEmpty()
            mediaLists[key] = assets
            assets
        }
    }

    /**
     * 一个单元里所有课的图片 / 音频（按课的顺序、按 url 去重）。
     * [unitId] 必须是后端单元 id（`un_…`）；直属课时的合成单元没有后端单元，返回空列表。
     */
    suspend fun unitMediaUrls(courseId: String, unitId: String): List<MediaAsset> = access.withLock {
        val meta = metaFor(courseId)
        val version = versionInt(meta)
        val key = "$courseId/$unitId@$version"
        if (!meta.republished) mediaLists[key]?.let { return it }
        val republished = meta.republished
        val document = document(meta)
        val unit = document.unitDocument(unitId) ?: return emptyList()
        val knowledge = if (unit.lessons.any { it.needsKnowledge() }) loadKnowledge(meta, force = republished) else emptyMap()
        val mediaUrl = mediaUrlFor(meta)
        val assets = unit.lessons
            .flatMap { lesson ->
                document.toCourseLesson(lesson.id, version, mediaUrl, knowledge, uiLang)?.mediaUrls().orEmpty()
            }
            .distinctBy { it.url }
        mediaLists[key] = assets
        assets
    }

    // ── 学习记录上报用的后端课程索引 ──

    override fun isBackendCourse(courseId: String): Boolean =
        courseId.startsWith(BACKEND_COURSE_PREFIX) && slots().any { it.courseId == courseId }

    override suspend fun lessonRef(lessonId: String): LearnLessonRef? {
        // 本地演示课 / 复习 / 考试的 id 不是 ls_ 开头，直接跳过，不因为一条事件去拉目录。
        if (!lessonId.startsWith(BACKEND_LESSON_PREFIX)) return null
        return access.withLock {
            val courseId = findCourseOfLesson(lessonId) ?: return@withLock null
            val meta = metas[courseId] ?: metaFor(courseId)
            val version = meta.course.contentVersion?.takeIf { it.isNotBlank() } ?: return@withLock null
            LearnLessonRef(courseId = courseId, lessonId = lessonId, contentVersion = version)
        }
    }

    // ── 目录元数据 / 文档 ──

    /** 一门课的目录元数据；每个实例（= 一次启动）第一次用到时问后端，之后用内存结果。 */
    private suspend fun metaFor(courseId: String): CatalogMeta {
        metas[courseId]?.let { return it }
        val cached = catalogStore.read(courseId)
        val fetched = fetchCatalogCourse(courseId)
        return when {
            fetched != null -> recordMeta(fetched)
            cached != null -> CatalogMeta(cached).also { metas[courseId] = it }
            else -> throw LearnContentException("no catalog entry for $courseId")
        }
    }

    private fun recordMeta(course: LearnCatalogCourse): CatalogMeta {
        val cached = catalogStore.read(course.courseId)
        // 版本变了会落到新的缓存键；同版本但 hash 变了说明后端重发了内容，必须跳过缓存重拉。
        val republished = cached != null &&
            cached.contentVersion == course.contentVersion &&
            cached.contentHash != course.contentHash
        catalogStore.put(course)
        return CatalogMeta(course, republished).also { metas[course.courseId] = it }
    }

    private suspend fun fetchCatalogCourse(courseId: String): LearnCatalogCourse? = try {
        remote.catalogCourse(courseId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun catalogOrNull(): List<LearnCatalogCourse>? {
        if (!catalogAttempted) {
            catalogAttempted = true
            catalog = try {
                remote.catalog()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
        return catalog
    }

    private suspend fun document(meta: CatalogMeta): CourseDocument {
        val course = meta.course
        val version = course.contentVersion
            ?: throw LearnContentException("course ${course.courseId} has no published content version")
        val key = "${course.packId}@$version"
        if (!meta.republished) documents[key]?.let { return it }
        packs.manifest(course.packId, version, force = meta.republished)
        val json = packs.entry(course.packId, version, force = meta.republished)
        val document = try {
            EJson.decodeFromJsonElement(CourseDocument.serializer(), json)
        } catch (e: Exception) {
            throw LearnContentException("invalid course document for ${course.courseId}", e)
        }
        if (document.id != course.courseId) {
            throw LearnContentException("course document id ${document.id} does not match ${course.courseId}")
        }
        if (document.contentVersion != null && document.contentVersion != version) {
            throw LearnContentException("course document version ${document.contentVersion} does not match $version")
        }
        meta.republished = false
        documents[key] = document
        return document
    }

    private fun versionInt(meta: CatalogMeta): Int {
        val version = meta.course.contentVersion
            ?: throw LearnContentException("course ${meta.course.courseId} has no published content version")
        return learnVersionInt(version)
    }

    private fun titleOf(course: LearnCatalogCourse): LocalizedText =
        course.title?.trim()?.takeIf { it.isNotEmpty() }?.let { LocalizedText.of(Langs.ZH to it) }
            ?: LocalizedText.Empty

    private fun mediaUrlFor(meta: CatalogMeta): (String) -> String {
        val packId = meta.course.packId
        val version = meta.course.contentVersion.orEmpty()
        return { assetId -> remote.mediaUrl(packId, version, assetId) }
    }

    private suspend fun loadKnowledge(meta: CatalogMeta, force: Boolean = meta.republished): Map<String, KnowledgeEntry> {
        val course = meta.course
        val version = course.contentVersion ?: return emptyMap()
        val json: JsonObject = packs.knowledge(course.packId, version, force = force) ?: return emptyMap()
        return try {
            EJson.decodeFromJsonElement(KnowledgeSnapshot.serializer(), json).entries
        } catch (_: Exception) {
            // 字词快照坏了只让 word_card 降级（跳过那一步），整课照常播放。
            emptyMap()
        }
    }

    // ── 索引 ──

    private suspend fun findCourseOfLesson(lessonId: String): String? {
        lessonCourses[lessonId]?.let { return it }
        var failure: Exception? = null
        for (courseId in distinctSlotCourseIds()) {
            try {
                val meta = metaFor(courseId)
                document(meta).indexLessonCourses(lessonCourses, courseId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (failure == null) failure = e
            }
        }
        return lessonCourses[lessonId] ?: run {
            // 找不到课：如果是因为某门课拉不下来且没有缓存，把异常交给上层显示错误态。
            failure?.let { throw it }
            null
        }
    }

    private suspend fun indexAllItems() {
        for (courseId in distinctSlotCourseIds()) {
            val meta = metaFor(courseId)
            val version = versionInt(meta)
            val republished = meta.republished
            val document = document(meta)
            document.indexLessonCourses(lessonCourses, courseId)
            val mediaUrl = mediaUrlFor(meta)
            for (lesson in document.allLessonDocuments()) {
                val knowledge = if (lesson.needsKnowledge()) loadKnowledge(meta, force = republished) else emptyMap()
                document.toCourseLesson(lesson.id, version, mediaUrl, knowledge, uiLang, itemIndex)
            }
        }
    }

    // ── 选课表 ──

    private fun slots(): List<Slot> = (remoteSlots() + localSlots).mapNotNull { (key, courseId) ->
        val level = key.substringBefore('/', "").trim().toIntOrNull() ?: return@mapNotNull null
        val purpose = Purpose.normalize(key.substringAfter('/', "").trim())
        if (purpose.isEmpty() || courseId.isBlank()) null else Slot(level, purpose, courseId)
    }

    private fun distinctSlotCourseIds(): List<String> = slots().map { it.courseId }.distinct()

    private fun levelOf(courseId: String): Int = slots().firstOrNull { it.courseId == courseId }?.level ?: 0

    private data class Slot(val level: Int, val purpose: String, val courseId: String)

    /** [republished]：同一 contentVersion 的内容 hash 变了（重发）；下次读文档要跳过缓存。 */
    private class CatalogMeta(val course: LearnCatalogCourse, var republished: Boolean = false)
}
