package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.content.CachedSyllabusRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.learn.LearnCatalogCourse
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 后端课「本课学什么」的考点来源：大纲 entries 的 newPointIds 是字词 entryId 或义项 partId，
 * 本地考纲查不到时 LearnCourseContent 从课程字词快照（LearnKnowledge）组 KnowledgePoint.Word。
 * 真机课「我是学生」的 entries 正是「是、学生、老师、中国、汉语、学习」6 个词。
 */
class LearnCoursePointTest {

    private data class SampleWord(val entryId: String, val partId: String, val hanzi: String, val pinyin: String)

    private val sampleWords = listOf(
        SampleWord("ke_zbdwyfejg5fd", "kp_shi000000001", "是", "shì"),
        SampleWord("ke_xdo2tlnx1mo7", "kp_xuesheng0001", "学生", "xuésheng"),
        SampleWord("ke_mh3n79j971qa", "kp_laoshi000001", "老师", "lǎoshī"),
        SampleWord("ke_zyhle0qvv88u", "kp_zhongguo0001", "中国", "Zhōngguó"),
        SampleWord("ke_p3e42ut4nc3c", "kp_hanyu0000001", "汉语", "Hànyǔ"),
        SampleWord("ke_mvj2iscvcc6q", "kp_xuexi0000001", "学习", "xuéxí"),
    )

    private val course = LearnCatalogCourse(
        courseId = "cr_h1",
        packId = "pack_h1",
        subject = "zh",
        title = "HSK 1",
        contentVersion = "0.1.0",
        contentHash = "sha256:abc",
    )

    private val manifest: JsonObject = buildJsonObject {
        put("schemaVersion", 5)
        put("kind", "course")
        put("visibility", "public")
        put("documentId", course.courseId)
        put("contentSchemaVersion", 2)
        put("packId", course.packId)
        put("contentVersion", "0.1.0")
        put(
            "artifacts",
            buildJsonArray {
                add(buildJsonObject { put("role", "entry"); put("path", "entry.json"); put("hash", "sha256:e") })
                add(buildJsonObject { put("role", "knowledge"); put("path", "knowledge.json"); put("hash", "sha256:k") })
            },
        )
    }

    private fun entry(word: SampleWord): KnowledgeEntry = KnowledgeEntry(
        category = "term",
        payload = buildJsonObject {
            put("text", word.hanzi)
            put(
                "readings",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "kg_${word.partId}")
                            put("pinyin", word.pinyin)
                            put(
                                "senses",
                                buildJsonArray {
                                    add(
                                        buildJsonObject {
                                            put("id", word.partId)
                                            put("gloss", "释义")
                                            put("pos", "noun")
                                            put(
                                                "examples",
                                                buildJsonArray {
                                                    add(
                                                        buildJsonObject {
                                                            put("id", "ex_${word.partId}")
                                                            put("text", "例句")
                                                        },
                                                    )
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )
        },
    )

    private fun snapshotJson(): JsonObject {
        val snapshot = KnowledgeSnapshot(entries = sampleWords.associate { it.entryId to entry(it) })
        val encoded = EJson.encodeToJsonElement(KnowledgeSnapshot.serializer(), snapshot).jsonObject
        // EJson 不输出默认值，schemaVersion 要像后端快照一样显式写出来。
        return JsonObject(encoded + ("schemaVersion" to JsonPrimitive(LEARN_KNOWLEDGE_SCHEMA_VERSION)))
    }

    private fun content(knowledge: JsonObject? = snapshotJson()): LearnCourseContent = LearnCourseContent(
        remote = FakeLearnContentApi(course, manifest, knowledge),
        fallback = MockContentApi(),
        localSlots = mapOf("1/exam" to course.courseId),
        uiLang = { Langs.ZH },
    )

    @Test
    fun 我是学生六个词按大纲义项id从字词快照组考点() = runTest {
        val ids = sampleWords.map { it.partId }

        val points = content().pointsByIds(ids)

        assertEquals(ids, points.map { it.id })
        val words = points.map { it as KnowledgePoint.Word }
        assertEquals(sampleWords.map { it.hanzi }, words.map { it.hanzi })
        assertEquals(sampleWords.map { it.pinyin }, words.map { it.pinyin })
        assertEquals(List(sampleWords.size) { 1 }, words.map { it.level })
        assertEquals("释义", words.first().meaning[Langs.ZH])
        assertEquals("noun", words.first().pos.single().pos)
    }

    @Test
    fun 大纲id是字词条目id时也能组出同一个词() = runTest {
        val point = content().point("ke_xdo2tlnx1mo7")

        assertTrue(point is KnowledgePoint.Word)
        assertEquals("ke_xdo2tlnx1mo7", point.id)
        assertEquals("学生", point.hanzi)
        assertEquals("xuésheng", point.pinyin)
    }

    @Test
    fun 本地考纲有的考点仍优先返回本地考纲() = runTest {
        val content = content()

        val local = content.point("W-菜单")
        assertTrue(local is KnowledgePoint.Word)
        assertEquals("W-菜单", local.id)
        assertEquals("菜单", local.hanzi)
        assertNull(content.point("kp_missing"))
    }

    @Test
    fun 仓库层pointsByIds按大纲顺序取字词快照考点并跳过找不到的() = runTest {
        val repo = CachedSyllabusRepository(content())
        val ids = listOf("kp_xuesheng0001", "kp_missing", "kp_shi000000001", "ke_mvj2iscvcc6q")

        val points = repo.pointsByIds(ids)

        assertEquals(listOf("kp_xuesheng0001", "kp_shi000000001", "ke_mvj2iscvcc6q"), points.map { it.id })
        assertEquals(listOf("学生", "是", "学习"), points.map { (it as KnowledgePoint.Word).hanzi })
    }
}

private class FakeLearnContentApi(
    private val course: LearnCatalogCourse,
    private val manifest: JsonObject,
    private val knowledge: JsonObject?,
) : LearnContentApi {
    override suspend fun catalog(subject: String): List<LearnCatalogCourse> = listOf(course)

    override suspend fun catalogCourse(courseId: String): LearnCatalogCourse? = course.takeIf { it.courseId == courseId }

    override suspend fun manifest(packId: String, contentVersion: String): JsonObject = manifest

    override suspend fun entry(packId: String, contentVersion: String): JsonObject = JsonObject(emptyMap())

    override suspend fun knowledge(packId: String, contentVersion: String): JsonObject? = knowledge

    override fun mediaUrl(packId: String, contentVersion: String, assetId: String): String = "https://cdn.test/$assetId"
}
