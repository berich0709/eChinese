package com.echinese.core.data.learn

import com.echinese.core.model.learn.LearnEvent
import com.echinese.core.model.learn.LearnEventType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 学习记录队列（CT-3 ③）：按 owner 隔离、超 2000 丢最旧、删除按 eventId。 */
class LearnEventQueueTest {

    @Test
    fun 队列按owner隔离() = runTest {
        val queue = MemoryLearnEventQueue()
        queue.enqueue("u-a", event("a"))
        queue.enqueue("u-b", event("b"))

        assertEquals(listOf("a"), queue.pending("u-a", 10).map { it.eventId })
        assertEquals(listOf("b"), queue.pending("u-b", 10).map { it.eventId })

        queue.remove("u-a", listOf("a"))
        assertTrue(queue.pending("u-a", 10).isEmpty())
        assertEquals(1, queue.count("u-b"))
    }

    @Test
    fun 超过上限丢最旧() = runTest {
        val queue = MemoryLearnEventQueue(limit = 3)
        (1..4).forEach { queue.enqueue("u-a", event("e-$it")) }

        assertEquals(3, queue.count("u-a"))
        assertEquals(listOf("e-2", "e-3", "e-4"), queue.pending("u-a", 10).map { it.eventId })
    }

    @Test
    fun 默认上限是2000() = runTest {
        val queue = MemoryLearnEventQueue()
        (1..2001).forEach { queue.enqueue("u-a", event("e-$it")) }

        val pending = queue.pending("u-a", LEARN_EVENT_QUEUE_LIMIT + 10)
        assertEquals(2000, pending.size)
        assertEquals("e-2", pending.first().eventId)
        assertEquals("e-2001", pending.last().eventId)
    }

    @Test
    fun 删除检查eventId不误删同owner其它事件() = runTest {
        val queue = MemoryLearnEventQueue()
        queue.enqueue("u-a", event("keep"))
        queue.enqueue("u-a", event("drop"))

        queue.remove("u-a", listOf("drop"))

        assertEquals(listOf("keep"), queue.pending("u-a", 10).map { it.eventId })
    }

    @Test
    fun 没有points的作答不入队() = runTest {
        val queue = MemoryLearnEventQueue()
        queue.enqueue(
            "u-a",
            event("empty").copy(type = LearnEventType.ACTIVITY_ANSWERED, questionId = "q_x", outcome = "correct"),
        )
        assertEquals(0, queue.count("u-a"))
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
