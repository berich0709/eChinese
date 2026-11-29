package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline

/*
 * V-03 / V-04 单测共用的假实现：课程仓库（大纲 / 课时 / 题 / 试卷）。
 * 只用内存 Mock 数据，不联网。
 */

/** 只给测试用的小课程仓库；没传的内容返回空结构，不抛异常（除了 outline 未配置）。 */
internal class FakeCourses(
    private val outlines: Map<String, CourseOutline> = emptyMap(),
    private val summaries: List<CourseSummary> = emptyList(),
    private val lessons: Map<String, CourseLesson> = emptyMap(),
    private val itemList: List<Item> = emptyList(),
    private val paperList: List<PaperContent> = emptyList(),
    /** 内容接口自带的最近成绩（PaperSummary.lastResult），按卷 id。 */
    private val paperResults: Map<String, PaperResult> = emptyMap(),
) : CourseRepository {

    private val itemIndex: Map<String, Item> by lazy { itemList.associateBy { it.id } }
    private val paperIndex: Map<String, PaperContent> by lazy { paperList.associateBy { it.id } }

    override suspend fun courses(): List<CourseSummary> =
        summaries.ifEmpty {
            outlines.values.map { outline ->
                CourseSummary(
                    id = outline.id,
                    level = outline.level,
                    unitCount = outline.units.size,
                    lessonCount = outline.units.sumOf { it.lessons.size },
                )
            }
        }

    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? =
        courses().firstOrNull { it.level == level }

    override suspend fun outline(courseId: String): CourseOutline =
        outlines[courseId] ?: throw IllegalArgumentException("no outline: $courseId")

    override suspend fun lesson(lessonId: String): CourseLesson = lessons[lessonId] ?: CourseLesson(id = lessonId)

    override suspend fun items(ids: List<String>): List<Item> = ids.mapNotNull { itemIndex[it] }

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> =
        paperList
            .filter { (level == null || it.level == level) && (kind == null || it.kind == kind) }
            .map { paper ->
                PaperSummary(
                    id = paper.id,
                    kind = paper.kind,
                    level = paper.level,
                    title = paper.title,
                    questionCount = paper.parts.sumOf { part -> part.groups.sumOf { it.items.size } },
                    lastResult = paperResults[paper.id],
                )
            }

    override suspend fun paper(paperId: String): PaperContent =
        paperIndex[paperId] ?: PaperContent(id = paperId, kind = KIND_MOCK, level = 1)

    private companion object {
        const val KIND_MOCK = "mock"
    }
}

/** 一个或多个单元的大纲；[unitSize] 为每个单元的课数，默认全部课在一个单元。 */
internal fun testOutline(
    courseId: String,
    lessonIds: List<String>,
    unitSize: Int = lessonIds.size.coerceAtLeast(1),
    sections: List<SectionOutline> = defaultSections(),
): CourseOutline {
    val units = lessonIds.chunked(unitSize).mapIndexed { unitIndex, ids ->
        CourseUnit(
            id = "$courseId-u${unitIndex + 1}",
            order = unitIndex + 1,
            lessons = ids.mapIndexed { lessonIndex, lessonId ->
                LessonOutline(
                    id = lessonId,
                    order = unitIndex * unitSize + lessonIndex + 1,
                    sections = sections,
                )
            },
        )
    }
    return CourseOutline(id = courseId, level = 3, units = units)
}

internal fun defaultSections(): List<SectionOutline> = SectionKind.ALL.map { kind ->
    SectionOutline(
        kind = kind,
        estMinutes = when (kind) {
            SectionKind.DIALOGUE -> 4
            SectionKind.WORDS -> 6
            SectionKind.GRAMMAR -> 4
            SectionKind.PRACTICE -> 4
            else -> 3
        },
    )
}

/** 一条作答（本机 playback 的作答，来源 lesson；context.id 与断言无关）。 */
internal fun attempt(
    id: String,
    pointIds: List<String>,
    atMs: Long,
    correct: Boolean?,
    itemId: String = "item-$id",
    durationMs: Long = 0,
): Attempt = Attempt(
    id = id,
    atMs = atMs,
    itemId = itemId,
    pointIds = pointIds,
    correct = correct,
    durationMs = durationMs,
    context = AttemptContext(source = AttemptSource.LESSON, id = "L-3-04"),
)
