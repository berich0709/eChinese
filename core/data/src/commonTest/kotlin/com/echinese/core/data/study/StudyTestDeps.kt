package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepositoryV2
import com.echinese.core.data.api.LearningRepository
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.learning.ItemRef
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.learning.ReviewQueue
import com.echinese.core.model.score.ScoreUpdate
import com.echinese.core.model.v2.Attempt
import com.echinese.core.model.v2.AttemptContext
import com.echinese.core.model.v2.AttemptSource
import com.echinese.core.model.v2.CourseLesson
import com.echinese.core.model.v2.CourseOutline
import com.echinese.core.model.v2.CourseSummary
import com.echinese.core.model.v2.CourseUnit
import com.echinese.core.model.v2.Item
import com.echinese.core.model.v2.LessonOutline
import com.echinese.core.model.v2.PaperResult
import com.echinese.core.model.v2.PaperSummary
import com.echinese.core.model.v2.PaperV2
import com.echinese.core.model.v2.SectionKind
import com.echinese.core.model.v2.SectionOutline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/*
 * V-03 / V-04 单测共用的假实现：课程仓库（大纲 / 课时 / 题 / 试卷）与 v1 学习仓库。
 * 只用内存 Mock 数据，不联网。
 */

/** 只给测试用的小课程仓库；没传的内容返回空结构，不抛异常（除了 outline 未配置）。 */
internal class FakeCourses(
    private val outlines: Map<String, CourseOutline> = emptyMap(),
    private val summaries: List<CourseSummary> = emptyList(),
    private val lessons: Map<String, CourseLesson> = emptyMap(),
    private val itemList: List<Item> = emptyList(),
    private val paperList: List<PaperV2> = emptyList(),
    /** 内容接口自带的最近成绩（PaperSummary.lastResult），按卷 id。 */
    private val paperResults: Map<String, PaperResult> = emptyMap(),
) : CourseRepositoryV2 {

    private val itemIndex: Map<String, Item> by lazy { itemList.associateBy { it.id } }
    private val paperIndex: Map<String, PaperV2> by lazy { paperList.associateBy { it.id } }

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

    override suspend fun courseForLevel(level: Int): CourseSummary? =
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

    override suspend fun paper(paperId: String): PaperV2 =
        paperIndex[paperId] ?: PaperV2(id = paperId, kind = KIND_MOCK, level = 1)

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

/** 记录 delegate 收到的 v1 事件。 */
internal class RecordingLearningRepository : LearningRepository {
    val events = mutableListOf<LearningEvent>()

    override suspend fun record(event: LearningEvent) {
        events += event
    }

    override fun progress(courseId: String): StateFlow<ProgressSnapshot> =
        MutableStateFlow(ProgressSnapshot(courseId = courseId))

    override fun reviewQueue(): Flow<ReviewQueue> = flowOf(ReviewQueue())

    override suspend fun practiceLesson(source: String): Lesson = Lesson(id = source)

    override fun wrongBook(): Flow<List<ItemRef>> = flowOf(emptyList())

    override fun wordBook(): Flow<List<ItemRef>> = flowOf(emptyList())

    override suspend fun addWord(item: ItemRef) = Unit

    override fun scoreUpdates(): Flow<ScoreUpdate> = emptyFlow()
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
