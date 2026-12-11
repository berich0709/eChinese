package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.model.EJson
import com.echinese.core.model.learn.LearnCatalogCourse
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/*
 * 课程包的结构版本与后台更新（PF-2 ②⑦，docs/sop/25 第 2.3 / 2.6 节）。
 *
 * - 只接受当前客户端能播放的包：manifest.schemaVersion = 4、contentSchemaVersion = 1；
 * - 后台发现 contentHash 变了：先在网络侧把 manifest / entry / knowledge 全部取回并解析、校验课程 id 与版本，
 *   全部成功后才写进 content_blob；任何一步失败（哈希不对、JSON 坏了、结构版本不支持）就丢弃这次更新，
 *   继续用当前版本。
 * - 正在上的课不受影响：这里只写课程包缓存，不碰页面已经持有的 CourseLesson；上报版本由
 *   LearnCourseContent 的课时版本钉住（见 LearnCourseIndex.lessonOpened / lessonFinished）。
 */

internal const val LEARN_PACK_SCHEMA_VERSION = 4
internal const val LEARN_CONTENT_SCHEMA_VERSION = 1

/** manifest 是否属于当前客户端能播放的结构版本。 */
internal fun JsonObject.supportsLearnClient(): Boolean {
    val schema = (this["schemaVersion"] as? JsonPrimitive)?.intOrNull
    val contentSchema = (this["contentSchemaVersion"] as? JsonPrimitive)?.intOrNull
    return schema == LEARN_PACK_SCHEMA_VERSION && contentSchema == LEARN_CONTENT_SCHEMA_VERSION
}

/** 后台下载并校验一个课程包；返回 true 表示已经写进 content_blob，可以切换目录版本。 */
internal class LearnPackUpdater(
    private val remote: LearnContentApi,
    private val packs: LearnPackStore,
) {
    suspend fun prefetch(course: LearnCatalogCourse): Boolean {
        val version = course.contentVersion?.takeIf { it.isNotBlank() } ?: return false
        return try {
            val manifest = remote.manifest(course.packId, version)
            if (!manifest.supportsLearnClient()) return false
            val entry = remote.entry(course.packId, version)
            val document = EJson.decodeFromJsonElement(CourseDocument.serializer(), entry)
            if (document.id != course.courseId) return false
            if (document.contentVersion != null && document.contentVersion != version) return false
            // 课程没引用字词时后端返回 null（404），这是合法的；有就顺手校验，坏快照不算整包坏。
            val wantsKnowledge = manifest["knowledge"] != null && manifest["knowledge"] != JsonNull
            val knowledge = remote.knowledge(course.packId, version)
            if (knowledge != null) EJson.decodeFromJsonElement(KnowledgeSnapshot.serializer(), knowledge)

            // 全部校验通过后才落盘：坏包不会污染当前缓存。
            packs.storeManifest(course.packId, version, manifest)
            packs.storeEntry(course.packId, version, entry)
            // 拿不到字词快照但不该丢的时候保留本机已有的，不写「已知没有」。
            if (knowledge != null || !wantsKnowledge) packs.storeKnowledge(course.packId, version, knowledge)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }
}
