package com.echinese.core.data.net

import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.CloudAiExplainChips
import com.echinese.core.data.ai.CloudAiQuestionExplainRequest
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** REQ-024：C 端真实 AI（quota / question-explain / exam-diagnostics）+ 403/404/429/离线优雅降级单测。 */
class HttpCloudLearningAiApiTest {

    private val config = ApiConfig(baseUrl = "https://learn.example.test")
    private val session = Session(userId = "u-1", accessToken = "tok.sig")
    private val guest = Session(userId = "u-guest", guest = true, accessToken = "ignored")

    @Test
    fun quota与questionExplain双分支与examDiagnostics契约完整核对() = runTest {
        var lessonExplainBody = ""
        var examExplainBody = ""
        var examDiagBody = ""
        val api = HttpCloudLearningAiApi(config, MockEngine { request ->
            assertEquals("Bearer tok.sig", request.headers[HttpHeaders.Authorization])
            when (request.url.encodedPath) {
                "/v1/learning/ai/quota" -> {
                    assertEquals(HttpMethod.Get, request.method)
                    respond(QUOTA_JSON, HttpStatusCode.OK, jsonHeaders())
                }
                "/v1/learning/ai/question-explain" -> {
                    assertEquals(HttpMethod.Post, request.method)
                    val raw = (request.body as TextContent).text
                    if (raw.contains("lesson_question")) {
                        lessonExplainBody = raw
                    } else {
                        examExplainBody = raw
                    }
                    respond(EXPLAIN_JSON, HttpStatusCode.OK, jsonHeaders())
                }
                "/v1/learning/ai/exam-diagnostics/att-99" -> {
                    assertEquals(HttpMethod.Post, request.method)
                    examDiagBody = (request.body as TextContent).text
                    respond(EXAM_DIAG_JSON, HttpStatusCode.OK, jsonHeaders())
                }
                else -> error("unexpected ${request.url.encodedPath}")
            }
        })

        // 1. GET /v1/learning/ai/quota
        val quota = assertIs<CloudAiResult.Success<*>>(api.quota(session))
            .value as com.echinese.core.data.ai.CloudAiQuotaResponseDto
        assertEquals(20, quota.quota.dailyLimit)
        assertEquals(17, quota.quota.remaining)
        assertTrue(quota.scenarios.questionExplain)
        assertTrue(quota.scenarios.examDiagnose)

        // 2a. POST /v1/learning/ai/question-explain (lesson_question)
        val lessonRes = assertIs<CloudAiResult.Success<*>>(
            api.explainQuestion(
                session,
                CloudAiQuestionExplainRequest.LessonQuestion(
                    courseId = "hsk3-course",
                    contentVersion = "1.2.0",
                    lessonId = "lesson-1",
                    questionId = "q-101",
                    pointId = null,
                    userResponse = JsonPrimitive("opt-b"),
                    locale = "zh",
                    chipId = CloudAiExplainChips.WHY_WRONG,
                ),
            ),
        ).value as com.echinese.core.data.ai.CloudAiQuestionExplainResponseDto
        assertEquals("why_wrong", lessonRes.chipId)
        assertEquals(16, lessonRes.quota.remaining)
        assertEquals(1, lessonRes.examples.size)
        val lessonObj = EJson.parseToJsonElement(lessonExplainBody).jsonObject
        assertEquals("lesson_question", lessonObj["sourceKind"]?.jsonPrimitive?.content)
        assertEquals("zh-Hans", lessonObj["locale"]?.jsonPrimitive?.content)
        assertFalse(lessonObj.containsKey("pointId"), "null 可选字段不能发送给 z.strictObject")

        // 2b. POST /v1/learning/ai/question-explain (exam_review)
        assertIs<CloudAiResult.Success<*>>(
            api.explainQuestion(
                session,
                CloudAiQuestionExplainRequest.ExamReview(
                    attemptId = "att-99",
                    questionId = "q-12",
                    pointId = "pt-1",
                    locale = "id",
                    chipId = CloudAiExplainChips.WORD_BREAKDOWN,
                ),
            ),
        )
        val examObj = EJson.parseToJsonElement(examExplainBody).jsonObject
        assertEquals("exam_review", examObj["sourceKind"]?.jsonPrimitive?.content)
        assertEquals("att-99", examObj["attemptId"]?.jsonPrimitive?.content)
        assertEquals("pt-1", examObj["pointId"]?.jsonPrimitive?.content)
        assertFalse(examObj.containsKey("userResponse"))

        // 3. POST /v1/learning/ai/exam-diagnostics/{attemptId}
        val diag = assertIs<CloudAiResult.Success<*>>(
            api.examDiagnostics(session, "att-99", locale = "id", retryFailed = false),
        ).value as com.echinese.core.data.ai.CloudAiDiagnosticReportDto
        assertEquals("adr_000000000002", diag.reportId)
        assertEquals("exam", diag.sourceKind)
        val diagObj = EJson.parseToJsonElement(examDiagBody).jsonObject
        assertEquals("id", diagObj["locale"]?.jsonPrimitive?.content)
        assertEquals(false, diagObj["retryFailed"]?.jsonPrimitive?.boolean)
    }

    @Test
    fun 覆盖403邮箱未验404未部署429配额耗尽429限流与离线优雅降级() = runTest {
        val cases = listOf(
            Triple(HttpStatusCode.Forbidden, """{"code":"email_verification_required"}""", CloudAiErrorKind.EmailVerificationRequired),
            Triple(HttpStatusCode.Forbidden, """{"code":"contact_verification_required"}""", CloudAiErrorKind.EmailVerificationRequired),
            Triple(HttpStatusCode.Forbidden, """{"code":"forbidden"}""", CloudAiErrorKind.Forbidden),
            Triple(HttpStatusCode.NotFound, """{"code":"not_found"}""", CloudAiErrorKind.NotFound),
            Triple(HttpStatusCode.Conflict, """{"code":"attempt_not_finalized"}""", CloudAiErrorKind.Conflict),
            Triple(HttpStatusCode.UnprocessableEntity, """{"code":"question_explain_unsupported"}""", CloudAiErrorKind.Unsupported),
            Triple(HttpStatusCode.TooManyRequests, """{"code":"learning_ai_quota_exceeded"}""", CloudAiErrorKind.QuotaExceeded),
            Triple(HttpStatusCode.TooManyRequests, """{"code":"ai_rate_limited"}""", CloudAiErrorKind.RateLimited),
            Triple(HttpStatusCode.BadGateway, """{"code":"ai_upstream_failed"}""", CloudAiErrorKind.Unavailable),
        )
        for ((status, body, expectedKind) in cases) {
            val api = HttpCloudLearningAiApi(config, MockEngine {
                respond(body, status, jsonHeaders())
            })
            val res = assertIs<CloudAiResult.Failure>(api.examDiagnostics(session, "att-1", "en"))
            assertEquals(expectedKind, res.error.kind, "HTTP ${status.value} body=$body")
        }

        // 离线 IOException
        val offlineApi = HttpCloudLearningAiApi(config, MockEngine { throw IOException("no route") })
        val offlineRes = assertIs<CloudAiResult.Failure>(offlineApi.quota(session))
        assertEquals(CloudAiErrorKind.Offline, offlineRes.error.kind)

        // 游客不发请求直接返回 Unauthenticated
        var calls = 0
        val guestCheckApi = HttpCloudLearningAiApi(config, MockEngine {
            calls++
            respond(QUOTA_JSON, HttpStatusCode.OK, jsonHeaders())
        })
        val unauth = assertIs<CloudAiResult.Failure>(guestCheckApi.quota(guest))
        assertEquals(CloudAiErrorKind.Unauthenticated, unauth.error.kind)
        assertEquals(0, calls)
    }

    @Test
    fun close关闭底层HttpClient() {
        val client = apiClient(config, MockEngine { respond("{}", HttpStatusCode.OK) })
        val api = HttpCloudLearningAiApi(config, client)
        assertTrue(client.isActive)
        api.close()
        assertFalse(client.isActive)
    }

    private fun jsonHeaders(): Headers = Headers.build {
        append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
    }

    private companion object {
        const val QUOTA_JSON = """{
            "quota":{"dailyLimit":20,"used":3,"remaining":17,"resetAt":"2026-12-22T00:00:00Z"},
            "scenarios":{"placementDiagnose":true,"examDiagnose":true,"questionExplain":true}
        }"""

        const val EXPLAIN_JSON = """{
            "chipId":"why_wrong",
            "locale":"zh-Hans",
            "cached":false,
            "headline":"把「了」和「过」混淆了",
            "explanation":"「了」表示动作完成，「过」强调曾经经历。",
            "examples":[{"hanzi":"我去过北京。","pinyin":"Wǒ qù guo Běijīng.","translation":"I have been to Beijing."}],
            "wordBreakdown":[{"word":"去过","pinyin":"qù guo","meaning":"曾经去过"}],
            "grammarWatchout":"印尼语 sudah 常误译为「过」",
            "remedialLessons":[],
            "quota":{"dailyLimit":20,"used":4,"remaining":16,"resetAt":"2026-12-22T00:00:00Z"},
            "disclaimerKey":"ai.practiceReferenceOnly"
        }"""

        const val EXAM_DIAG_JSON = """{
            "reportId":"adr_000000000002",
            "sourceKind":"exam",
            "sourceId":"att-99",
            "locale":"id",
            "cached":true,
            "headline":"Mendengar stabil, bacaan panjang perlu ditingkatkan",
            "summary":"Skor keseluruhan mendekati batas lulus.",
            "strengths":["Dialog singkat"],
            "weaknesses":["Soal bacaan panjang"],
            "weakWords":[{"entryId":"ent_2","text":"虽然","pinyin":"suīrán","tip":"Pasangkan dengan 但是"}],
            "actionSteps":["Latih 2 teks pendek tiap hari"],
            "remedialLessons":[],
            "disclaimerKey":"ai.practiceReferenceOnly",
            "generatedAt":"2026-12-21T12:00:00Z"
        }"""
    }
}
