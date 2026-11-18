package com.echinese.core.data.learning

import com.echinese.core.data.api.SyncAck
import com.echinese.core.data.api.SyncApi
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.mock.MockLearningRepository
import com.echinese.core.data.mock.MockSyncApi
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 学习事件同步队列：JVM 内存数据库 + MockSyncApi + 可控 online 流 + runTest 虚拟时间。
 * 覆盖离线不报、联网恢复、失败退避、id 幂等、JSON 完整往返和分批上限。
 */
class LearningSyncTest {
    @Test
    fun 离线时只写本地队列不上报() = runTest {
        withDatabase { db ->
            val online = MutableStateFlow(false)
            val api = MockSyncApi()
            val repo = repository(db, api, online)

            repo.record(event("e1"))

            advanceTimeBy(2_000)
            runCurrent()
            assertEquals(0, api.calls)
            assertEquals(1, repo.pendingCount.value)
            assertEquals(0L, db.learningEventQueries.get("e1").executeAsOne().synced)
        }
    }

    @Test
    fun 恢复联网后批量上报并清空待同步() = runTest {
        withDatabase { db ->
            val online = MutableStateFlow(false)
            val api = MockSyncApi()
            val repo = repository(db, api, online)
            runCurrent()

            repo.record(event("e1", atMs = 100L))
            repo.record(event("e2", atMs = 200L))
            repo.record(event("e3", atMs = 300L))
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(0, api.calls)
            assertEquals(3, repo.pendingCount.value)

            online.value = true
            runCurrent()

            assertEquals(setOf("e1", "e2", "e3"), api.received.keys)
            assertEquals(0, repo.pendingCount.value)
            assertEquals(0L, db.learningEventQueries.pendingCount().executeAsOne())
        }
    }

    @Test
    fun 上报失败后指数退避并重试成功() = runTest {
        withDatabase { db ->
            val online = MutableStateFlow(true)
            val api = MockSyncApi().apply { failNext = 1 }
            val repo = repository(db, api, online)
            runCurrent()

            repo.record(event("e1"))

            advanceTimeBy(299)
            runCurrent()
            assertEquals(0, api.calls)

            advanceTimeBy(1)
            runCurrent()
            assertEquals(1, api.calls)
            assertEquals(1, repo.pendingCount.value)

            advanceTimeBy(999)
            runCurrent()
            assertEquals(1, api.calls)

            advanceTimeBy(1)
            runCurrent()
            assertEquals(2, api.calls)
            assertEquals(0, repo.pendingCount.value)
            assertEquals(setOf("e1"), api.received.keys)
        }
    }

    @Test
    fun 重复上报同一id服务端只记一次() = runTest {
        withDatabase { db ->
            val online = MutableStateFlow(true)
            val api = MockSyncApi()
            val repo = repository(db, api, online)
            runCurrent()

            repo.record(event("dup", response = buildJsonObject { put("choice", "A") }))
            repo.record(event("dup", response = buildJsonObject { put("choice", "B") }))
            flushAfterCoalesce()
            assertEquals(1, api.calls)
            assertEquals(1, api.received.size)
            assertEquals("B", api.received["dup"]?.response?.get("choice")?.toString()?.trim('"'))

            // 同一个 id 再次入队会重新上传，但服务端按事件 id 去重，不会重复计数。
            repo.record(event("dup", response = buildJsonObject { put("choice", "C") }))
            flushAfterCoalesce()
            assertEquals(2, api.calls)
            assertEquals(1, api.received.size)
        }
    }

    @Test
    fun 事件JSON往返完整() = runTest {
        withDatabase { db ->
            val online = MutableStateFlow(true)
            val api = MockSyncApi()
            val repo = repository(db, api, online)
            runCurrent()

            val full = LearningEvent(
                id = "e-full",
                atMs = 1_234_567L,
                kind = "answer",
                context = EventContext(source = "lesson", id = "ls-1", courseId = "hsk2"),
                itemId = "item-1",
                itemVersion = 3,
                stepType = "single_choice",
                response = buildJsonObject { put("choice", "A") },
                result = ScoreResult.Graded(
                    score = 0.5,
                    max = 1.0,
                    detail = buildJsonObject { put("reason", "half") },
                ),
                durationMs = 2_400L,
                knowledge = listOf("vocab", "grammar"),
                extra = buildJsonObject { put("stars", "3") },
            )
            repo.record(full)

            flushAfterCoalesce()

            assertEquals(full, api.received["e-full"])
            val row = db.learningEventQueries.get("e-full").executeAsOne()
            assertTrue(row.contextJson.contains("\"stepType\":\"single_choice\""))
            assertTrue(row.contextJson.contains("\"durationMs\":2400"))
            assertTrue(row.contextJson.contains("\"knowledge\":[\"vocab\",\"grammar\"]"))
        }
    }

    @Test
    fun 只把服务端回执的id标记已同步() = runTest {
        withDatabase { db ->
            val online = MutableStateFlow(true)
            val api = PartialAckApi(accept = 1)
            val repo = repository(db, api, online)
            runCurrent()

            repo.record(event("e1", atMs = 100L))
            repo.record(event("e2", atMs = 200L))
            repo.record(event("e3", atMs = 300L))
            flushAfterCoalesce()

            assertEquals(listOf("e1", "e2", "e3"), api.batches.first().map { it.id })
            assertEquals(2, repo.pendingCount.value)
            assertEquals(1L, db.learningEventQueries.get("e1").executeAsOne().synced)
            assertEquals(0L, db.learningEventQueries.get("e2").executeAsOne().synced)
            assertEquals(0L, db.learningEventQueries.get("e3").executeAsOne().synced)

            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(1, repo.pendingCount.value)
            assertEquals(1L, db.learningEventQueries.get("e2").executeAsOne().synced)
            assertEquals(0L, db.learningEventQueries.get("e3").executeAsOne().synced)

            advanceTimeBy(2_000)
            runCurrent()
            assertEquals(0, repo.pendingCount.value)
            assertEquals(1L, db.learningEventQueries.get("e3").executeAsOne().synced)
        }
    }

    @Test
    fun 每批最多50条并按时间顺序上传() = runTest {
        withDatabase { db ->
            val online = MutableStateFlow(true)
            val recording = RecordingSyncApi()
            val repo = repository(db, recording, online)
            runCurrent()

            repeat(55) { i -> repo.record(event("e-$i", atMs = 1_000L + i)) }

            flushAfterCoalesce()

            assertEquals(listOf(50, 5), recording.batches.map { it.size })
            assertEquals((0 until 55).map { "e-$it" }, recording.batches.flatten().map { it.id })
            assertEquals(0, repo.pendingCount.value)
        }
    }

    private fun TestScope.repository(
        db: com.echinese.core.data.db.EchineseDb,
        api: SyncApi,
        online: MutableStateFlow<Boolean>,
    ) = DbLearningRepository(db, api, online, backgroundScope, MockLearningRepository())

    private fun TestScope.flushAfterCoalesce() {
        advanceTimeBy(300)
        runCurrent()
    }

    private fun event(
        id: String,
        atMs: Long = 1_000L,
        response: JsonObject? = null,
    ) = LearningEvent(
        id = id,
        atMs = atMs,
        kind = "answer",
        context = EventContext(source = "lesson", id = "ls-1"),
        response = response,
    )

    /** 记录每次上传的批次，同时复用 MockSyncApi 的去重与失败模拟。 */
    private class RecordingSyncApi : SyncApi {
        private val mock = MockSyncApi()
        val batches = mutableListOf<List<LearningEvent>>()

        override suspend fun uploadEvents(events: List<LearningEvent>): SyncAck {
            batches += events
            return mock.uploadEvents(events)
        }
    }

    /** 每批只接收前 [accept] 条，模拟服务端部分回执。 */
    private class PartialAckApi(private val accept: Int) : SyncApi {
        val batches = mutableListOf<List<LearningEvent>>()

        override suspend fun uploadEvents(events: List<LearningEvent>): SyncAck {
            batches += events
            return SyncAck(events.take(accept).map { it.id }.toSet())
        }
    }
}
