package com.echinese.core.data.content

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.mock.MockJson
import com.echinese.core.model.EJson
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.KnowledgePointSerializer
import com.echinese.core.model.course.PackageLesson
import com.echinese.core.model.course.PackageManifest
import com.echinese.core.model.study.Page
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.syllabus.pointKindOf
import kotlinx.serialization.builtins.ListSerializer

/*
 * V-02：ContentApi 的演示实现。
 *
 * 数据来自 V-01 的 repos/ 目录 JSON（构建时由 generateMockJson 生成为 MockJson.files）。
 * [version] 模拟服务端当前内容版本：course / lesson 带 knownVersion 读时，版本一致返回 null（对应 304）；
 * 改大 [version] 即可在单测里模拟内容升级。[failNext] 模拟网络失败，[calls] 供缓存单测计数。
 *
 * 演示数据没有离线包清单，packageManifest 由课程大纲派生（总字节数为 0）；capabilities 与 updatedSince
 * 在 Mock 里不做筛选（演示内容只有一份）。
 */

/** 演示内容版本：JSON 里的 version 都是 1，Mock 用一个可变版本模拟服务端升级。 */
class MockContentApi : ContentApi {

    /** 服务端当前内容版本。 */
    var version: Int = 1

    /** 接下来 [failNext] 次调用抛网络异常（测试离线用）。 */
    var failNext: Int = 0

    /** 接口被调用的次数（含版本校验）；缓存命中时不应增加。 */
    var calls: Int = 0
        private set

    private fun hit() {
        calls++
        if (failNext > 0) {
            failNext--
            error("mock network down")
        }
    }

    private val allLevels: List<SyllabusLevel> by lazy {
        EJson.decodeFromString(ListSerializer(SyllabusLevel.serializer()), MockJson["content/levels.json"])
    }

    private val allPoints: List<KnowledgePoint> by lazy {
        EJson.decodeFromString(ListSerializer(KnowledgePointSerializer), MockJson["content/points-hsk3.json"])
    }

    private val pointIndex: Map<String, KnowledgePoint> by lazy { allPoints.associateBy { it.id } }

    private val allCourses: List<CourseSummary> by lazy {
        EJson.decodeFromString(ListSerializer(CourseSummary.serializer()), MockJson["content/courses.json"])
    }

    private val outlineIndex: Map<String, CourseOutline> by lazy {
        allCourses.mapNotNull { course ->
            MockJson.files["content/course-${course.id}.json"]?.let {
                EJson.decodeFromString(CourseOutline.serializer(), it)
            }
        }.associateBy { it.id }
    }

    private val lessonIndex: Map<String, CourseLesson> by lazy {
        outlineIndex.values
            .flatMap { it.units }
            .flatMap { it.lessons }
            .mapNotNull { outline ->
                MockJson.files["content/lessons/${outline.id}.json"]?.let {
                    EJson.decodeFromString(CourseLesson.serializer(), it)
                }
            }
            .associateBy { it.id }
    }

    private val allPapers: List<PaperSummary> by lazy {
        EJson.decodeFromString(ListSerializer(PaperSummary.serializer()), MockJson["content/papers.json"])
    }

    private val paperIndex: Map<String, PaperContent> by lazy {
        allPapers.mapNotNull { summary ->
            MockJson.files["content/papers/${summary.id}.json"]?.let {
                EJson.decodeFromString(PaperContent.serializer(), it)
            }
        }.associateBy { it.id }
    }

    /** 题库：全部课时与试卷里的题，按 id 建索引（V-01 已保证 id 全局唯一）。 */
    private val itemIndex: Map<String, Item> by lazy {
        val result = linkedMapOf<String, Item>()
        fun collect(items: List<Item>) = items.forEach { if (it.id !in result) result[it.id] = it }
        lessonIndex.values.forEach { lesson ->
            lesson.sections.forEach { section -> collect(section.items) }
        }
        paperIndex.values.forEach { paper ->
            paper.parts.forEach { part -> part.groups.forEach { group -> collect(group.items) } }
        }
        result
    }

    override suspend fun levels(): List<SyllabusLevel> {
        hit()
        return allLevels
    }

    override suspend fun points(
        level: Int?,
        kind: String?,
        updatedSince: Long?,
        cursor: String?,
        limit: Int,
    ): Page<KnowledgePoint> {
        hit()
        val filtered = allPoints.filter { point ->
            (level == null || point.level == level) && (kind == null || pointKindOf(point.id) == kind)
        }
        val offset = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val size = limit.coerceIn(1, MAX_PAGE_SIZE)
        val page = filtered.drop(offset).take(size)
        val nextOffset = offset + page.size
        return Page(page, if (nextOffset < filtered.size) nextOffset.toString() else null)
    }

    override suspend fun point(pointId: String): KnowledgePoint? {
        hit()
        return pointIndex[pointId]
    }

    override suspend fun courses(): List<CourseSummary> {
        hit()
        return allCourses
    }

    override suspend fun course(courseId: String, knownVersion: Int?): CourseOutline? {
        hit()
        if (knownVersion == version) return null
        return outlineIndex[courseId]?.copy(version = version)
    }

    override suspend fun lesson(lessonId: String, knownVersion: Int?, capabilities: String?): CourseLesson? {
        hit()
        if (knownVersion == version) return null
        return lessonIndex[lessonId]?.copy(version = version)
    }

    override suspend fun items(ids: List<String>, capabilities: String?): List<Item> {
        hit()
        val seen = mutableSetOf<String>()
        return ids.mapNotNull { id -> if (seen.add(id)) itemIndex[id] else null }
    }

    override suspend fun packageManifest(courseId: String): PackageManifest? {
        hit()
        val outline = outlineIndex[courseId] ?: return null
        val lessons = outline.units.flatMap { it.lessons }.map { PackageLesson(it.id, version) }
        return PackageManifest(courseId = courseId, version = version, totalBytes = 0, lessons = lessons)
    }

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> {
        hit()
        return allPapers.filter { (level == null || it.level == level) && (kind == null || it.kind == kind) }
    }

    override suspend fun paper(paperId: String, capabilities: String?): PaperContent? {
        hit()
        return paperIndex[paperId]?.copy(version = version)
    }

    override suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType> {
        hit()
        return allLevels.firstOrNull { it.level == level }?.examStructure.orEmpty()
    }

    private companion object {
        /** 与 openapi 一致：单页最多 2000 条，默认 500。 */
        const val MAX_PAGE_SIZE = 2000
    }
}
