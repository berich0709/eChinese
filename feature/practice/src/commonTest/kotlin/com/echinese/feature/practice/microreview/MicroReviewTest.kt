package com.echinese.feature.practice.microreview

import com.echinese.core.data.api.MemoryAccount
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudRemedialLessonDto
import com.echinese.core.data.learning.CloudReviewIntervalPreviewDto
import com.echinese.core.data.learning.CloudReviewItemDto
import com.echinese.core.data.learning.CloudReviewKnowledgeDto
import com.echinese.core.data.learning.CloudReviewLogDto
import com.echinese.core.data.learning.CloudReviewPreviewsDto
import com.echinese.core.data.learning.CloudReviewQueueDto
import com.echinese.core.data.learning.CloudReviewQueueItemDto
import com.echinese.core.data.learning.CloudReviewRating
import com.echinese.core.data.learning.CloudReviewSubmitResult
import com.echinese.core.data.learning.CloudReviewSummaryDto
import com.echinese.core.data.learning.CloudReviewSync
import com.echinese.core.data.learning.MemoryCloudReviewKvStore
import com.echinese.core.data.learning.NoopCloudLearningApi
import com.echinese.core.data.learning.SubmitCloudReviewRequestDto
import com.echinese.core.data.learning.SubmitCloudReviewResponseDto
import com.echinese.core.data.study.RecallRatings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.Session
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.practice.studyroom.studyRoomRepositories
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MicroReviewTest {
    @Test
    fun microReviewStringsHaveThreeLanguageParity() {
        assertTrue(MicroReviewStrings.problems().isEmpty(), MicroReviewStrings.problems().joinToString())
    }

    @Test
    fun forgotRequeuesOnceAndCompletesCleanly() {
        val cards = listOf(
            MicroCard("w1", 1, "多少", "duōshao", LocalizedText(mapOf("zh" to "多少"))),
            MicroCard("w2", 1, "苹果", "píngguǒ", LocalizedText(mapOf("zh" to "苹果"))),
        )
        var s = MicroReviewState.of(cards)
        assertFalse(s.flipped)
        s = s.reveal()
        assertTrue(s.flipped)
        s = s.rate(MicroRating.Forgot)
        assertEquals(3, s.queue.size)
        assertEquals("w2", s.current?.pointId)
        s = s.reveal().rate(MicroRating.Known)
        assertEquals("w1", s.current?.pointId)
        assertTrue(s.current?.requeued == true)
        s = s.reveal().rate(MicroRating.Forgot) // 不重复无限入队
        assertTrue(s.finished)
        assertEquals(1, s.knownCount)
        assertEquals(2, s.forgotCount)
    }

    @Test
    fun `REQ-012 三档评分映射为RecallRatings且同毫秒不同seq不撞id`() {
        val card = MicroCard("W-1", 1, "多少", "duōshao", LocalizedText(mapOf("zh" to "多少")))
        val forgot = microReviewAttempt(card, MicroRating.Forgot, nowMs = 1_000L, seq = 0, source = "due")
        val vague = microReviewAttempt(card, MicroRating.Vague, nowMs = 1_000L, seq = 1, source = "due")
        val known = microReviewAttempt(card, MicroRating.Known, nowMs = 1_000L, seq = 2, source = "due")

        assertEquals(false, forgot.correct)
        assertEquals(JsonPrimitive(RecallRatings.AGAIN), forgot.response?.get(RecallRatings.KEY))
        assertEquals(true, vague.correct)
        assertEquals(JsonPrimitive(RecallRatings.HARD), vague.response?.get(RecallRatings.KEY))
        assertEquals(true, known.correct)
        assertEquals(JsonPrimitive(RecallRatings.GOOD), known.response?.get(RecallRatings.KEY))

        assertTrue(forgot.itemId.startsWith(RecallRatings.ITEM_PREFIX))
        assertEquals("micro:due", known.context.id)
        assertNotEquals(forgot.id, vague.id)
        assertNotEquals(vague.id, known.id)
    }

    @Test
    fun `REQ-022 已登录且云端有到期队列时优先展示云端卡片与4档间隔预览并自动补传离线队列`() = runTest {
        val repos = studyRoomRepositories().copy(
            account = MemoryAccount(Session(userId = "u-1", guest = false, accessToken = "tok.1")),
        )
        val submitted = mutableListOf<SubmitCloudReviewRequestDto>()
        val suspendedCalls = mutableListOf<Pair<String, Boolean>>()
        val kv = MemoryCloudReviewKvStore()
        var online = false

        val fakeApi = object : CloudLearningApi by NoopCloudLearningApi {
            override suspend fun reviewQueue(subject: String?, locale: String?, limit: Int): CloudReviewQueueDto? =
                if (online) {
                    CloudReviewQueueDto(
                        items = listOf(
                            CloudReviewQueueItemDto(
                                id = "rvi_cloud111111",
                                entryId = "ent_xiexie",
                                knowledge = CloudReviewKnowledgeDto(
                                    title = "谢谢",
                                    subtitle = "xièxie",
                                    category = "word",
                                    translations = mapOf("id" to "terima kasih", "en" to "thank you", "zh" to "感谢"),
                                ),
                                remedialLessons = listOf(
                                    CloudRemedialLessonDto(
                                        courseId = "cr_hsk1",
                                        lessonId = "ls_02",
                                        lessonOrder = 2,
                                        lessonTitle = mapOf("zh" to "礼貌用语", "en" to "Polite words"),
                                    ),
                                ),
                                previews = CloudReviewPreviewsDto(
                                    again = CloudReviewIntervalPreviewDto(scheduledDays = 0.0),
                                    hard = CloudReviewIntervalPreviewDto(scheduledDays = 1.0),
                                    good = CloudReviewIntervalPreviewDto(scheduledDays = 4.0),
                                    easy = CloudReviewIntervalPreviewDto(scheduledDays = 9.0),
                                ),
                                sourceFlags = listOf("lesson", "exam"),
                            ),
                            CloudReviewQueueItemDto(
                                id = "rvi_paused22222",
                                entryId = "ent_paused",
                                suspended = true,
                            ),
                        ),
                        summary = CloudReviewSummaryDto(dueCount = 1),
                    )
                } else {
                    null
                }

            override suspend fun submitReviewDetailed(request: SubmitCloudReviewRequestDto): CloudReviewSubmitResult {
                submitted += request
                return if (online) {
                    CloudReviewSubmitResult.Accepted(
                        SubmitCloudReviewResponseDto(
                            item = CloudReviewItemDto(id = request.reviewItemId),
                            log = CloudReviewLogDto(
                                id = "rvl_1",
                                reviewItemId = request.reviewItemId,
                                clientReviewId = request.clientReviewId,
                                rating = request.rating,
                            ),
                        ),
                    )
                } else {
                    CloudReviewSubmitResult.RetryableFailure
                }
            }

            override suspend fun setReviewItemSuspended(reviewItemId: String, suspended: Boolean): CloudReviewItemDto {
                suspendedCalls += reviewItemId to suspended
                return CloudReviewItemDto(id = reviewItemId, suspended = suspended)
            }
        }

        val sync = CloudReviewSync(fakeApi, kv, owner = { "u-1" }, clock = FakeClock(1_766_200_000_000L))
        // 先模拟离线评分入队
        assertFalse(sync.submitOrQueue("rvi_prev000001", CloudReviewRating.HARD, clientReviewId = "rev_pending_1"))
        assertEquals(1, sync.pendingCount())

        // 联网后打开微复习：自动补传离线记录并加载云端卡片（过滤已暂停卡）
        online = true
        val cards = loadMicroReviewCards(repos, "due", cloudLearning = fakeApi, cloudReviewSync = sync)
        assertEquals(0, sync.pendingCount(), "打开微复习应自动补传离线队列")
        assertEquals(1, cards.size)
        val card = cards.single()
        assertEquals("rvi_cloud111111", card.cloudReviewItemId)
        assertEquals("谢谢", card.hanzi)
        assertEquals("xièxie", card.pinyin)
        assertEquals("terima kasih", card.meaning["id"])
        assertEquals(2, card.cloudRemedialOrder)
        assertNotNull(card.cloudPreviews)

        val strings = Strings("zh", listOf(MicroReviewStrings))
        assertEquals("今天", formatCloudInterval(card.cloudPreviews?.again, "practice.micro.rate.forgot_sub", strings))
        assertEquals("明天", formatCloudInterval(card.cloudPreviews?.hard, "practice.micro.rate.vague_sub", strings))
        assertEquals("4 天后", formatCloudInterval(card.cloudPreviews?.good, "practice.micro.rate.known_sub", strings))
        assertEquals("9 天后", formatCloudInterval(card.cloudPreviews?.easy, "practice.micro.rate.easy_sub", strings))

        // 评分提交与暂停卡片
        assertTrue(submitMicroReviewCloud(card, MicroRating.Easy, 1_766_200_001_000L, 0, fakeApi, sync))
        assertEquals(CloudReviewRating.EASY, submitted.last().rating)
        assertTrue(suspendMicroReviewCloud(card, fakeApi))
        assertEquals(listOf("rvi_cloud111111" to true), suspendedCalls)

        val afterSuspend = MicroReviewState.of(cards).suspendCurrent()
        assertTrue(afterSuspend.finished)
    }

    @Test
    fun `REQ-022 游客或404离线或云端空队列时100%回退本地微复习队列`() = runTest {
        val guestRepos = studyRoomRepositories().copy(
            account = MemoryAccount(Session(userId = "u-guest", guest = true)),
        )
        var cloudCalled = false
        val probeApi = object : CloudLearningApi by NoopCloudLearningApi {
            override suspend fun reviewQueue(subject: String?, locale: String?, limit: Int): CloudReviewQueueDto? {
                cloudCalled = true
                return null
            }
        }
        val guestCards = loadMicroReviewCards(guestRepos, "due", cloudLearning = probeApi)
        assertFalse(cloudCalled, "游客不应请求云端队列")
        assertTrue(guestCards.isNotEmpty())
        assertTrue(guestCards.all { it.cloudReviewItemId == null })

        // 已登录但 404/离线返回 null → 回退本地
        val signedRepos = studyRoomRepositories().copy(
            account = MemoryAccount(Session(userId = "u-1", guest = false, accessToken = "tok")),
        )
        val fallbackCards = loadMicroReviewCards(signedRepos, "due", cloudLearning = probeApi)
        assertTrue(cloudCalled)
        assertTrue(fallbackCards.isNotEmpty())
        assertNull(fallbackCards.first().cloudReviewItemId)
    }
}
