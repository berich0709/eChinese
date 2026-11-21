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
import com.echinese.core.model.v2.PaperSummary
import com.echinese.core.model.v2.PaperV2
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/*
 * V-03 单测共用的假实现：课程大纲（只给 lessonProgress 用）与 v1 学习仓库（记录 AttemptBridge 转给 delegate 的事件）。
 * 只用 Mock 数据，不联网。
 */

/** 只实现本卡用到的 outline；其余接口返回空结构。 */
internal class FakeCourses(private val outlines: Map<String, CourseOutline> = emptyMap()) : CourseRepositoryV2 {
    override suspend fun courses(): List<CourseSummary> = emptyList()

    override suspend fun outline(courseId: String): CourseOutline =
        outlines[courseId] ?: throw IllegalArgumentException("no outline: $courseId")

    override suspend fun lesson(lessonId: String): CourseLesson = CourseLesson(id = lessonId)

    override suspend fun items(ids: List<String>): List<Item> = emptyList()

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> = emptyList()

    override suspend fun paper(paperId: String): PaperV2 = PaperV2(id = paperId, kind = KIND_MOCK, level = 1)

    private companion object {
        const val KIND_MOCK = "mock"
    }
}

/** 一个单元、若干课的大纲；课的顺序就是传入顺序。 */
internal fun testOutline(courseId: String, lessonIds: List<String>): CourseOutline = CourseOutline(
    id = courseId,
    level = 3,
    units = listOf(
        CourseUnit(
            id = "$courseId-u1",
            order = 1,
            lessons = lessonIds.mapIndexed { index, lessonId ->
                LessonOutline(id = lessonId, order = index + 1)
            },
        ),
    ),
)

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
): Attempt = Attempt(
    id = id,
    atMs = atMs,
    itemId = itemId,
    pointIds = pointIds,
    correct = correct,
    context = AttemptContext(source = AttemptSource.LESSON, id = "L-3-04"),
)
