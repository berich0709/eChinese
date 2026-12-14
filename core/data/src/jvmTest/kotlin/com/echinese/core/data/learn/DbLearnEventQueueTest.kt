package com.echinese.core.data.learn

import com.echinese.core.data.db.withDatabase
import com.echinese.core.model.learn.LearnEvent
import com.echinese.core.model.learn.LearnEventType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** learn_event 表（CT-3 ③）：落库、按 owner 读、删除、超上限丢最旧。 */
class DbLearnEventQueueTest {

    @Test
    fun 事件落库按owner隔离并可删除() = runTest {
        withDatabase { db ->
            val queue = DbLearnEventQueue(db)
            queue.enqueue("u-a", event("a"))
            queue.enqueue("u-b", event("b"))

            assertEquals(listOf("a"), queue.pending("u-a", 10).map { it.eventId })
            assertEquals(listOf("b"), queue.pending("u-b", 10).map { it.eventId })

            queue.remove("u-a", listOf("a"))
            assertEquals(0, queue.count("u-a"))
            assertEquals(1, queue.count("u-b"))
        }
    }

    @Test
    fun 重复eventId只留一条() = runTest {
        withDatabase { db ->
            val queue = DbLearnEventQueue(db)
            queue.enqueue("u-a", event("a"))
            queue.enqueue("u-a", event("a"))

            assertEquals(1, queue.count("u-a"))
        }
    }

    @Test
    fun 超过上限丢最旧() = runTest {
        withDatabase { db ->
            val queue = DbLearnEventQueue(db, limit = 2)
            queue.enqueue("u-a", event("a"))
            queue.enqueue("u-a", event("b"))
            queue.enqueue("u-a", event("c"))

            assertEquals(listOf("b", "c"), queue.pending("u-a", 10).map { it.eventId })
        }
    }

    @Test
    fun 坏json不堵住队列() = runTest {
        withDatabase { db ->
            val queue = DbLearnEventQueue(db)
            queue.enqueue("u-a", event("good"))
            // 直接写一条坏数据模拟旧版本 / 磁盘损坏。
            db.learnEventQueries.enqueue("u-a", "broken", "{not-json")

            val pending = queue.pending("u-a", 10)
            assertEquals(listOf("good"), pending.map { it.eventId })
            assertEquals(1, db.learnEventQueries.count("u-a").executeAsOne())
            assertEquals(1, queue.count("u-a"))
        }
    }

    @Test
    fun 旧格式没有points的作答直接丢弃且不重发() = runTest {
        withDatabase { db ->
            val queue = DbLearnEventQueue(db)
            // 直接写一条旧版（后端事件 v1）格式的 activity_answered：没有 points、只有 outcome。
            db.learnEventQueries.enqueue(
                "u-a",
                "old-answer",
                """{"eventId":"old-answer","courseId":"cr_a","lessonId":"ls_a","contentVersion":"0.1.0",""" +
                    """"occurredAt":"2026-12-09T01:02:03Z","type":"activity_answered","questionId":"q_x","outcome":"correct"}""",
            )
            queue.enqueue("u-a", event("new"))

            assertEquals(listOf("new"), queue.pending("u-a", 10).map { it.eventId })
            assertEquals(1, queue.count("u-a"))
        }
    }

    @Test
    fun 没有points的作答不入队() = runTest {
        withDatabase { db ->
            val queue = DbLearnEventQueue(db)
            queue.enqueue(
                "u-a",
                event("empty").copy(
                    type = LearnEventType.ACTIVITY_ANSWERED,
                    questionId = "q_x",
                    outcome = "correct",
                ),
            )
            assertEquals(0, queue.count("u-a"))
        }
    }

    private fun event(id: String) = LearnEvent(
        eventId = id,
        courseId = "cr_a",
        lessonId = "ls_a",
        contentVersion = "0.1.0",
        occurredAt = "2026-12-09T01:02:03Z",
        type = LearnEventType.LESSON_STARTED,
    )
}
