package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnBundle
import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.model.EJson
import com.echinese.core.model.learn.LearnCatalogCourse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * 安装包里的后端课程（PF-2，docs/sop/24 第 9 节）：tools/content/bundle.py 把选课表里的课打进
 * assets/learn-bundle/，第一次打开不用先下载。
 *
 * - catalog / catalogCourse 读 catalog.json；manifest / entry / knowledge 读 <packId>@<contentVersion>/ 下的文件；
 * - 所有文件读取都在注入的调度器上（commonMain 没有 Dispatchers.IO，Android 壳传 Default 后台线程；
 *   单测可以传 Unconfined / 测试调度器），不阻塞调用方的主线程；
 * - 同一个文件只读一次，解析结果缓存在内存里；文件不存在或内容坏掉按「包里没有」处理，由
 *   LearnCourseContent 退回缓存 / 网络；
 * - mediaUrl 与 HttpLearnContentApi 相同形状：服务器地址 + /v1/delivery/packs/…/media/…。
 */
class BundledLearnContentApi(
    private val bundle: LearnBundle,
    private val baseUrl: String,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) : LearnContentApi {

    private val lock = Mutex()
    private var catalogLoaded = false
    private var catalogCache: List<LearnCatalogCourse> = emptyList()
    private val manifests = mutableMapOf<String, JsonObject>()
    private val entries = mutableMapOf<String, JsonObject>()
    private val knowledge = mutableMapOf<String, JsonObject>()
    /** 读不到 / 解析失败的文件（键带类型，避免 manifest 坏了把 entry 也当成没有）。 */
    private val missing = mutableSetOf<String>()
    private val missingKnowledge = mutableSetOf<String>()

    override suspend fun catalog(subject: String): List<LearnCatalogCourse> {
        val courses = catalogCourses()
        return if (subject.isBlank()) courses else courses.filter { it.subject == subject }
    }

    override suspend fun catalogCourse(courseId: String): LearnCatalogCourse? =
        catalogCourses().firstOrNull { it.courseId == courseId }

    override suspend fun manifest(packId: String, contentVersion: String): JsonObject =
        manifestOrNull(packId, contentVersion)
            ?: throw LearnContentException("bundle has no manifest for $packId@$contentVersion")

    override suspend fun entry(packId: String, contentVersion: String): JsonObject =
        entryOrNull(packId, contentVersion)
            ?: throw LearnContentException("bundle has no entry for $packId@$contentVersion")

    override suspend fun knowledge(packId: String, contentVersion: String): JsonObject? =
        knowledgeOrNull(packId, contentVersion)

    override fun mediaUrl(packId: String, contentVersion: String, assetId: String): String =
        "${baseUrl.trimEnd('/')}/v1/delivery/packs/$packId/versions/$contentVersion/media/$assetId"

    /** 包清单；文件不存在 / 不是合法 JSON 时返回 null（调用方退回网络）。 */
    internal suspend fun manifestOrNull(packId: String, contentVersion: String): JsonObject? {
        val key = packKey(packId, contentVersion)
        lock.withLock { manifests[key] }?.let { return it }
        val missingKey = "manifest:$key"
        if (lock.withLock { missingKey in missing }) return null
        val text = read(packPath(packId, contentVersion, MANIFEST)) ?: return markMissing(missingKey)
        val value = parse(text) ?: return markMissing(missingKey)
        lock.withLock { manifests[key] = value }
        return value
    }

    /** 整门课课程文档；文件不存在 / 不是合法 JSON 时返回 null。 */
    internal suspend fun entryOrNull(packId: String, contentVersion: String): JsonObject? {
        val key = packKey(packId, contentVersion)
        lock.withLock { entries[key] }?.let { return it }
        val missingKey = "entry:$key"
        if (lock.withLock { missingKey in missing }) return null
        val text = read(packPath(packId, contentVersion, ENTRY)) ?: return markMissing(missingKey)
        val value = parse(text) ?: return markMissing(missingKey)
        lock.withLock { entries[key] = value }
        return value
    }

    /** 字词快照；课程没有引用字词（没有文件）时返回 null。 */
    internal suspend fun knowledgeOrNull(packId: String, contentVersion: String): JsonObject? {
        val key = packKey(packId, contentVersion)
        lock.withLock { knowledge[key] }?.let { return it }
        if (lock.withLock { key in missingKnowledge }) return null
        val text = read(packPath(packId, contentVersion, KNOWLEDGE))
        if (text == null) {
            lock.withLock { missingKnowledge += key }
            return null
        }
        val value = parse(text)
        if (value == null) {
            lock.withLock { missingKnowledge += key }
            return null
        }
        lock.withLock { knowledge[key] = value }
        return value
    }

    private suspend fun catalogCourses(): List<LearnCatalogCourse> {
        lock.withLock { if (catalogLoaded) return catalogCache }
        val text = read(CATALOG)
        val parsed = text?.let { parseCatalog(it) }.orEmpty()
        lock.withLock {
            catalogCache = parsed
            catalogLoaded = true
        }
        return parsed
    }

    private fun parseCatalog(text: String): List<LearnCatalogCourse> = try {
        EJson.decodeFromString(BundleCatalog.serializer(), text).courses.mapNotNull { it.toModel() }
    } catch (_: Exception) {
        emptyList()
    }

    private fun parse(text: String): JsonObject? = try {
        EJson.decodeFromString(JsonObject.serializer(), text)
    } catch (_: Exception) {
        null
    }

    private suspend fun read(path: String): String? = withContext(io) {
        try {
            bundle.read(path)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun markMissing(key: String): JsonObject? {
        // 坏文件只记一次，避免每次取课都重新读 / 解析同一个坏包。
        lock.withLock { missing += key }
        return null
    }

    private fun packKey(packId: String, contentVersion: String): String = "$packId@$contentVersion"

    private fun packPath(packId: String, contentVersion: String, file: String): String =
        "${packKey(packId, contentVersion)}/$file"

    private companion object {
        const val CATALOG = "catalog.json"
        const val MANIFEST = "manifest.json"
        const val ENTRY = "entry.json"
        const val KNOWLEDGE = "knowledge.json"
    }
}

/** bundle.py 写的 catalog.json：`{"courses":[{...,"activeVersion":{...}}]}`（与后端目录同形）。 */
@Serializable
private data class BundleCatalog(
    val courses: List<BundleCatalogCourse> = emptyList(),
)

@Serializable
private data class BundleCatalogCourse(
    val courseId: String,
    val packId: String,
    val subject: String = "zh",
    val title: String? = null,
    val activeVersion: BundleCatalogVersion? = null,
) {
    fun toModel(): LearnCatalogCourse? {
        val version = activeVersion?.contentVersion?.takeIf { it.isNotBlank() } ?: return null
        return LearnCatalogCourse(
            courseId = courseId,
            packId = packId,
            subject = subject,
            title = title,
            contentVersion = version,
            contentHash = activeVersion.contentHash,
            publishedAt = activeVersion.publishedAt,
        )
    }
}

@Serializable
private data class BundleCatalogVersion(
    val contentVersion: String,
    val contentHash: String? = null,
    val publishedAt: String? = null,
)
