package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnProgressApi
import com.echinese.core.data.content.PerfLog
import com.echinese.core.model.learn.LearnEvent
import com.echinese.core.model.learn.LearnEventResult
import com.echinese.core.model.learn.LearnEventType
import com.echinese.core.model.learn.LearnLessonProgress
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 学习记录上传（CT-3 ③）：批量 ≤100、accepted / duplicates / rejected 删除、异常保留队列。 */
class LearnEventUploaderTest {

    @Test
    fun 异常保留队列下次重试() = runTest {
        val api = FakeApi(
            response = { throw IOException("offline") },
        )
        val queue = MemoryLearnEventQueue()
        queue.enqueue("u-1", event("e-1"))
        val uploader = LearnEventUploader(api, queue, owner = { "u-1" })

        uploader.upload()

        assertEquals(1, queue.count("u-1"))
        assertEquals(1, api.calls)
    }

    @Test
    fun accepted和duplicates都从队列删除() = runTest {
        val api = FakeApi(
            response = { sent -> LearnEventResult(accepted = sent.map { it.eventId }, duplicates = emptyList()) },
        )
        val queue = MemoryLearnEventQueue()
        queue.enqueue("u-1", event("e-1"))
        queue.enqueue("u-1", event("e-2"))
        val uploader = LearnEventUploader(api, queue, owner = { "u-1" })

        uploader.upload()

        assertTrue(queue.pending("u-1", 10).isEmpty())
        assertEquals(2, api.received.single().size)
    }

    @Test
    fun duplicates也删除() = runTest {
        val api = FakeApi(
            response = { sent -> LearnEventResult(duplicates = sent.map { it.eventId }) },
        )
        val queue = MemoryLearnEventQueue()
        queue.enqueue("u-1", event("e-1"))
        val uploader = LearnEventUploader(api, queue, owner = { "u-1" })

        uploader.upload()

        assertEquals(0, queue.count("u-1"))
    }

    @Test
    fun rejected丢弃不再重试() = runTest {
        val api = FakeApi(response = { sent -> LearnEventResult(rejected = sent.map { it.eventId }) })
        val queue = MemoryLearnEventQueue()
        queue.enqueue("u-1", event("e-1"))
        val uploader = LearnEventUploader(api, queue, owner = { "u-1" })

        uploader.upload()

        assertEquals(0, queue.count("u-1"))
        assertEquals(1, api.calls)
    }

    @Test
    fun 一批最多100条_150条分两批发() = runTest {
        val api = FakeApi(response = { sent -> LearnEventResult(accepted = sent.map { it.eventId }) })
        val queue = MemoryLearnEventQueue()
        (1..150).forEach { queue.enqueue("u-1", event("e-$it")) }
        val uploader = LearnEventUploader(api, queue, owner = { "u-1" })

        uploader.upload()

        assertEquals(listOf(100, 50), api.received.map { it.size })
        assertEquals(0, queue.count("u-1"))
    }

    @Test
    fun 游客不上传() = runTest {
        val api = FakeApi(response = { sent -> LearnEventResult(accepted = sent.map { it.eventId }) })
        val queue = MemoryLearnEventQueue()
        queue.enqueue("guest", event("e-1"))
        val uploader = LearnEventUploader(api, queue, owner = { "guest" })

        uploader.upload()

        assertEquals(0, api.calls)
        assertEquals(1, queue.count("guest"))
    }

    @Test
    fun 未登录不上传() = runTest {
        val api = FakeApi(response = { sent -> LearnEventResult(accepted = sent.map { it.eventId }) })
        val queue = MemoryLearnEventQueue()
        queue.enqueue("u-1", event("e-1"))
        val uploader = LearnEventUploader(api, queue, owner = { "u-1" }, isLoggedIn = { false })

        uploader.upload()

        assertEquals(0, api.calls)
        assertEquals(1, queue.count("u-1"))
    }

    @Test
    fun 上传结果打计数日志() = runTest {
        val logs = mutableListOf<String>()
        val perf = PerfLog { logs += it }
        val api = FakeApi(
            response = { sent ->
                LearnEventResult(
                    accepted = sent.take(1).map { it.eventId },
                    duplicates = sent.drop(1).map { it.eventId },
                )
            },
        )
        val queue = MemoryLearnEventQueue()
        queue.enqueue("u-1", event("e-1"))
        queue.enqueue("u-1", event("e-2"))
        val uploader = LearnEventUploader(api, queue, owner = { "u-1" }, perf = perf)

        uploader.upload()

        assertEquals(listOf("learn upload sent=2 accepted=1 duplicates=1 rejected=0"), logs)
        assertEquals(0, queue.count("u-1"))
    }

    @Test
    fun 上传异常打失败日志() = runTest {
        val logs = mutableListOf<String>()
        val api = FakeApi(response = { throw IOException("offline") })
        val queue = MemoryLearnEventQueue()
        queue.enqueue("u-1", event("e-1"))
        val uploader = LearnEventUploader(api, queue, owner = { "u-1" }, perf = { logs += it })

        uploader.upload()

        assertEquals(listOf("learn upload failed IOException"), logs)
        assertEquals(1, queue.count("u-1"))
    }

    private fun event(id: String) = LearnEvent(
        eventId = id,
        courseId = "cr_a",
        lessonId = "ls_a",
        contentVersion = "0.1.0",
        occurredAt = "2026-12-09T01:02:03Z",
        type = LearnEventType.LESSON_STARTED,
    )

    private class FakeApi(
        private val response: suspend (List<LearnEvent>) -> LearnEventResult,
    ) : LearnProgressApi {
        var calls = 0
        val received = mutableListOf<List<LearnEvent>>()

        override suspend fun sendEvents(events: List<LearnEvent>): LearnEventResult {
            calls++
            received += events
            return response(events)
        }

        override suspend fun progress(courseId: String): List<LearnLessonProgress>? = null
    }
}
