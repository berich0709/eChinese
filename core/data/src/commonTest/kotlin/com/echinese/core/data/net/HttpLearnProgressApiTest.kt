package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.content.PerfLog
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import com.echinese.core.model.learn.LearnEvent
import com.echinese.core.model.learn.LearnEventResult
import com.echinese.core.model.learn.LearnEventType
import com.echinese.core.model.learn.LearnScorePoint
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
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 后端学习记录接口（CT-3 ①，REQ-001 切换 Bearer）：Bearer 带法与旧 Cookie 兼容、事件信封、
 * 200 / 409 / 422 / 401、进度 ISO → 毫秒与 404。
 */
class HttpLearnProgressApiTest {

    private val config = ApiConfig(baseUrl = "http://127.0.0.1:3000", origin = "http://127.0.0.1:5173")
    private val token = "tok.sig"
    private val session = Session(userId = "u-1", accessToken = token)

    private fun event(id: String = "e-1"): LearnEvent = LearnEvent(
        eventId = id,
        courseId = "cr_a",
        lessonId = "ls_a",
        contentVersion = "0.1.0",
        occurredAt = "2026-12-09T01:02:03Z",
        type = LearnEventType.ACTIVITY_ANSWERED,
        questionId = "q_h1l1q1000000",
        points = listOf(LearnScorePoint("ci_h1l1q1a00000", "correct", 1.0, 1.0)),
        durationMs = 1234,
    )

    @Test
    fun 上报200返回accepted和duplicates并带Bearer与后端信封不带Origin和Cookie() = runTest {
        lateinit var seen: Captured
        val api = createApi { request ->
            seen = capture(request)
            jsonResponse(
                """{"accepted":["e-1"],"duplicates":["e-2"],"serverTime":"2026-12-09T01:02:04Z"}""",
            )
        }

        val result = api.sendEvents(listOf(event()))

        assertEquals(listOf("e-1"), result.accepted)
        assertEquals(listOf("e-2"), result.duplicates)
        assertTrue(result.rejected.isEmpty())
        assertEquals(HttpMethod.Post, seen.method)
        assertEquals("http://127.0.0.1:3000/v1/learning/events/batch", seen.url)
        assertEquals("Bearer $token", seen.headers[HttpHeaders.Authorization])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Origin])
        val body = seen.jsonBody()
        val sent = body["events"]!!.jsonArray.single().jsonObject
        assertEquals(2, sent["schemaVersion"]?.jsonPrimitive?.content?.toInt())
        assertEquals("e-1", sent["eventId"]?.jsonPrimitive?.content)
        assertEquals("cr_a", sent["courseId"]?.jsonPrimitive?.content)
        assertEquals("ls_a", sent["lessonId"]?.jsonPrimitive?.content)
        assertEquals("0.1.0", sent["contentVersion"]?.jsonPrimitive?.content)
        assertEquals("2026-12-09T01:02:03Z", sent["occurredAt"]?.jsonPrimitive?.content)
        assertEquals("activity_answered", sent["eventType"]?.jsonPrimitive?.content)
        val payload = sent["payload"]!!.jsonObject
        assertEquals("q_h1l1q1000000", payload["questionId"]?.jsonPrimitive?.content)
        assertTrue("outcome" !in payload, "作答事件 v2 不再发 outcome")
        val point = payload["points"]!!.jsonArray.single().jsonObject
        assertEquals("ci_h1l1q1a00000", point["pointId"]?.jsonPrimitive?.content)
        assertEquals("correct", point["outcome"]?.jsonPrimitive?.content)
        assertEquals("1.0", point["score"]?.jsonPrimitive?.content)
        assertEquals("1.0", point["maxScore"]?.jsonPrimitive?.content)
        assertEquals("1234", payload["durationMs"]?.jsonPrimitive?.content)
    }

    @Test
    fun 开始课和完成课的payload是空对象() = runTest {
        lateinit var seen: Captured
        val api = createApi { request ->
            seen = capture(request)
            jsonResponse("""{"accepted":["e-1","e-2"],"duplicates":[],"serverTime":"2026-12-09T01:02:04Z"}""")
        }

        api.sendEvents(
            listOf(
                event("e-1").copy(
                    type = LearnEventType.LESSON_STARTED,
                    questionId = null,
                    points = emptyList(),
                    durationMs = null,
                ),
                event("e-2").copy(
                    type = LearnEventType.LESSON_COMPLETED,
                    questionId = null,
                    points = emptyList(),
                    durationMs = null,
                ),
            ),
        )

        val events = seen.jsonBody()["events"]!!.jsonArray
        assertEquals(1, events[0].jsonObject["schemaVersion"]?.jsonPrimitive?.content?.toInt())
        assertEquals(1, events[1].jsonObject["schemaVersion"]?.jsonPrimitive?.content?.toInt())
        assertEquals("lesson_started", events[0].jsonObject["eventType"]?.jsonPrimitive?.content)
        assertTrue(events[0].jsonObject["payload"]!!.jsonObject.isEmpty())
        assertEquals("lesson_completed", events[1].jsonObject["eventType"]?.jsonPrimitive?.content)
        assertTrue(events[1].jsonObject["payload"]!!.jsonObject.isEmpty())
    }

    @Test
    fun 冲突状态把errors里的eventId放进rejected() = runTest {
        val api = createApi {
            problem(
                HttpStatusCode.Conflict,
                """{"type":"about:blank","title":"Conflict","status":409,"code":"event_id_conflict",""" +
                    """"errors":[{"code":"event_id_conflict","eventId":"e-1","index":0},""" +
                    """{"code":"event_id_conflict","eventId":"e-2","index":1}]}""",
            )
        }

        val result = api.sendEvents(listOf(event("e-1"), event("e-2")))

        assertEquals(LearnEventResult(rejected = listOf("e-1", "e-2")), result)
    }

    @Test
    fun 校验失败状态把errors里的eventId放进rejected() = runTest {
        val api = createApi {
            problem(
                HttpStatusCode.UnprocessableEntity,
                """{"type":"about:blank","title":"Unprocessable Entity","status":422,"code":"validation_failed",""" +
                    """"errors":[{"code":"question_not_found","eventId":"e-1"},{"code":"invalid_event","message":"bad"}]}""",
            )
        }

        val result = api.sendEvents(listOf(event("e-1")))

        assertEquals(listOf("e-1"), result.rejected)
        assertTrue(result.accepted.isEmpty())
        assertTrue(result.duplicates.isEmpty())
    }

    @Test
    fun 逐计分点不存在时422里的eventId按errors剔除() = runTest {
        val api = createApi {
            problem(
                HttpStatusCode.UnprocessableEntity,
                """{"type":"about:blank","title":"Unprocessable Entity","status":422,"code":"validation_failed",""" +
                    """"errors":[{"code":"point_not_found","eventId":"e-bad","path":"points.0.pointId"}, """ +
                    """{"code":"point_not_found","eventId":"e-bad2","path":"points.0.pointId"}]}""",
            )
        }

        val result = api.sendEvents(listOf(event("e-bad"), event("e-bad2")))

        assertEquals(listOf("e-bad", "e-bad2"), result.rejected)
        assertTrue(result.accepted.isEmpty())
        assertTrue(result.duplicates.isEmpty())
    }

    @Test
    fun 被拒事件逐条记eventId和后端code() = runTest {
        val logs = mutableListOf<String>()
        val api = createApi(
            perf = PerfLog { logs += it },
        ) {
            problem(
                HttpStatusCode.UnprocessableEntity,
                """{"type":"about:blank","title":"Unprocessable Entity","status":422,"code":"validation_failed",""" +
                    """"errors":[{"code":"point_not_found","eventId":"e-1","path":"points.0.pointId"},""" +
                    """{"code":"question_not_found","eventId":"e-2"}]}""",
            )
        }

        api.sendEvents(listOf(event("e-1"), event("e-2")))

        assertEquals(
            listOf(
                "learn upload rejected e-1 point_not_found",
                "learn upload rejected e-2 question_not_found",
            ),
            logs,
        )
    }

    @Test
    fun 未授权状态抛未登录() = runTest {
        val api = createApi {
            problem(
                HttpStatusCode.Unauthorized,
                """{"type":"about:blank","title":"Unauthorized","status":401,"code":"unauthenticated"}""",
            )
        }

        val error = assertFailsWith<AuthException> { api.sendEvents(listOf(event())) }

        assertEquals(AuthError.Unauthenticated, error.error)
        assertEquals("unauthenticated", error.code)
    }

    @Test
    fun 没有登录时不发请求() = runTest {
        var calls = 0
        val api = HttpLearnProgressApi(config, { null }, MockEngine {
            calls++
            jsonResponse("{}")
        })

        assertFailsWith<AuthException> { api.sendEvents(listOf(event())) }
        assertEquals(0, calls)
    }

    @Test
    fun 游客不发请求() = runTest {
        var calls = 0
        val guest = Session(userId = "guest", guest = true, accessToken = token)
        val api = HttpLearnProgressApi(config, { guest }, MockEngine {
            calls++
            jsonResponse("{}")
        })

        assertFailsWith<AuthException> { api.sendEvents(listOf(event())) }
        assertEquals(0, calls)
    }

    @Test
    fun 旧Cookie形态凭证自动转为Bearer头() = runTest {
        lateinit var seen: Captured
        val legacy = Session(userId = "u-1", accessToken = "__Secure-learn.session_token=a%2Bb%3D")
        val api = HttpLearnProgressApi(config, { legacy }, MockEngine { request ->
            seen = capture(request)
            jsonResponse("""{"accepted":["e-1"],"duplicates":[]}""")
        })

        api.sendEvents(listOf(event()))

        assertEquals("Bearer a+b=", seen.headers[HttpHeaders.Authorization])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Origin])
    }

    @Test
    fun 网络异常抛Network() = runTest {
        val api = createApi { throw IOException("offline") }

        val error = assertFailsWith<AuthException> { api.sendEvents(listOf(event())) }

        assertEquals(AuthError.Network, error.error)
    }

    @Test
    fun 进度200把ISO时间转成毫秒() = runTest {
        lateinit var seen: Captured
        val api = createApi { request ->
            seen = capture(request)
            jsonResponse(
                """{"courseId":"cr_a","lessons":[""" +
                    """{"lessonId":"ls_a","startedAt":"2026-12-09T01:00:00Z","completedAt":"2026-12-09T01:02:03.500Z","lastActivityAt":"2026-12-09T01:02:03Z"},""" +
                    """{"lessonId":"ls_b","startedAt":null,"completedAt":null,"lastActivityAt":"2026-12-09T01:02:04Z"}],""" +
                    """"summary":{"started":2,"completed":1}}""",
            )
        }

        val progress = api.progress("cr_a")!!

        assertEquals(2, progress.size)
        val a = progress[0]
        assertEquals("ls_a", a.lessonId)
        assertEquals(kotlin.time.Instant.parse("2026-12-09T01:00:00Z").toEpochMilliseconds(), a.startedAtMs)
        assertEquals(kotlin.time.Instant.parse("2026-12-09T01:02:03.500Z").toEpochMilliseconds(), a.completedAtMs)
        assertNull(progress[1].startedAtMs)
        assertNull(progress[1].completedAtMs)
        assertEquals(HttpMethod.Get, seen.method)
        assertEquals("cr_a", seen.url.substringAfter("courseId="))
        assertEquals("Bearer $token", seen.headers[HttpHeaders.Authorization])
        assertNull(seen.headers[HttpHeaders.Cookie])
        assertNull(seen.headers[HttpHeaders.Origin])
    }

    @Test
    fun 进度404返回null() = runTest {
        val api = createApi {
            problem(
                HttpStatusCode.NotFound,
                """{"type":"about:blank","title":"Not Found","status":404,"code":"not_found"}""",
            )
        }

        assertNull(api.progress("cr_missing"))
    }

    @Test
    fun 进度401抛未登录() = runTest {
        val api = createApi {
            problem(
                HttpStatusCode.Unauthorized,
                """{"type":"about:blank","title":"Unauthorized","status":401,"code":"unauthenticated"}""",
            )
        }

        val error = assertFailsWith<AuthException> { api.progress("cr_a") }

        assertEquals(AuthError.Unauthenticated, error.error)
    }

    // ---- helpers ----

    private fun createApi(
        perf: PerfLog = com.echinese.core.data.content.NoopPerfLog,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): HttpLearnProgressApi = HttpLearnProgressApi(config, { session }, MockEngine(handler), perf)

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
