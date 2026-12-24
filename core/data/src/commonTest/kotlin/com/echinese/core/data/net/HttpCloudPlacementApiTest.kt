package com.echinese.core.data.net

import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.placement.CloudPlacementAnswerInputDto
import com.echinese.core.data.placement.CloudPlacementBackgrounds
import com.echinese.core.data.placement.CloudPlacementClaimOutcome
import com.echinese.core.data.placement.CloudPlacementClaimRequestDto
import com.echinese.core.data.placement.CloudPlacementRouteRequestDto
import com.echinese.core.data.placement.CloudPlacementScoreRequestDto
import com.echinese.core.data.placement.PendingPlacementClaimStore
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** REQ-023：双维短摸底 8 个学习端端点 + PendingPlacementClaimStore 单测。 */
class HttpCloudPlacementApiTest {

    private val config = ApiConfig(baseUrl = "https://learn.example.test")
    private val userSession = Session(userId = "u-1", accessToken = "tok.sig")
    private val guestSession = Session(userId = "u-guest", guest = true, accessToken = "ignored")

    @Test
    fun active与media与route游客不带Bearer登录自动带Bearer且跳过题显式发null() = runTest {
        val seenAuths = mutableListOf<String?>()
        var routeBodyRaw = ""
        val api = HttpCloudPlacementApi(config, MockEngine { request ->
            seenAuths += request.headers[HttpHeaders.Authorization]
            when (request.url.encodedPath) {
                "/v1/learning/placement/active" -> {
                    assertEquals("zh", request.url.parameters["subject"])
                    respond(
                        content = ACTIVE_PACKAGE_JSON,
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders(),
                    )
                }
                "/v1/learning/placement/media/plc_000000000001/aud_1" -> {
                    assertEquals("bytes=0-3", request.headers[HttpHeaders.Range])
                    respond(
                        content = byteArrayOf(1, 2, 3, 4),
                        status = HttpStatusCode.PartialContent,
                        headers = Headers.build {
                            append(HttpHeaders.ContentType, "audio/mpeg")
                            append(HttpHeaders.ETag, "\"hash123\"")
                        },
                    )
                }
                "/v1/learning/placement/route" -> {
                    assertEquals(HttpMethod.Post, request.method)
                    routeBodyRaw = (request.body as TextContent).text
                    respond(
                        content = """{"routedBranch":"mid","stage1Summary":{"correctCount":2,"totalCount":4,"skippedCount":1,"accuracy":0.5}}""",
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders(),
                    )
                }
                else -> error("unexpected path ${request.url.encodedPath}")
            }
        })

        // 1. active（游客不带 Bearer）
        val activeRes = assertIs<CloudAiResult.Success<*>>(api.activePackage("zh", guestSession))
        val pkg = activeRes.value as com.echinese.core.data.placement.CloudPlacementPackageDto
        assertEquals("plc_000000000001", pkg.configId)
        assertEquals("p-route", pkg.routingPart.id)
        assertEquals("oral", pkg.sectionDimensions["s-1"])
        assertNull(seenAuths[0], "游客访问 /active 不应携带 Authorization")

        // 2. media URL 拼接 + Range 拉取
        assertEquals(
            "https://learn.example.test/v1/learning/placement/media/plc_000000000001/aud_1",
            api.mediaUrl("plc_000000000001", "aud_1"),
        )
        val mediaRes = assertIs<CloudAiResult.Success<*>>(
            api.fetchMedia("plc_000000000001", "aud_1", rangeHeader = "bytes=0-3"),
        )
        val media = mediaRes.value as com.echinese.core.data.placement.CloudPlacementMediaBytes
        assertEquals(206, media.status)
        assertEquals("\"hash123\"", media.etag)
        assertContentEquals(byteArrayOf(1, 2, 3, 4), media.bytes)

        // 3. route（登录态携带 Bearer，且跳过题必须显式含 response:null、未传 durationMs 则省略）
        val routeRes = assertIs<CloudAiResult.Success<*>>(
            api.route(
                request = CloudPlacementRouteRequestDto(
                    configId = "plc_000000000001",
                    heritageBackground = CloudPlacementBackgrounds.SOME_STUDY,
                    answers = listOf(
                        CloudPlacementAnswerInputDto(
                            questionId = "q-1",
                            skipped = false,
                            response = JsonPrimitive("opt-a"),
                            durationMs = 2400,
                        ),
                        CloudPlacementAnswerInputDto(
                            questionId = "q-2",
                            skipped = true,
                            response = JsonNull,
                        ),
                    ),
                ),
                session = userSession,
            ),
        )
        val routed = routeRes.value as com.echinese.core.data.placement.CloudPlacementRouteResponseDto
        assertEquals("mid", routed.routedBranch)
        assertEquals(1, routed.stage1Summary.skippedCount)
        assertEquals("Bearer tok.sig", seenAuths[2])

        val parsedBody = EJson.parseToJsonElement(routeBodyRaw).jsonObject
        val ansArr: JsonArray = parsedBody["answers"]!!.jsonArray
        val skippedObj: JsonObject = ansArr[1].jsonObject
        assertTrue(skippedObj["skipped"]!!.jsonPrimitive.boolean)
        assertTrue(skippedObj.containsKey("response"))
        assertEquals(JsonNull, skippedObj["response"])
        assertFalse(skippedObj.containsKey("durationMs"))
    }

    @Test
    fun score与claim与attempts与attemptDetail与diagnose全链路核对() = runTest {
        val seenRequests = mutableListOf<Triple<HttpMethod, String, String?>>()
        var diagnoseBody = ""
        val api = HttpCloudPlacementApi(config, MockEngine { request ->
            seenRequests += Triple(request.method, request.url.encodedPath, request.headers[HttpHeaders.Authorization])
            when (request.url.encodedPath) {
                "/v1/learning/placement/score" -> {
                    val isAuthed = request.headers[HttpHeaders.Authorization] != null
                    val body = if (isAuthed) SCORE_AUTHED_JSON else SCORE_GUEST_JSON
                    respond(body, HttpStatusCode.OK, jsonHeaders())
                }
                "/v1/learning/placement/claim" -> {
                    respond(CLAIM_RESPONSE_JSON, HttpStatusCode.OK, jsonHeaders())
                }
                "/v1/learning/placement/attempts" -> {
                    assertEquals("zh", request.url.parameters["subject"])
                    assertEquals("cur_1", request.url.parameters["cursor"])
                    assertEquals("5", request.url.parameters["limit"])
                    respond(ATTEMPTS_LIST_JSON, HttpStatusCode.OK, jsonHeaders())
                }
                "/v1/learning/placement/attempts/pla_000000000001" -> {
                    assertEquals("zh-Hans", request.url.parameters["locale"])
                    respond(ATTEMPT_DETAIL_JSON, HttpStatusCode.OK, jsonHeaders())
                }
                "/v1/learning/placement/attempts/pla_000000000001/diagnose" -> {
                    diagnoseBody = (request.body as TextContent).text
                    respond(DIAGNOSTIC_REPORT_JSON, HttpStatusCode.OK, jsonHeaders())
                }
                else -> error("unexpected path ${request.url.encodedPath}")
            }
        })

        // 4a. score（游客：不带 Bearer，拿到 guestClaimToken & aiLockedReason）
        val guestScore = assertIs<CloudAiResult.Success<*>>(
            api.score(
                CloudPlacementScoreRequestDto(
                    configId = "plc_000000000001",
                    clientAttemptId = "client-attempt-001",
                    heritageBackground = CloudPlacementBackgrounds.HERITAGE_ORAL,
                    routedBranch = "mid",
                    answers = listOf(CloudPlacementAnswerInputDto("q-1", false, JsonPrimitive("a"))),
                    locale = "id",
                ),
                session = null,
            ),
        ).value as com.echinese.core.data.placement.CloudPlacementScoreResponseDto
        assertNull(guestScore.attemptId)
        assertEquals("hmac_token_012345678901234567890123456789", guestScore.guestClaimToken)
        assertEquals("login_required", guestScore.aiLockedReason)
        assertNull(seenRequests[0].third)

        // 4b. score（登录态：带 Bearer，直接落库返回 pla_*）
        val authedScore = assertIs<CloudAiResult.Success<*>>(
            api.score(
                CloudPlacementScoreRequestDto(
                    configId = "plc_000000000001",
                    clientAttemptId = "client-attempt-002",
                    heritageBackground = CloudPlacementBackgrounds.SOME_STUDY,
                    routedBranch = "high",
                    answers = listOf(CloudPlacementAnswerInputDto("q-1", false, JsonPrimitive("a"))),
                    locale = "zh",
                ),
                session = userSession,
            ),
        ).value as com.echinese.core.data.placement.CloudPlacementScoreResponseDto
        assertEquals("pla_000000000001", authedScore.attemptId)
        assertNull(authedScore.guestClaimToken)
        assertEquals("Bearer tok.sig", seenRequests[1].third)

        // 5. claim（需 Bearer）
        val claimed = assertIs<CloudAiResult.Success<*>>(
            api.claim(
                userSession,
                CloudPlacementClaimRequestDto("client-attempt-001", "hmac_token_012345678901234567890123456789"),
            ),
        ).value as com.echinese.core.data.placement.CloudPlacementClaimResponseDto
        assertEquals("pla_000000000001", claimed.attemptId)
        assertTrue(claimed.claimed)

        // 6. attempts 列表（需 Bearer + subject/cursor/limit）
        val list = assertIs<CloudAiResult.Success<*>>(
            api.attempts(userSession, subject = "zh", cursor = "cur_1", limit = 5),
        ).value as com.echinese.core.data.placement.CloudPlacementAttemptListDto
        assertEquals(1, list.attempts.size)
        assertEquals("pla_000000000001", list.attempts.first().id)

        // 7. attemptDetail（需 Bearer + locale 归一化）
        val detail = assertIs<CloudAiResult.Success<*>>(
            api.attemptDetail(userSession, "pla_000000000001", locale = "zh"),
        ).value as com.echinese.core.data.placement.CloudPlacementAttemptDetailDto
        assertEquals("pla_000000000001", detail.attempt.id)
        assertEquals(1, detail.evidences.size)
        assertNotNull(detail.diagnosticReport)

        // 8. diagnose（需 Bearer + retryFailed 显式编码）
        val report = assertIs<CloudAiResult.Success<*>>(
            api.diagnose(userSession, "pla_000000000001", locale = "id", retryFailed = true),
        ).value as com.echinese.core.data.ai.CloudAiDiagnosticReportDto
        assertEquals("adr_000000000001", report.reportId)
        assertEquals("placement", report.sourceKind)
        val diagJson = EJson.parseToJsonElement(diagnoseBody).jsonObject
        assertEquals("id", diagJson["locale"]?.jsonPrimitive?.content)
        assertEquals(true, diagJson["retryFailed"]?.jsonPrimitive?.boolean)
    }

    @Test
    fun 需登录接口对游客与未登录直接拦截且PendingPlacementClaimStore幂等认领失败保留成功清除() = runTest {
        var calls = 0
        var shouldFail = true
        val api = HttpCloudPlacementApi(config, MockEngine { request ->
            calls++
            if (shouldFail) {
                throw IOException("offline")
            }
            respond(CLAIM_RESPONSE_JSON, HttpStatusCode.OK, jsonHeaders())
        })

        // 未登录直接本地返回 Unauthenticated 不发请求
        val unauth = assertIs<CloudAiResult.Failure>(api.attempts(guestSession))
        assertEquals(CloudAiErrorKind.Unauthenticated, unauth.error.kind)
        assertEquals(0, calls)

        // PendingPlacementClaimStore：保存 -> 游客跳过 -> 网络失败保留 -> 下次成功自动清除
        val store = PendingPlacementClaimStore(db = null, api = api)
        store.save(
            clientAttemptId = "client-attempt-001",
            claimToken = "hmac_token_012345678901234567890123456789",
            attemptId = null,
            savedAtMs = 1_000L,
        )
        assertNotNull(store.load())

        assertEquals(CloudPlacementClaimOutcome.Skipped, store.claimPendingIfAny(guestSession))
        assertEquals(0, calls)
        assertNotNull(store.load())

        val failed = assertIs<CloudPlacementClaimOutcome.Failed>(store.claimPendingIfAny(userSession))
        assertEquals(CloudAiErrorKind.Offline, failed.error.kind)
        assertEquals(1, calls)
        assertNotNull(store.load(), "失败必须保留以便下次重试")

        shouldFail = false
        val ok = assertIs<CloudPlacementClaimOutcome.Claimed>(store.claimPendingIfAny(userSession))
        assertEquals("pla_000000000001", ok.response.attemptId)
        assertNull(store.load(), "认领成功后应自动清除本地暂存")

        // 幂等再调用：本地已清空，不再发请求
        assertEquals(CloudPlacementClaimOutcome.None, store.claimPendingIfAny(userSession))
        assertEquals(2, calls)
    }

    @Test
    fun close关闭底层HttpClient() {
        val client = apiClient(config, MockEngine { respond("{}", HttpStatusCode.OK) })
        val api = HttpCloudPlacementApi(config, client)
        assertTrue(client.isActive)
        api.close()
        assertFalse(client.isActive)
    }

    private fun jsonHeaders(): Headers = Headers.build {
        append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
    }

    private companion object {
        const val ACTIVE_PACKAGE_JSON = """{
            "configId":"plc_000000000001",
            "subject":"zh",
            "title":{"en":"Quick Placement","id":"Tes Singkat"},
            "paperId":"paper-plc-1",
            "paperVersion":"1.0.0",
            "routingPart":{
                "id":"p-route",
                "title":{"en":"Stage 1"},
                "sections":[{
                    "id":"s-1",
                    "dimension":"oral",
                    "questions":[{
                        "id":"q-1",
                        "stem":{"instruction":{"key":"choose_one"}},
                        "materials":[],
                        "component":{"id":"c-1","type":"single-choice","version":1,"publicPayload":{"options":[]}}
                    }]
                }]
            },
            "branches":{
                "low":{"id":"p-low","title":{"en":"Low"},"sections":[]},
                "mid":{"id":"p-mid","title":{"en":"Mid"},"sections":[]},
                "high":{"id":"p-high","title":{"en":"High"},"sections":[]}
            },
            "sectionDimensions":{"s-1":"oral"},
            "mediaBasePath":"/v1/learning/placement/media/plc_000000000001",
            "media":[{"assetId":"aud_1","mimetype":"audio/mpeg","bytes":4096,"durationMs":3200}]
        }"""

        const val SCORE_GUEST_JSON = """{
            "attemptId":null,
            "configId":"plc_000000000001",
            "subject":"zh",
            "heritageBackground":"heritage_oral",
            "routedBranch":"mid",
            "oral":{"band":"L2","correctCount":5,"totalCount":6,"skippedCount":0,"accuracy":0.83},
            "literacy":{"band":"L1","correctCount":2,"totalCount":6,"skippedCount":1,"accuracy":0.33},
            "profileKind":"oral_ahead",
            "weakEntryIds":["ent_1"],
            "recommendedCourses":[{"courseId":"course-bridge","title":{"en":"Literacy Bridge"},"reasonCode":"literacy_bridge"}],
            "remedialLessons":[],
            "guestClaimToken":"hmac_token_012345678901234567890123456789",
            "aiLockedReason":"login_required",
            "completedAt":"2026-12-21T10:00:00Z"
        }"""

        const val SCORE_AUTHED_JSON = """{
            "attemptId":"pla_000000000001",
            "configId":"plc_000000000001",
            "subject":"zh",
            "heritageBackground":"some_study",
            "routedBranch":"high",
            "oral":{"band":"L2","correctCount":5,"totalCount":6,"skippedCount":0,"accuracy":0.83},
            "literacy":{"band":"L2","correctCount":4,"totalCount":6,"skippedCount":0,"accuracy":0.67},
            "profileKind":"balanced",
            "weakEntryIds":[],
            "recommendedCourses":[],
            "remedialLessons":[],
            "guestClaimToken":null,
            "aiLockedReason":null,
            "completedAt":"2026-12-21T10:00:00Z"
        }"""

        const val ATTEMPT_SUMMARY_JSON = """{
            "id":"pla_000000000001",
            "configId":"plc_000000000001",
            "subject":"zh",
            "paperId":"paper-plc-1",
            "paperVersion":"1.0.0",
            "heritageBackground":"heritage_oral",
            "routedBranch":"mid",
            "oral":{"band":"L2","correctCount":5,"totalCount":6,"skippedCount":0,"accuracy":0.83},
            "literacy":{"band":"L1","correctCount":2,"totalCount":6,"skippedCount":1,"accuracy":0.33},
            "profileKind":"oral_ahead",
            "weakEntryIds":["ent_1"],
            "recommendedCourseIds":["course-bridge"],
            "sourceMode":"guest_claimed",
            "completedAt":"2026-12-21T10:00:00Z",
            "createdAt":"2026-12-21T10:05:00Z"
        }"""

        const val CLAIM_RESPONSE_JSON = """{"attemptId":"pla_000000000001","claimed":true,"attempt":$ATTEMPT_SUMMARY_JSON}"""

        const val ATTEMPTS_LIST_JSON = """{"attempts":[$ATTEMPT_SUMMARY_JSON],"nextCursor":null}"""

        const val DIAGNOSTIC_REPORT_JSON = """{
            "reportId":"adr_000000000001",
            "sourceKind":"placement",
            "sourceId":"pla_000000000001",
            "locale":"id",
            "cached":false,
            "headline":"Lisan kuat, aksara perlu diperkuat",
            "summary":"Kemampuan mendengar sudah L2, fokus latihan membaca karakter dasar.",
            "strengths":["Pemahaman dialog harian"],
            "weaknesses":["Pengenalan karakter mirip"],
            "weakWords":[{"entryId":"ent_1","text":"请","pinyin":"qǐng","gloss":"silakan","tip":"Bedakan dengan 清"}],
            "actionSteps":["Latih 10 karakter per hari"],
            "remedialLessons":[{"courseId":"course-bridge","courseTitle":{"id":"Jembatan Aksara"},"lessonId":"l-1","lessonOrder":1,"lessonTitle":{"id":"Pelajaran 1"},"matchedEntryIds":["ent_1"]}],
            "disclaimerKey":"ai.practiceReferenceOnly",
            "generatedAt":"2026-12-21T10:06:00Z"
        }"""

        const val ATTEMPT_DETAIL_JSON = """{
            "attempt":$ATTEMPT_SUMMARY_JSON,
            "evidences":[{"questionId":"q-1","pointId":"pt-1","dimension":"literacy","outcome":"incorrect","skipped":false,"entryIds":["ent_1"]}],
            "recommendedCourses":[{"courseId":"course-bridge","title":{"id":"Jembatan Aksara"},"reasonCode":"literacy_bridge"}],
            "remedialLessons":[],
            "diagnosticReport":$DIAGNOSTIC_REPORT_JSON
        }"""
    }
}
