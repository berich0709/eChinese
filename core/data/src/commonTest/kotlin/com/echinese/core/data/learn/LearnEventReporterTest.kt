package com.echinese.core.data.learn

import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.learn.LearnEventType
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * 引擎事件 → 后端学习记录（CT-3 ② / CT-9 ⑤⑦）：三类事件、只报后端课、游客不报、
 * 讲解卡不上报、activity_answered 逐计分点（不再发 outcome）、没有 points 不入队。
 */
class LearnEventReporterTest {

    private val t = 1_800_000_000_000L
    private val ref = LearnLessonRef("cr_course", "ls_lesson", "0.1.0")

    private fun reporter(
        owner: String = "u-1",
        queue: LearnEventQueue = MemoryLearnEventQueue(),
        index: LearnCourseIndex = FakeIndex(mapOf("ls_lesson" to ref), setOf("cr_course")),
    ): Pair<LearnEventReporter, LearnEventQueue> {
        var next = 0
        val reporter = LearnEventReporter(
            index = index,
            queue = queue,
            owner = { owner },
            clock = Clock { t },
            newEventId = { "evt-${next++}" },
        )
        return reporter to queue
    }

    @Test
    fun 三类事件都上报_讲解卡只触发开始() = runTest {
        val (reporter, queue) = reporter()

        reporter.record(event(kind = "view", itemId = "cd_h1l1c1000000", atMs = t))
        reporter.record(event(kind = "answer", itemId = "q_h1l1q1000000", atMs = t + 1, result = graded(1.0, 1.0)))
        reporter.record(event(kind = "answer", itemId = "q_h1l1q2000000", atMs = t + 2, result = graded(0.0, 1.0)))
        reporter.record(event(kind = "answer", itemId = "q_h1l1q2000000", atMs = t + 3, result = graded(0.5, 1.0)))
        reporter.record(event(kind = "complete", itemId = "q_h1l1q2000000", atMs = t + 4))

        val events = queue.pending("u-1", 10).map { it.event }
        assertEquals(
            listOf(
                LearnEventType.LESSON_STARTED,
                LearnEventType.ACTIVITY_ANSWERED,
                LearnEventType.ACTIVITY_ANSWERED,
                LearnEventType.ACTIVITY_ANSWERED,
                LearnEventType.LESSON_COMPLETED,
            ),
            events.map { it.type },
        )
        assertEquals(
            listOf("correct", "incorrect", "partial"),
            events.filter { it.type == LearnEventType.ACTIVITY_ANSWERED }
                .map { it.points.single().outcome },
        )
        assertTrue(events.filter { it.type == LearnEventType.ACTIVITY_ANSWERED }.all { it.outcome == null })
        assertTrue(events.filter { it.type == LearnEventType.ACTIVITY_ANSWERED }.all { it.points.single().pointId == "pt-1" })
        assertTrue(events.all { it.courseId == "cr_course" && it.lessonId == "ls_lesson" && it.contentVersion == "0.1.0" })
        assertEquals(1, events.count { it.type == LearnEventType.LESSON_STARTED })
        assertEquals(Instant.fromEpochMilliseconds(t).toString(), events.first().occurredAt)
        assertTrue(events.all { it.eventId.startsWith("evt-") })
    }

    @Test
    fun 本地课不报() = runTest {
        val (reporter, queue) = reporter()
        reporter.record(event(kind = "answer", lessonId = "L-3-04", itemId = "Q-1", result = graded(1.0, 1.0)))

        assertEquals(0, queue.count("u-1"))
    }

    @Test
    fun 不在选课表里的cr课不报() = runTest {
        val (reporter, queue) = reporter(index = FakeIndex(emptyMap(), emptySet()))
        reporter.record(event(kind = "answer", itemId = "q_h1l1q1000000", result = graded(1.0, 1.0)))

        assertEquals(0, queue.count("u-1"))
    }

    @Test
    fun 游客不报() = runTest {
        val (reporter, queue) = reporter(owner = "guest")
        reporter.record(event(kind = "answer", itemId = "q_h1l1q1000000", result = graded(1.0, 1.0)))

        assertEquals(0, queue.count("guest"))
    }

    @Test
    fun 非q_题和待出分不报作答() = runTest {
        val (reporter, queue) = reporter()
        reporter.record(event(kind = "answer", itemId = "item-local", result = graded(1.0, 1.0)))
        reporter.record(event(kind = "answer", itemId = "q_h1l1q1000000", result = ScoreResult.Pending(com.echinese.core.model.score.Grader.Remote)))
        reporter.record(event(kind = "skip", itemId = "q_h1l1q2000000"))

        val events = queue.pending("u-1", 10).map { it.event }
        assertEquals(listOf(LearnEventType.LESSON_STARTED), events.map { it.type })
    }

    @Test
    fun 没有逐计分点的判分结果不报作答() = runTest {
        val (reporter, queue) = reporter()
        reporter.record(
            event(kind = "answer", itemId = "q_h1l1q1000000", result = ScoreResult.Graded(score = 1.0, max = 1.0)),
        )
        reporter.record(
            event(
                kind = "answer",
                itemId = "q_h1l1q2000000",
                result = graded(1.0, 1.0, points = emptyList()),
            ),
        )

        assertEquals(
            listOf(LearnEventType.LESSON_STARTED),
            queue.pending("u-1", 10).map { it.event.type },
        )
    }

    @Test
    fun 作答用时随事件上报并截到24小时上限() = runTest {
        val (reporter, queue) = reporter()
        reporter.record(
            event(kind = "answer", itemId = "q_h1l1q1000000", atMs = t, durationMs = 1500, result = graded(1.0, 1.0)),
        )
        reporter.record(
            event(
                kind = "answer",
                itemId = "q_h1l1q2000000",
                atMs = t + 1,
                durationMs = 30L * 24 * 60 * 60 * 1000,
                result = graded(0.0, 1.0),
            ),
        )

        val answers = queue.pending("u-1", 10).map { it.event }.filter { it.type == LearnEventType.ACTIVITY_ANSWERED }
        assertEquals(1500L, answers[0].durationMs)
        assertEquals(24L * 60 * 60 * 1000, answers[1].durationMs)
        assertNull(queue.pending("u-1", 10).first { it.event.type == LearnEventType.LESSON_STARTED }.event.durationMs)
    }

    @Test
    fun 同一课只报一次开始() = runTest {
        val (reporter, queue) = reporter()
        reporter.record(event(kind = "view", itemId = "cd_1", atMs = t))
        reporter.record(event(kind = "view", itemId = "cd_2", atMs = t + 1))
        reporter.record(event(kind = "answer", itemId = "q_h1l1q1000000", atMs = t + 2, result = graded(1.0, 1.0)))

        assertEquals(1, queue.pending("u-1", 10).count { it.event.type == LearnEventType.LESSON_STARTED })
    }

    @Test
    fun 今日计划里的后端题只报作答不报开始和完成() = runTest {
        val (reporter, queue) = reporter()
        reporter.record(
            event(
                kind = "answer",
                playId = PlayIds.today("2026-12-09"),
                itemId = "q_h1l1q1000000",
                result = graded(1.0, 1.0),
                knowledge = listOf("ls_lesson"),
            ),
        )
        reporter.record(
            event(
                kind = "complete",
                playId = PlayIds.today("2026-12-09"),
                knowledge = listOf("ls_lesson"),
            ),
        )

        assertEquals(
            listOf(LearnEventType.ACTIVITY_ANSWERED),
            queue.pending("u-1", 10).map { it.event.type },
        )
    }

    @Test
    fun 错题重做的作答仍算这节课_但不算第二次完成() = runTest {
        val (reporter, queue) = reporter()
        reporter.record(event(kind = "answer", itemId = "q_h1l1q1000000", result = graded(1.0, 1.0)))
        reporter.record(event(kind = "complete", retry = true))

        val events = queue.pending("u-1", 10).map { it.event }
        assertEquals(listOf(LearnEventType.LESSON_STARTED, LearnEventType.ACTIVITY_ANSWERED), events.map { it.type })
    }

    private fun event(
        kind: String,
        lessonId: String = "ls_lesson",
        playId: String = PlayIds.lesson(lessonId),
        itemId: String? = null,
        atMs: Long = t,
        result: ScoreResult? = null,
        durationMs: Long? = null,
        retry: Boolean = false,
        knowledge: List<String> = emptyList(),
    ): LearningEvent = LearningEvent(
        id = "engine-$kind",
        atMs = atMs,
        kind = kind,
        context = EventContext(
            source = if (retry) "retry" else "lesson",
            id = if (retry) PlayIds.lesson("$lessonId#retry") else playId,
        ),
        itemId = itemId,
        result = result,
        durationMs = durationMs,
        knowledge = knowledge,
    )

    private fun graded(
        score: Double,
        max: Double,
        points: List<JsonObject>? = null,
    ): ScoreResult.Graded {
        val outcome = when {
            max > 0.0 && score >= max -> "correct"
            score <= 0.0 -> "incorrect"
            else -> "partial"
        }
        val list = points ?: listOf(point("pt-1", outcome, score, max))
        val detail = buildJsonObject {
            put("points", JsonArray(list))
        }
        return ScoreResult.Graded(score = score, max = max, detail = detail)
    }

    private fun point(id: String, outcome: String, score: Double, maxScore: Double): JsonObject = buildJsonObject {
        put("pointId", id)
        put("outcome", outcome)
        put("score", score)
        put("maxScore", maxScore)
    }

    private class FakeIndex(
        private val refs: Map<String, LearnLessonRef>,
        private val courses: Set<String>,
    ) : LearnCourseIndex {
        override fun isBackendCourse(courseId: String): Boolean = courseId in courses
        // 错题重做会去掉 #retry 再查；演示课的 id 不在 refs 里。
        override suspend fun lessonRef(lessonId: String): LearnLessonRef? = refs[lessonId]
    }
}
