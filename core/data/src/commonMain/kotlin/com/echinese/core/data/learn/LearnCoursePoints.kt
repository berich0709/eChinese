package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/*
 * 后端课考点（本课学什么）的字词快照解析：大纲 newPointIds 是字词条目的 entryId 或义项 partId，
 * 本地考纲（fallback）查不到时，从选课表各课程的 knowledge 快照组 KnowledgePoint.Word。
 *
 * 快照按 packId@contentVersion 缓存索引（id → 条目 / 义项），同一门课只解码一次；
 * 某门课读取失败不挡住后面的课，全部失败才把错误抛给上层。
 */
internal class LearnCoursePoints(
    private val courseIds: () -> List<String>,
    private val meta: suspend (String) -> CatalogMeta,
    private val knowledge: suspend (CatalogMeta, Boolean) -> KnowledgeSnapshot?,
    private val mediaUrl: (CatalogMeta) -> (String) -> String,
    private val lang: () -> LangCode,
    private val levelOf: (String) -> Int,
) {
    private val lock = Mutex()
    private val indexes = mutableMapOf<String, KnowledgePointIndex>()

    /** 按考点 id 找字词快照里的条目 / 义项并组 Word；找不到返回 null。 */
    suspend fun resolve(pointId: String): KnowledgePoint? {
        var failure: Exception? = null
        for (courseId in courseIds()) {
            try {
                val meta = meta(courseId)
                val index = index(meta) ?: continue
                val ref = index.refs[pointId] ?: continue
                val point = index.snapshot.knowledgePoint(
                    id = pointId,
                    ref = ref,
                    mediaUrl = mediaUrl(meta),
                    lang = lang(),
                    level = levelOf(courseId),
                )
                if (point != null) return point
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (failure == null) failure = e
            }
        }
        failure?.let { throw it }
        return null
    }

    /** 一门课的字词快照与索引；同一 packId + contentVersion 只解码一次。 */
    private suspend fun index(meta: CatalogMeta): KnowledgePointIndex? {
        val course = meta.course
        val version = course.contentVersion ?: return null
        val key = "${course.packId}@$version"
        if (!meta.republished) lock.withLock { indexes[key] }?.let { return it }
        val snapshot = knowledge(meta, meta.republished) ?: return null
        val index = KnowledgePointIndex(snapshot, snapshot.pointRefs())
        lock.withLock { indexes[key] = index }
        return index
    }
}

/** 一门课的字词快照与 newPointIds 的 id → 条目 / 义项索引。 */
private class KnowledgePointIndex(
    val snapshot: KnowledgeSnapshot,
    val refs: Map<String, KnowledgePointRef>,
)

/** 取课程字词快照；不支持 / 解析失败时返回 null（word_card 与考点跳过，整课照常播放）。 */
internal suspend fun loadKnowledgeSnapshot(
    packs: LearnPackStore,
    meta: CatalogMeta,
    force: Boolean,
): KnowledgeSnapshot? {
    val course = meta.course
    val version = course.contentVersion ?: return null
    val json: JsonObject = packs.knowledge(course.packId, version, force = force) ?: return null
    if (!json.supportsLearnClientKnowledge()) return null
    return try {
        val snapshot = EJson.decodeFromJsonElement(KnowledgeSnapshot.serializer(), json)
        snapshot.takeIf { it.schemaVersion == LEARN_KNOWLEDGE_SCHEMA_VERSION }
    } catch (_: Exception) {
        null
    }
}

/** 取课程字词条目；没有快照或快照不可用时为空表。 */
internal suspend fun loadKnowledge(
    packs: LearnPackStore,
    meta: CatalogMeta,
    force: Boolean,
): Map<String, KnowledgeEntry> = loadKnowledgeSnapshot(packs, meta, force)?.entries.orEmpty()
