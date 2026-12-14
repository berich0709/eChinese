package com.echinese.core.data.study

import com.echinese.core.data.learn.LearnCourseIndex
import com.echinese.core.data.learn.LearnEventReporter
import com.echinese.core.data.learn.LearnEventUploader
import com.echinese.core.data.learn.LearnLessonRef
import com.echinese.core.data.learn.MemoryLearnEventQueue
import com.echinese.core.data.api.LearnProgressApi
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.learn.LearnEvent
import com.echinese.core.model.learn.LearnEventResult
import com.echinese.core.model.learn.LearnEventType
import com.echinese.core.model.learn.LearnLessonProgress
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

/** AttemptRecorder → LearnEventReporter 接线（CT-3 ②）：引擎事件走同一条管道落上报队列。 */
class LearnEventWiringTest {

    private val t = 1_800_000_000_000L
    private val queue = MemoryLearnEventQueue()
    private var eventSeq = 0
    private val reporter = LearnEventReporter(
        index = object : LearnCourseIndex {
            override fun isBackendCourse(courseId: String): Boolean = courseId == "cr_course"
            override suspend fun lessonRef(lessonId: String): LearnLessonRef? =
                if (lessonId == "ls_lesson") LearnLessonRef("cr_course", "ls_lesson", "0.1.0") else null
        },
        queue = queue,
        owner = { "u-1" },
        clock = FakeClock(t),
        newEventId = { "evt-${eventSeq++}" },
    )

    @Test
    fun 课时播放的事件进入上报队列() = runTest {
        val store = MemoryStudyStore()
        val study = LocalStudyRepository(
            store,
            FakeCourses(),
            testSyllabus(),
            FakeClock(t),
            TimeZone.UTC,
        )
        val recorder = AttemptRecorder(study, FakeClock(t), { "u-1" }, learnReporter = reporter)

        recorder.record(event("view", itemId = "cd_1"))
        recorder.record(
            event("answer", itemId = "q_h1l1q1000000", result = graded()),
        )
        recorder.record(event("complete", itemId = "q_h1l1q1000000"))

        val events = queue.pending("u-1", 10).map { it.event }
        assertEquals(
            listOf(
                LearnEventType.LESSON_STARTED,
                LearnEventType.ACTIVITY_ANSWERED,
                LearnEventType.LESSON_COMPLETED,
            ),
            events.map { it.type },
        )
        assertEquals(null, events[1].outcome)
        assertEquals("ci_answer", events[1].points.single().pointId)
        assertEquals("correct", events[1].points.single().outcome)
        // 本机学习记录照旧写入（同一事件管道两件事同时做）。
        assertEquals(2, store.all().size)
    }

    @Test
    fun 课时完成后上传队列并清空() = runTest {
        val queue = MemoryLearnEventQueue()
        val sent = mutableListOf<List<LearnEvent>>()
        val api = object : LearnProgressApi {
            override suspend fun sendEvents(events: List<LearnEvent>): LearnEventResult {
                sent += events
                return LearnEventResult(accepted = events.map { it.eventId })
            }

            override suspend fun progress(courseId: String): List<LearnLessonProgress>? = null
        }
        val uploader = LearnEventUploader(api, queue, owner = { "u-1" })
        var eventSeq = 0
        val reporter = LearnEventReporter(
            index = object : LearnCourseIndex {
                override fun isBackendCourse(courseId: String): Boolean = courseId == "cr_course"
                override suspend fun lessonRef(lessonId: String): LearnLessonRef? =
                    if (lessonId == "ls_lesson") LearnLessonRef("cr_course", "ls_lesson", "0.1.0") else null
            },
            queue = queue,
            owner = { "u-1" },
            clock = FakeClock(t),
            uploader = uploader,
            newEventId = { "evt-${eventSeq++}" },
            uploadScope = this@runTest,
        )
        val store = MemoryStudyStore()
        val study = LocalStudyRepository(
            store,
            FakeCourses(),
            testSyllabus(),
            FakeClock(t),
            TimeZone.UTC,
        )
        val recorder = AttemptRecorder(study, FakeClock(t), { "u-1" }, learnReporter = reporter)

        recorder.record(event("view", itemId = "cd_1"))
        recorder.record(event("answer", itemId = "q_h1l1q1000000", result = graded()))
        recorder.record(event("answer", itemId = "q_h1l1q2000000", result = graded()))
        recorder.record(event("complete", itemId = "q_h1l1q2000000"))

        // 上传在应用级作用域里发起（虚拟时间未推进前队列还在）。
        assertEquals(4, queue.count("u-1"))
        assertEquals(0, sent.size)
        advanceUntilIdle()
        assertEquals(0, queue.count("u-1"))
        assertEquals(4, sent.single().size)
    }

    private fun graded(): ScoreResult.Graded = ScoreResult.Graded(
        score = 1.0,
        max = 1.0,
        detail = buildJsonObject {
            put(
                "points",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("pointId", "ci_answer")
                            put("outcome", "correct")
                            put("score", 1.0)
                            put("maxScore", 1.0)
                        },
                    )
                },
            )
        },
    )

    private fun event(
        kind: String,
        itemId: String,
        result: ScoreResult? = null,
    ): LearningEvent = LearningEvent(
        id = "engine-$kind",
        atMs = t,
        kind = kind,
        context = EventContext("lesson", PlayIds.lesson("ls_lesson")),
        itemId = itemId,
        result = result,
    )
}
