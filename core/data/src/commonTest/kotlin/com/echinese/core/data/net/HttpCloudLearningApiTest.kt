package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.learning.CloudDailyGoalType
import com.echinese.core.data.learning.CloudLearnerGoal
import com.echinese.core.data.learning.CloudMistakeSourceKind
import com.echinese.core.data.learning.CloudMistakeStatus
import com.echinese.core.data.learning.CloudReviewRating
import com.echinese.core.data.learning.CloudReviewSubmitResult
import com.echinese.core.data.learning.SubmitCloudReviewRequestDto
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** REQ-022：HttpCloudLearningApi 全部 8 个接口的路径、方法、Bearer 鉴权、JSON 编解码与 404/离线降级。 */
class HttpCloudLearningApiTest {

    private val config = ApiConfig(baseUrl = "http://127.0.0.1:3000", origin = "http://127.0.0.1:5173")
    private val token = "tok.sig123"
    private val session = Session(userId = "u-1", accessToken = token)

    @Test
    fun `1_overview 带Bearer解析今日统计与7日足迹与偏好多字段且忽略未知字段`() = runTest {
        lateinit var seen: Captured
        val api = createApi { req ->
            seen = capture(req)
            jsonResponse(
                """
                {
                  "todayCompletedLessons": 2,
                  "todayStudyMinutes": 18,
                  "totalCompletedLessons": 11,
                  "activeDates7d": ["2026-12-19", "2026-12-20"],
                  "lastActiveAt": "2026-12-20T09:30:00.000Z",
                  "courses": [
                    {
                      "courseId": "cr_hsk1",
                      "startedLessons": 5,
                      "completedLessons": 3,
                      "lastLessonId": "ls_03",
                      "lastActivityAt": "2026-12-20T09:30:00.000Z"
                    }
                  ],
                  "preferences": {
                    "primaryGoal": "exam",
                    "pinnedCourseId": "cr_hsk1",
                    "selfAssessedLevel": "beginner",
                    "dailyGoalType": "minutes",
                    "dailyGoalTarget": 15,
                    "explanationLocale": "id",
                    "showTranslationByDefault": true,
                    "onboardingCompleted": true,
                    "updatedAt": "2026-12-20T08:00:00.000Z"
                  },
                  "latestPlacement": {
                    "attemptId": "pla_1234567890ab",
                    "subject": "zh",
                    "oralBand": "L1",
                    "literacyBand": "L0",
                    "profileKind": "oral_ahead",
                    "recommendedCourseIds": ["cr_hsk1"],
                    "completedAt": "2026-12-18T10:00:00.000Z"
                  },
                  "reviewSummary": {
                    "dueCount": 5,
                    "newCount": 2,
                    "learningCount": 1,
                    "reviewedToday": 3,
                    "dailyStreak": 4,
                    "nextDueAt": "2026-12-21T08:00:00.000Z"
                  },
                  "futureExtraField": "ignored"
                }
                """.trimIndent(),
            )
        }

        val dto = assertNotNull(api.overview())
        assertEquals(HttpMethod.Get, seen.method)
        assertEquals("http://127.0.0.1:3000/v1/learning/overview", seen.url)
        assertBearerOnly(seen)
        assertEquals(2, dto.todayCompletedLessons)
        assertEquals(18, dto.todayStudyMinutes)
        assertEquals(11, dto.totalCompletedLessons)
        assertEquals(listOf("2026-12-19", "2026-12-20"), dto.activeDates7d)
        assertEquals("cr_hsk1", dto.courses.single().courseId)
        assertEquals("exam", dto.preferences.primaryGoal)
        assertEquals(15, dto.preferences.dailyGoalTarget)
        assertEquals("oral_ahead", dto.latestPlacement?.profileKind)
        assertEquals(5, dto.reviewSummary?.dueCount)
        assertEquals(4, dto.reviewSummary?.dailyStreak)
    }

    @Test
    fun `2_updatePreferences 使用PUT仅发送非空字段并解析返回值`() = runTest {
        lateinit var seen: Captured
        val api = createApi { req ->
            seen = capture(req)
            jsonResponse(
                """
                {
                  "primaryGoal": "workplace",
                  "pinnedCourseId": "cr_biz1",
                  "selfAssessedLevel": null,
                  "dailyGoalType": "minutes",
                  "dailyGoalTarget": 20,
                  "explanationLocale": "en",
                  "showTranslationByDefault": true,
                  "onboardingCompleted": true,
                  "updatedAt": "2026-12-20T12:00:00.000Z"
                }
                """.trimIndent(),
            )
        }

        val updated = assertNotNull(
            api.updatePreferences(
                UpdateCloudPreferencesRequestDto(
                    primaryGoal = CloudLearnerGoal.WORKPLACE,
                    pinnedCourseId = "cr_biz1",
                    dailyGoalType = CloudDailyGoalType.MINUTES,
                    dailyGoalTarget = 20,
                    explanationLocale = "en",
                ),
            ),
        )

        assertEquals(HttpMethod.Put, seen.method)
        assertEquals("http://127.0.0.1:3000/v1/learning/preferences", seen.url)
        assertBearerOnly(seen)
        val body = seen.jsonBody()
        assertEquals("workplace", body["primaryGoal"]?.jsonPrimitive?.content)
        assertEquals("cr_biz1", body["pinnedCourseId"]?.jsonPrimitive?.content)
        assertEquals("minutes", body["dailyGoalType"]?.jsonPrimitive?.content)
        assertEquals(20, body["dailyGoalTarget"]?.jsonPrimitive?.int)
        assertEquals("en", body["explanationLocale"]?.jsonPrimitive?.content)
        assertFalse("selfAssessedLevel" in body, "未设置的可选字段不应序列化")
        assertFalse("onboardingCompleted" in body)
        assertEquals("workplace", updated.primaryGoal)
        assertEquals(20, updated.dailyGoalTarget)
    }

    @Test
    fun `3_mistakes 携带查询参数并解析三源错题列表与分页游标`() = runTest {
        lateinit var seen: Captured
        val api = createApi { req ->
            seen = capture(req)
            jsonResponse(
                """
                {
                  "items": [
                    {
                      "id": "mst_1234567890ab",
                      "subject": "zh",
                      "sourceKind": "exam",
                      "sourceRefId": "ex_hsk3",
                      "contentVersion": "1.0.0",
                      "lessonId": null,
                      "attemptId": "atm_001",
                      "questionId": "q_123456789012",
                      "pointId": "pt_001",
                      "entryIds": ["ent_01"],
                      "entrySummaries": [
                        {
                          "entryId": "ent_01",
                          "title": "虽然",
                          "subtitle": "suīrán",
                          "category": "word",
                          "translations": {"id": "meskipun", "en": "although"}
                        }
                      ],
                      "status": "active",
                      "wrongCount": 3,
                      "consecutiveCorrect": 0,
                      "lastOutcome": "incorrect",
                      "firstWrongAt": "2026-12-19T01:00:00.000Z",
                      "lastWrongAt": "2026-12-20T01:00:00.000Z",
                      "masteredAt": null,
                      "canAiExplain": true,
                      "canReviewDetail": true
                    }
                  ],
                  "nextCursor": "cur_next_1"
                }
                """.trimIndent(),
            )
        }

        val page = assertNotNull(
            api.mistakes(
                subject = "zh",
                sourceKind = CloudMistakeSourceKind.EXAM,
                status = CloudMistakeStatus.ACTIVE,
                courseId = "cr_hsk3",
                locale = "id",
                cursor = "cur_0",
                limit = 25,
            ),
        )

        assertEquals(HttpMethod.Get, seen.method)
        assertTrue(seen.url.startsWith("http://127.0.0.1:3000/v1/learning/mistakes?"))
        assertTrue("subject=zh" in seen.url)
        assertTrue("sourceKind=exam" in seen.url)
        assertTrue("status=active" in seen.url)
        assertTrue("courseId=cr_hsk3" in seen.url)
        assertTrue("locale=id" in seen.url)
        assertTrue("cursor=cur_0" in seen.url)
        assertTrue("limit=25" in seen.url)
        assertBearerOnly(seen)
        assertEquals("cur_next_1", page.nextCursor)
        val item = page.items.single()
        assertEquals("mst_1234567890ab", item.id)
        assertEquals("exam", item.sourceKind)
        assertEquals("虽然", item.entrySummaries.single().title)
        assertEquals("meskipun", item.entrySummaries.single().translations["id"])
        assertTrue(item.canAiExplain)
    }

    @Test
    fun `4_updateMistakeStatus 使用PATCH更新错题状态`() = runTest {
        lateinit var seen: Captured
        val api = createApi { req ->
            seen = capture(req)
            jsonResponse(
                """
                {
                  "mistake": {
                    "id": "mst_1234567890ab",
                    "subject": "zh",
                    "sourceKind": "lesson",
                    "sourceRefId": "cr_hsk1",
                    "contentVersion": "1.0.0",
                    "lessonId": "ls_01",
                    "attemptId": null,
                    "questionId": "q_01",
                    "pointId": "pt_01",
                    "entryIds": [],
                    "entrySummaries": [],
                    "status": "mastered",
                    "wrongCount": 1,
                    "consecutiveCorrect": 2,
                    "lastOutcome": "correct",
                    "firstWrongAt": "2026-12-19T01:00:00.000Z",
                    "lastWrongAt": "2026-12-19T01:00:00.000Z",
                    "masteredAt": "2026-12-20T05:00:00.000Z",
                    "canAiExplain": true,
                    "canReviewDetail": true
                  }
                }
                """.trimIndent(),
            )
        }

        val updated = assertNotNull(api.updateMistakeStatus("mst_1234567890ab", CloudMistakeStatus.MASTERED))

        assertEquals(HttpMethod.Patch, seen.method)
        assertEquals("http://127.0.0.1:3000/v1/learning/mistakes/mst_1234567890ab", seen.url)
        assertBearerOnly(seen)
        assertEquals("mastered", seen.jsonBody()["status"]?.jsonPrimitive?.content)
        assertEquals("mastered", updated.status)
        assertNotNull(updated.masteredAt)
    }

    @Test
    fun `5_reviewSummary 解析全部6项摘要指标`() = runTest {
        lateinit var seen: Captured
        val api = createApi { req ->
            seen = capture(req)
            jsonResponse(
                """
                {
                  "dueCount": 7,
                  "newCount": 3,
                  "learningCount": 2,
                  "reviewedToday": 4,
                  "dailyStreak": 6,
                  "nextDueAt": "2026-12-21T00:00:00.000Z"
                }
                """.trimIndent(),
            )
        }

        val summary = assertNotNull(api.reviewSummary(subject = "zh"))

        assertEquals(HttpMethod.Get, seen.method)
        assertEquals("http://127.0.0.1:3000/v1/learning/review/summary?subject=zh", seen.url)
        assertBearerOnly(seen)
        assertEquals(7, summary.dueCount)
        assertEquals(3, summary.newCount)
        assertEquals(2, summary.learningCount)
        assertEquals(4, summary.reviewedToday)
        assertEquals(6, summary.dailyStreak)
        assertEquals("2026-12-21T00:00:00.000Z", summary.nextDueAt)
    }

    @Test
    fun `6_reviewQueue 解析字词快照与补强课次与4档间隔预览`() = runTest {
        lateinit var seen: Captured
        val api = createApi { req ->
            seen = capture(req)
            jsonResponse(
                """
                {
                  "items": [
                    {
                      "id": "rvi_abcdef123456",
                      "subject": "zh",
                      "entryId": "ent_nihao",
                      "algorithm": "fsrs",
                      "algorithmVersion": "5",
                      "state": "review",
                      "dueAt": "2026-12-20T00:00:00.000Z",
                      "stability": 3.5,
                      "difficulty": 4.2,
                      "elapsedDays": 2.0,
                      "scheduledDays": 3.0,
                      "reps": 4,
                      "lapses": 1,
                      "lastReviewedAt": "2026-12-18T00:00:00.000Z",
                      "sourceFlags": ["lesson", "exam"],
                      "wrongCount": 2,
                      "suspended": false,
                      "knowledge": {
                        "title": "你好",
                        "subtitle": "nǐ hǎo",
                        "category": "word",
                        "translations": {"id": "halo", "en": "hello"}
                      },
                      "remedialLessons": [
                        {
                          "courseId": "cr_hsk1",
                          "courseTitle": {"zh": "HSK 1", "id": "HSK 1"},
                          "lessonId": "ls_01",
                          "lessonOrder": 1,
                          "lessonTitle": {"zh": "打招呼", "id": "Sapaan"},
                          "matchedEntryIds": ["ent_nihao"]
                        }
                      ],
                      "previews": {
                        "1": {"scheduledDays": 0.0, "dueAt": "2026-12-20T00:10:00.000Z"},
                        "2": {"scheduledDays": 1.0, "dueAt": "2026-12-21T00:00:00.000Z"},
                        "3": {"scheduledDays": 4.0, "dueAt": "2026-12-24T00:00:00.000Z"},
                        "4": {"scheduledDays": 9.0, "dueAt": "2026-12-29T00:00:00.000Z"}
                      }
                    }
                  ],
                  "summary": {
                    "dueCount": 1,
                    "newCount": 0,
                    "learningCount": 0,
                    "reviewedToday": 2,
                    "dailyStreak": 3,
                    "nextDueAt": null
                  }
                }
                """.trimIndent(),
            )
        }

        val queue = assertNotNull(api.reviewQueue(subject = "zh", locale = "id", limit = 8))

        assertEquals(HttpMethod.Get, seen.method)
        assertTrue(seen.url.startsWith("http://127.0.0.1:3000/v1/learning/review/queue?"))
        assertTrue("subject=zh" in seen.url)
        assertTrue("locale=id" in seen.url)
        assertTrue("limit=8" in seen.url)
        assertBearerOnly(seen)
        val item = queue.items.single()
        assertEquals("rvi_abcdef123456", item.id)
        assertEquals("你好", item.knowledge?.title)
        assertEquals("nǐ hǎo", item.knowledge?.subtitle)
        assertEquals("halo", item.knowledge?.translations?.get("id"))
        assertEquals(1, item.remedialLessons.single().lessonOrder)
        assertEquals(0.0, item.previews.again?.scheduledDays)
        assertEquals(1.0, item.previews.hard?.scheduledDays)
        assertEquals(4.0, item.previews.good?.scheduledDays)
        assertEquals(9.0, item.previews.easy?.scheduledDays)
        assertEquals(1, queue.summary.dueCount)
    }

    @Test
    fun `7_submitReview 发送幂等键并区分200与409和503`() = runTest {
        lateinit var seen: Captured
        val okApi = createApi { req ->
            seen = capture(req)
            jsonResponse(
                """
                {
                  "item": {
                    "id": "rvi_abcdef123456",
                    "subject": "zh",
                    "entryId": "ent_nihao",
                    "algorithm": "fsrs",
                    "algorithmVersion": "5",
                    "state": "review",
                    "dueAt": "2026-12-24T00:00:00.000Z",
                    "stability": 4.5,
                    "difficulty": 4.0,
                    "elapsedDays": 2.0,
                    "scheduledDays": 4.0,
                    "reps": 5,
                    "lapses": 1,
                    "lastReviewedAt": "2026-12-20T12:00:00.000Z",
                    "sourceFlags": ["lesson"],
                    "wrongCount": 1,
                    "suspended": false
                  },
                  "log": {
                    "id": "rvl_1234567890ab",
                    "reviewItemId": "rvi_abcdef123456",
                    "clientReviewId": "rev_1734700000_0_abcd1234",
                    "algorithm": "fsrs",
                    "algorithmVersion": "5",
                    "rating": 3,
                    "stateBefore": "review",
                    "stateAfter": "review",
                    "stabilityBefore": 3.5,
                    "stabilityAfter": 4.5,
                    "difficultyBefore": 4.2,
                    "difficultyAfter": 4.0,
                    "elapsedDays": 2.0,
                    "scheduledDays": 4.0,
                    "durationMs": 2500,
                    "reviewedAt": "2026-12-20T12:00:00.000Z",
                    "createdAt": "2026-12-20T12:00:01.000Z"
                  },
                  "duplicate": true
                }
                """.trimIndent(),
            )
        }
        val req = SubmitCloudReviewRequestDto(
            clientReviewId = "rev_1734700000_0_abcd1234",
            reviewItemId = "rvi_abcdef123456",
            rating = CloudReviewRating.GOOD,
            durationMs = 2500L,
            reviewedAt = "2026-12-20T12:00:00Z",
        )

        val resp = assertNotNull(okApi.submitReview(req))
        assertEquals(HttpMethod.Post, seen.method)
        assertEquals("http://127.0.0.1:3000/v1/learning/review/submit", seen.url)
        assertBearerOnly(seen)
        val body = seen.jsonBody()
        assertEquals("rev_1734700000_0_abcd1234", body["clientReviewId"]?.jsonPrimitive?.content)
        assertEquals("rvi_abcdef123456", body["reviewItemId"]?.jsonPrimitive?.content)
        assertEquals(3, body["rating"]?.jsonPrimitive?.int)
        assertEquals(2500, body["durationMs"]?.jsonPrimitive?.int)
        assertEquals("2026-12-20T12:00:00Z", body["reviewedAt"]?.jsonPrimitive?.content)
        assertTrue(resp.duplicate)
        assertEquals("rvl_1234567890ab", resp.log.id)

        val conflictApi = createApi {
            problem(
                HttpStatusCode.Conflict,
                """{"status":409,"code":"review_id_conflict"}""",
            )
        }
        val rejected = assertIs<CloudReviewSubmitResult.Rejected>(conflictApi.submitReviewDetailed(req))
        assertEquals(409, rejected.status)
        assertEquals("review_id_conflict", rejected.code)

        val outageApi = createApi { respond("unavailable", HttpStatusCode.ServiceUnavailable) }
        assertEquals(CloudReviewSubmitResult.RetryableFailure, outageApi.submitReviewDetailed(req))
    }

    @Test
    fun `8_setReviewItemSuspended 使用PATCH正确序列化true和false`() = runTest {
        val seen = mutableListOf<Captured>()
        val api = createApi { req ->
            val captured = capture(req)
            seen += captured
            val suspended = captured.jsonBody()["suspended"]?.jsonPrimitive?.boolean == true
            jsonResponse(
                """
                {
                  "item": {
                    "id": "rvi_abcdef123456",
                    "subject": "zh",
                    "entryId": "ent_nihao",
                    "algorithm": "fsrs",
                    "algorithmVersion": "5",
                    "state": "review",
                    "dueAt": "2026-12-24T00:00:00.000Z",
                    "stability": 4.5,
                    "difficulty": 4.0,
                    "elapsedDays": 0.0,
                    "scheduledDays": 4.0,
                    "reps": 1,
                    "lapses": 0,
                    "lastReviewedAt": null,
                    "sourceFlags": ["lesson"],
                    "wrongCount": 1,
                    "suspended": $suspended
                  }
                }
                """.trimIndent(),
            )
        }

        val paused = assertNotNull(api.setReviewItemSuspended("rvi_abcdef123456", suspended = true))
        val resumed = assertNotNull(api.setReviewItemSuspended("rvi_abcdef123456", suspended = false))

        assertTrue(paused.suspended)
        assertFalse(resumed.suspended)
        assertEquals(2, seen.size)
        assertEquals(HttpMethod.Patch, seen[0].method)
        assertEquals("http://127.0.0.1:3000/v1/learning/review/items/rvi_abcdef123456", seen[0].url)
        assertBearerOnly(seen[0])
        assertEquals(true, seen[0].jsonBody()["suspended"]?.jsonPrimitive?.boolean)
        assertEquals(false, seen[1].jsonBody()["suspended"]?.jsonPrimitive?.boolean)
    }

    @Test
    fun `未登录与游客不发请求且全部接口返回null`() = runTest {
        var calls = 0
        val guestSession = Session(userId = "u-guest", guest = true, accessToken = token)
        val guestApi = HttpCloudLearningApi(config, { guestSession }, MockEngine {
            calls++
            jsonResponse("{}")
        })
        val anonApi = HttpCloudLearningApi(config, { null }, MockEngine {
            calls++
            jsonResponse("{}")
        })

        assertNull(guestApi.overview())
        assertNull(guestApi.updatePreferences(UpdateCloudPreferencesRequestDto(dailyGoalTarget = 10)))
        assertNull(guestApi.mistakes())
        assertNull(guestApi.updateMistakeStatus("mst_1234567890ab", CloudMistakeStatus.MASTERED))
        assertNull(guestApi.reviewSummary())
        assertNull(guestApi.reviewQueue())
        assertNull(guestApi.submitReview(SubmitCloudReviewRequestDto("rev_12345678", "rvi_abcdef123456", 3)))
        assertNull(guestApi.setReviewItemSuspended("rvi_abcdef123456", true))
        assertNull(anonApi.overview())
        assertEquals(0, calls)
    }

    @Test
    fun `404与离线IOException均优雅降级为null且close关闭底层客户端`() = runTest {
        val notFoundApi = createApi {
            problem(HttpStatusCode.NotFound, """{"status":404,"code":"not_found"}""")
        }
        assertNull(notFoundApi.overview())
        assertNull(notFoundApi.updatePreferences(UpdateCloudPreferencesRequestDto(explanationLocale = "zh")))
        assertNull(notFoundApi.mistakes())
        assertNull(notFoundApi.updateMistakeStatus("mst_1234567890ab", CloudMistakeStatus.ARCHIVED))
        assertNull(notFoundApi.reviewSummary())
        assertNull(notFoundApi.reviewQueue())
        assertNull(notFoundApi.submitReview(SubmitCloudReviewRequestDto("rev_12345678", "rvi_abcdef123456", 2)))
        assertNull(notFoundApi.setReviewItemSuspended("rvi_abcdef123456", true))

        val offlineApi = createApi { throw IOException("offline") }
        assertNull(offlineApi.overview())
        assertNull(offlineApi.mistakes())
        assertNull(offlineApi.reviewSummary())
        assertNull(offlineApi.reviewQueue())
        assertEquals(
            CloudReviewSubmitResult.RetryableFailure,
            offlineApi.submitReviewDetailed(SubmitCloudReviewRequestDto("rev_12345678", "rvi_abcdef123456", 3)),
        )

        val client = apiClient(config, MockEngine { jsonResponse("{}") })
        val closeable = HttpCloudLearningApi(config, { session }, client)
        assertTrue(client.isActive)
        closeable.close()
        assertFalse(client.isActive)
    }

    @Test
    fun `旧Cookie形态凭证自动转为Bearer头且不带Cookie和Origin`() = runTest {
        lateinit var seen: Captured
        val legacy = Session(userId = "u-1", accessToken = "__Secure-learn.session_token=x%2By%3D")
        val api = HttpCloudLearningApi(config, { legacy }, MockEngine { req ->
            seen = capture(req)
            jsonResponse("""{"dueCount":0,"newCount":0,"learningCount":0,"reviewedToday":0,"dailyStreak":0,"nextDueAt":null}""")
        })

        assertNotNull(api.reviewSummary())
        assertEquals("Bearer x+y=", seen.headers[HttpHeaders.Authorization])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Origin])
    }

    // ---- helpers ----

    private fun createApi(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): HttpCloudLearningApi = HttpCloudLearningApi(config, { session }, MockEngine(handler))

    private fun assertBearerOnly(captured: Captured) {
        assertEquals("Bearer $token", captured.headers[HttpHeaders.Authorization])
        assertNull(captured.headers[HttpHeaders.Cookie])
        assertNull(captured.headers[HttpHeaders.Origin])
    }

    private suspend fun capture(request: HttpRequestData): Captured = Captured(
        method = request.method,
        url = request.url.toString(),
        headers = request.headers,
        body = request.body.toByteArray().decodeToString(),
    )

    private fun MockRequestHandleScope.jsonResponse(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ): HttpResponseData = respond(
        content = body,
        status = status,
        headers = Headers.build {
            append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        },
    )

    private fun MockRequestHandleScope.problem(status: HttpStatusCode, body: String): HttpResponseData =
        respond(
            content = body,
            status = status,
            headers = Headers.build {
                append(HttpHeaders.ContentType, ContentType("application", "problem+json").toString())
            },
        )

    private fun Captured.jsonBody(): JsonObject = EJson.parseToJsonElement(body).jsonObject

    private data class Captured(
        val method: HttpMethod,
        val url: String,
        val headers: Headers,
        val body: String,
    )
}
