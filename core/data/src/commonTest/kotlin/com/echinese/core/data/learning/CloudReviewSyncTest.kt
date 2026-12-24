package com.echinese.core.data.learning

import com.echinese.core.model.account.LocalOwner
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** REQ-022：云端 FSRS 复习评分的离线入队、联网幂等补传、永久拒绝剔除与 LocalOwner 隔离。 */
class CloudReviewSyncTest {

    private val clock = FakeClock(1_766_200_000_000L)

    @Test
    fun `离线失败入队持久化_联网后按原clientReviewId幂等补传并清空`() = runTest {
        val kv = MemoryCloudReviewKvStore()
        var online = false
        val received = mutableListOf<SubmitCloudReviewRequestDto>()
        val api = FakeReviewCloudApi { req ->
            received += req
            if (online) {
                CloudReviewSubmitResult.Accepted(fakeSubmitResponse(req, duplicate = received.size > 1))
            } else {
                CloudReviewSubmitResult.RetryableFailure
            }
        }
        val sync = CloudReviewSync(api, kv, owner = { "u-alice" }, clock = clock)

        val immediate = sync.submitOrQueue(
            reviewItemId = "rvi_111111111111",
            rating = CloudReviewRating.GOOD,
            clientReviewId = "rev_offline_001",
            reviewedAt = "2026-12-20T01:00:00Z",
        )
        assertFalse(immediate)
        assertEquals(1, sync.pendingCount())
        val queued = sync.pendingItems().single()
        assertEquals("rvi_111111111111", queued.reviewItemId)
        assertEquals(CloudReviewRating.GOOD, queued.rating)
        assertEquals("rev_offline_001", queued.clientReviewId)
        assertEquals("2026-12-20T01:00:00Z", queued.reviewedAt)

        // 联网后触发补传：携带同一个 clientReviewId 幂等提交，完成后清空队列。
        online = true
        val flush = sync.flush()
        assertEquals(CloudReviewFlushResult(synced = 1, rejected = 0, remaining = 0), flush)
        assertEquals(0, sync.pendingCount())
        assertEquals(2, received.size)
        assertEquals("rev_offline_001", received[1].clientReviewId)
        assertEquals("2026-12-20T01:00:00Z", received[1].reviewedAt)
    }

    @Test
    fun `永久拒绝409剔除坏项不阻塞后续合法项补传`() = runTest {
        val kv = MemoryCloudReviewKvStore()
        var phase = "offline"
        val api = FakeReviewCloudApi { req ->
            when {
                phase == "offline" -> CloudReviewSubmitResult.RetryableFailure
                req.clientReviewId == "rev_bad_conflict" -> CloudReviewSubmitResult.Rejected(409, "review_id_conflict")
                else -> CloudReviewSubmitResult.Accepted(fakeSubmitResponse(req))
            }
        }
        val sync = CloudReviewSync(api, kv, owner = { "u-alice" }, clock = clock)
        sync.submitOrQueue("rvi_111111111111", CloudReviewRating.AGAIN, clientReviewId = "rev_bad_conflict")
        sync.submitOrQueue("rvi_222222222222", CloudReviewRating.EASY, clientReviewId = "rev_good_002")
        assertEquals(2, sync.pendingCount())

        phase = "online"
        val flush = sync.flush()
        assertEquals(CloudReviewFlushResult(synced = 1, rejected = 1, remaining = 0), flush)
        assertEquals(0, sync.pendingCount())
    }

    @Test
    fun `按LocalOwner严格隔离队列且游客不入队`() = runTest {
        val kv = MemoryCloudReviewKvStore()
        var currentOwner = LocalOwner.GUEST
        val api = FakeReviewCloudApi { CloudReviewSubmitResult.RetryableFailure }
        val sync = CloudReviewSync(api, kv, owner = { currentOwner }, clock = clock)

        // 游客不入队
        assertFalse(sync.submitOrQueue("rvi_000000000001", CloudReviewRating.GOOD, clientReviewId = "rev_guest_001"))
        assertEquals(0, sync.pendingCount())

        // 账号 A 入队
        currentOwner = "u-alice"
        sync.submitOrQueue("rvi_aaaaaaaaaaaa", CloudReviewRating.HARD, clientReviewId = "rev_alice_001")
        assertEquals(1, sync.pendingCount())

        // 切到账号 B 看不到 A 的待补传记录
        currentOwner = "u-bob"
        assertEquals(0, sync.pendingCount())
        sync.submitOrQueue("rvi_bbbbbbbbbbbb", CloudReviewRating.GOOD, clientReviewId = "rev_bob_001")
        assertEquals(1, sync.pendingCount())

        // 切回账号 A 仍保留 A 的记录
        currentOwner = "u-alice"
        assertEquals(listOf("rev_alice_001"), sync.pendingItems().map { it.clientReviewId })
    }

    @Test
    fun `generateClientReviewId符合后端格式与长度规范`() {
        val pattern = Regex("^[A-Za-z0-9._:-]+$")
        val id1 = generateClientReviewId(1_766_200_000_000L, seq = 0)
        val id2 = generateClientReviewId(1_766_200_000_000L, seq = 1)
        assertTrue(id1.length in 8..64)
        assertTrue(pattern.matches(id1))
        assertTrue(id1 != id2)
    }

    private class FakeReviewCloudApi(
        private val onSubmit: suspend (SubmitCloudReviewRequestDto) -> CloudReviewSubmitResult,
    ) : CloudLearningApi by NoopCloudLearningApi {
        override suspend fun submitReviewDetailed(request: SubmitCloudReviewRequestDto): CloudReviewSubmitResult =
            onSubmit(request)
    }

    private fun fakeSubmitResponse(
        req: SubmitCloudReviewRequestDto,
        duplicate: Boolean = false,
    ): SubmitCloudReviewResponseDto = SubmitCloudReviewResponseDto(
        item = CloudReviewItemDto(id = req.reviewItemId, entryId = "ent_1"),
        log = CloudReviewLogDto(
            id = "rvl_1234567890ab",
            reviewItemId = req.reviewItemId,
            clientReviewId = req.clientReviewId,
            rating = req.rating,
        ),
        duplicate = duplicate,
    )
}
