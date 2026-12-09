package com.echinese.core.data.study

import com.echinese.core.data.learn.LearnCourseIndex
import com.echinese.core.data.learn.LearnEventReporter
import com.echinese.core.data.learn.LearnLessonRef
import com.echinese.core.data.learn.MemoryLearnEventQueue
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.learn.LearnEventType
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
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
            event("answer", itemId = "q_h1l1q1000000", result = ScoreResult.Graded(1.0, 1.0)),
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
        assertEquals("correct", events[1].outcome)
        // 本机学习记录照旧写入（同一事件管道两件事同时做）。
        assertEquals(2, store.all().size)
    }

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
