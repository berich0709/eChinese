package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.model.EJson
import com.echinese.core.model.learn.LearnCatalogCourse
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/*
 * 课程包的结构版本与后台更新（PF-2 ②⑦，docs/sop/25 第 2.3 / 2.6 节）。
 *
 * - 只接受当前客户端能播放的包（ADR 0023 / CT-9）：manifest.schemaVersion = 5、contentSchemaVersion = 2，
 *   kind = course、visibility = public，artifacts 只允许 entry / knowledge 且必须有 entry，
 *   documentId 等于课程文档 id 与目录 courseId；
 * - 后台发现 contentHash 变了：先在网络侧把 manifest / entry / knowledge 全部取回并解析、校验课程 id 与版本，
 *   全部成功后才写进 content_blob；任何一步失败（哈希不对、JSON 坏了、结构版本不支持）就丢弃这次更新，
 *   继续用当前版本。
 * - 正在上的课不受影响：这里只写课程包缓存，不碰页面已经持有的 CourseLesson；上报版本由
 *   LearnCourseContent 的课时版本钉住（见 LearnCourseIndex.lessonOpened / lessonFinished）。
 */

internal const val LEARN_PACK_SCHEMA_VERSION = 5
internal const val LEARN_CONTENT_SCHEMA_VERSION = 2

internal const val LEARN_ARTIFACT_ENTRY = "entry"
internal const val LEARN_ARTIFACT_KNOWLEDGE = "knowledge"
internal const val LEARN_ARTIFACT_FULL = "full"

/** manifest 是否属于当前客户端能播放的课程包（v5 / 课程文档 v2 / 公开课程 / 制品合法；允许服务端判分用的 full.json）。 */
internal fun JsonObject.supportsLearnClient(): Boolean {
    val schema = (this["schemaVersion"] as? JsonPrimitive)?.intOrNull
    val contentSchema = (this["contentSchemaVersion"] as? JsonPrimitive)?.intOrNull
    if (schema != LEARN_PACK_SCHEMA_VERSION || contentSchema != LEARN_CONTENT_SCHEMA_VERSION) return false
    if (string("kind") != "course" || string("visibility") != "public") return false
    if (string("documentId") == null) return false
    val artifacts = learnArtifacts() ?: return false
    if (artifacts.isEmpty()) return false
    val roles = ArrayList<String>(artifacts.size)
    for (artifact in artifacts) {
        val role = artifact.string("role") ?: return false
        if (role != LEARN_ARTIFACT_ENTRY && role != LEARN_ARTIFACT_KNOWLEDGE && role != LEARN_ARTIFACT_FULL) {
            return false
        }
        // 制品必须带固定路径与 sha256（hash 校验在 entry / knowledge 下载时做）。
        if (artifact.string("path") == null || artifact.string("hash") == null) return false
        roles += role
    }
    if (roles.distinct().size != roles.size) return false
    return LEARN_ARTIFACT_ENTRY in roles
}

/** manifest 的制品对象列表；不是对象数组时返回 null。 */
private fun JsonObject.learnArtifacts(): List<JsonObject>? {
    val raw = this["artifacts"] as? JsonArray ?: return null
    val result = ArrayList<JsonObject>(raw.size)
    for (element in raw) result += element as? JsonObject ?: return null
    return result
}

/** 按 role 找制品声明；没有返回 null。 */
internal fun JsonObject.learnArtifact(role: String): JsonObject? =
    learnArtifacts()?.firstOrNull { it.string("role") == role }

/** 有没有某个制品（有没有字词快照看 artifacts 有没有 role = knowledge）。 */
internal fun JsonObject.hasLearnArtifact(role: String): Boolean = learnArtifact(role) != null

/** 制品声明的 sha256（`sha256:` + 64 hex）；缺失 / 空返回 null。 */
internal fun JsonObject.learnArtifactHash(role: String): String? = learnArtifact(role)?.string("hash")

/** manifest 声明的课程文档 id（必须等于 entry.id 与目录 courseId）。 */
internal fun JsonObject.manifestDocumentId(): String? = string("documentId")

/** 缓存 / 安装包里的 entry 是否是课程文档 v2（不认识的旧文档直接丢弃重拉）。 */
internal fun JsonObject.supportsLearnClientDocument(): Boolean =
    string("kind") == "course" && (this["contentSchemaVersion"] as? JsonPrimitive)?.intOrNull == LEARN_CONTENT_SCHEMA_VERSION

/** 缓存 / 安装包里的字词快照是否是 v2（空对象是「已知没有字词快照」的缓存标记）。 */
internal fun JsonObject.supportsLearnClientKnowledge(): Boolean =
    isEmpty() || (this["schemaVersion"] as? JsonPrimitive)?.intOrNull == LEARN_KNOWLEDGE_SCHEMA_VERSION

/** 课程文档顶层结构是否属于 v2 课程文档。 */
internal fun CourseDocument.supportsLearnClient(): Boolean =
    kind == "course" && contentSchemaVersion == LEARN_CONTENT_SCHEMA_VERSION

/** 后台下载并校验一个课程包；返回 true 表示已经写进 content_blob，可以切换目录版本。 */
internal class LearnPackUpdater(
    private val remote: LearnContentApi,
    private val packs: LearnPackStore,
) {
    suspend fun prefetch(course: LearnCatalogCourse): Boolean {
        val version = course.contentVersion?.takeIf { it.isNotBlank() } ?: return false
        return try {
            // P0-6：同版本重发时远端实现里可能缓存着旧清单；先失效再取，否则新 entry 会按旧 hash 校验失败。
            remote.invalidateManifestCache(course.packId, version)
            val manifest = remote.manifest(course.packId, version)
            if (!manifest.supportsLearnClient()) return false
            val documentId = manifest.manifestDocumentId() ?: return false
            val entry = remote.entry(course.packId, version)
            val document = EJson.decodeFromJsonElement(CourseDocument.serializer(), entry)
            if (!document.supportsLearnClient()) return false
            if (document.id != course.courseId || documentId != document.id) return false
            if (document.contentVersion != null && document.contentVersion != version) return false
            // 课程没引用字词时后端返回 null（404），这是合法的；有就顺手校验，坏快照不算整包坏。
            val wantsKnowledge = manifest.hasLearnArtifact(LEARN_ARTIFACT_KNOWLEDGE)
            val knowledge = if (wantsKnowledge) remote.knowledge(course.packId, version) else null
            if (knowledge != null) {
                if (!knowledge.supportsLearnClientKnowledge()) return false
                EJson.decodeFromJsonElement(KnowledgeSnapshot.serializer(), knowledge)
            }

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
