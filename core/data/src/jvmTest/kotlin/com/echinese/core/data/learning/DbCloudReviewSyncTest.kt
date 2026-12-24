package com.echinese.core.data.learning

import com.echinese.core.data.db.withDatabase
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** REQ-022：CloudReviewSync 在真实 SQLite kv 表上的跨实例持久化、LocalOwner 隔离与补传清理。 */
class DbCloudReviewSyncTest {

    @Test
    fun `离线复习评分持久化进SQLite_kv并跨实例按owner隔离补传`() = withDatabase { db ->
        runTest {
            val clock = FakeClock(1_766_200_000_000L)
            val offlineApi = object : CloudLearningApi by NoopCloudLearningApi {
                override suspend fun submitReviewDetailed(request: SubmitCloudReviewRequestDto) =
                    CloudReviewSubmitResult.RetryableFailure
            }
            val firstInstance = CloudReviewSync(offlineApi, db, owner = { "u-alice" }, clock = clock)
            assertFalse(
                firstInstance.submitOrQueue(
                    reviewItemId = "rvi_sqlite123456",
                    rating = CloudReviewRating.HARD,
                    clientReviewId = "rev_sqlite_001",
                    reviewedAt = "2026-12-20T02:00:00Z",
                ),
            )

            // 模拟重启 App：重新构造实例指向同一个 SQLite 数据库
            val sent = mutableListOf<SubmitCloudReviewRequestDto>()
            val onlineApi = object : CloudLearningApi by NoopCloudLearningApi {
                override suspend fun submitReviewDetailed(request: SubmitCloudReviewRequestDto): CloudReviewSubmitResult {
                    sent += request
                    return CloudReviewSubmitResult.Accepted(
                        SubmitCloudReviewResponseDto(
                            item = CloudReviewItemDto(id = request.reviewItemId),
                            log = CloudReviewLogDto(
                                id = "rvl_sqlite123456",
                                reviewItemId = request.reviewItemId,
                                clientReviewId = request.clientReviewId,
                                rating = request.rating,
                            ),
                            duplicate = false,
                        ),
                    )
                }
            }
            val otherUser = CloudReviewSync(onlineApi, db, owner = { "u-bob" }, clock = clock)
            assertEquals(0, otherUser.pendingCount())

            val restarted = CloudReviewSync(onlineApi, db, owner = { "u-alice" }, clock = clock)
            assertEquals(1, restarted.pendingCount())
            val flush = restarted.flush()
            assertEquals(CloudReviewFlushResult(synced = 1, rejected = 0, remaining = 0), flush)
            assertEquals("rev_sqlite_001", sent.single().clientReviewId)
            assertNull(db.kvQueries.get("u/u-alice/${CloudReviewSync.KEY_PENDING_REVIEWS}").executeAsOneOrNull())
        }
    }
}
