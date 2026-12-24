package com.echinese.core.data.exam

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.net.HttpLearnExamApi
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.platform.api.MediaAsset
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamConverterAndApiTest {

    @Test
    fun examDtos宽松解析列表准备成绩与回看响应() {
        val list = EJson.decodeFromString(
            ExamListDto.serializer(),
            """{"exams":[{"id":"ex_1","title":"HSK 1 正式考试","updatedAt":"2026-12-01T00:00:00Z","extra":"ignored"}],"nextCursor":null}""",
        )
        assertEquals(1, list.exams.size)
        assertEquals("ex_1", list.exams.first().id)

        val prep = EJson.decodeFromString(
            PrepareAttemptDto.serializer(),
            """
            {
              "attempt": {
                "id": "at_1",
                "examId": "ex_1",
                "status": "preparing",
                "paper": {"paperId": "pp_1", "version": "1.0.0", "hash": null},
                "serverTime": "2026-12-01T08:00:00Z",
                "startedAt": null,
                "currentPartId": null,
                "parts": []
              },
              "sessionId": "sess_1",
              "media": [{"assetId": "m_1", "mimetype": "audio/mpeg", "bytes": 12345, "durationMs": 45200}],
              "components": [{"type": "choice", "version": 1}]
            }
            """.trimIndent(),
        )
        assertEquals("sess_1", prep.sessionId)
        assertEquals(45200L, prep.media.single().durationMs)
        assertEquals(1, prep.components.size)

        val result = EJson.decodeFromString(
            ExamAttemptResultDto.serializer(),
            """
            {
              "attemptId": "at_1",
              "examId": "ex_1",
              "examTitle": "HSK 1 正式考试",
              "status": "finalized",
              "submitReason": "user",
              "submittedAt": "2026-12-01T08:30:00Z",
              "reviewPolicy": "full",
              "result": {
                "total": 180.0,
                "maxTotal": 200.0,
                "passLine": 120.0,
                "passed": true,
                "finalizedAt": "2026-12-01T08:30:05Z",
                "parts": [{
                  "partId": "pt_1",
                  "title": {"zh-Hans": "听力", "en": "Listening"},
                  "score": 90.0,
                  "maxScore": 100.0,
                  "sections": [{"sectionId": "se_1", "title": null, "correctCount": 9, "pointCount": 10}]
                }]
              },
              "lateQuestions": []
            }
            """.trimIndent(),
        )
        assertEquals(true, result.result?.passed)
        assertEquals("听力", normalizedLocalizedText(result.result?.parts?.first()?.title)[Langs.ZH])
    }

    @Test
    fun examPaperConverter转换考生投影无答案试卷并丢弃本地判分Spec() {
        val paperJson = EJson.parseToJsonElement(sampleTakerPaperJson()).jsonObject
        val media = listOf(
            ExamAttemptMediaDto("med_rec", "audio/mpeg", 50000, durationMs = 60500),
            ExamAttemptMediaDto("med_img", "image/png", 12000),
        )
        val outcome = ExamPaperConverter.convert(
            paperJson = paperJson,
            media = media,
            mediaUrl = { id -> "https://api.test/v1/exam/attempts/at_1/media/$id" },
            uiLang = { Langs.ZH },
            declaredComponents = listOf(
                ExamAttemptComponentDto("choice", 1),
                ExamAttemptComponentDto("input", 1),
            ),
        )
        val success = assertIs<ExamConversionResult.Success>(outcome).converted
        assertEquals(2, success.paper.sections.size)
        // recording 部分时长 = ceil(60500 / 1000) + 120 = 61 + 120 = 181 秒
        assertEquals(181, success.partDurationsSec["pt_listen"])
        assertEquals(600, success.partDurationsSec["pt_read"])
        assertEquals("recording", success.partTimingModes["pt_listen"])
        assertEquals("https://api.test/v1/exam/attempts/at_1/media/med_rec", success.partRecordings["pt_listen"])
        assertEquals(
            listOf(MediaAsset.Kind.AUDIO, MediaAsset.Kind.IMAGE),
            success.mediaAssets.map { it.kind },
        )

        val steps = success.paper.sections.flatMap { s -> s.groups.flatMap { it.items } }
        assertEquals(3, steps.size)
        assertTrue(steps.all { it.scoring == null }, "正式考试客户端不应保留占位判分 spec")
        assertEquals("single_choice", steps[0].type)
        assertEquals("true_false", steps[1].type)
        assertEquals("fill_blank", steps[2].type)
        assertEquals(3, success.questionMeta.size)
        assertEquals("binary", success.questionMeta["q_tf"]?.choiceMode)
        assertEquals("opt_t" to "opt_f", success.questionMeta["q_tf"]?.binaryOptionIds)
    }

    @Test
    fun unsupportedExamComponents与转换器能检测过高版本或未知组件() {
        val unsupported = unsupportedExamComponents(
            listOf(
                ExamAttemptComponentDto("choice", 1),
                ExamAttemptComponentDto("choice", 99),
                ExamAttemptComponentDto("future-speaking", 1),
            ),
        )
        assertEquals(listOf("choice" to 99, "future-speaking" to 1), unsupported.map { it.type to it.version })

        val paperJson = EJson.parseToJsonElement(sampleTakerPaperJson()).jsonObject
        val result = ExamPaperConverter.convert(
            paperJson = paperJson,
            mediaUrl = { it },
            declaredComponents = listOf(ExamAttemptComponentDto("choice", 2)),
        )
        val needUpdate = assertIs<ExamConversionResult.UnsupportedApp>(result)
        assertEquals("choice", needUpdate.unsupported.single().type)
        assertEquals(2, needUpdate.unsupported.single().version)
    }

    @Test
    fun examResponseCodec覆盖五种题型双向转换() {
        // 1. single choice
        val singleMeta = ExamQuestionMeta("q1", "p1", "s1", "choice", choiceMode = "single")
        val singleServer = ExamResponseCodec.toServerResponse(
            buildJsonObject { put("answer", "opt_b") },
            singleMeta,
        )
        assertEquals("opt_b", singleServer?.get("selectedOptionIds")?.jsonArray?.single()?.jsonPrimitive?.content)
        val singleClient = ExamResponseCodec.fromServerResponse(singleServer, singleMeta)
        assertEquals("opt_b", singleClient?.get("answer")?.jsonPrimitive?.content)

        // 2. binary choice (true/false)
        val tfMeta = ExamQuestionMeta("q2", "p1", "s1", "choice", choiceMode = "binary", binaryOptionIds = "opt_t" to "opt_f")
        val tfServer = ExamResponseCodec.toServerResponse(
            buildJsonObject { put("answer", false) },
            tfMeta,
        )
        assertEquals("opt_f", tfServer?.get("selectedOptionIds")?.jsonArray?.single()?.jsonPrimitive?.content)
        val tfClient = ExamResponseCodec.fromServerResponse(tfServer, tfMeta)
        assertEquals(false, tfClient?.get("answer")?.jsonPrimitive?.content?.toBooleanStrictOrNull())

        // 3. input
        val inputMeta = ExamQuestionMeta("q3", "p1", "s1", "input")
        val inputServer = ExamResponseCodec.toServerResponse(
            buildJsonObject { put("blanks", JsonArray(listOf(JsonPrimitive("你好")))) },
            inputMeta,
        )
        assertEquals("你好", inputServer?.get("text")?.jsonPrimitive?.content)
        val inputClient = ExamResponseCodec.fromServerResponse(inputServer, inputMeta)
        assertEquals("你好", inputClient?.get("blanks")?.jsonArray?.single()?.jsonPrimitive?.content)

        // 4. order
        val orderMeta = ExamQuestionMeta("q4", "p1", "s1", "order")
        val orderServer = ExamResponseCodec.toServerResponse(
            buildJsonObject { put("order", JsonArray(listOf(JsonPrimitive("t2"), JsonPrimitive("t1")))) },
            orderMeta,
        )
        assertEquals(listOf("t2", "t1"), orderServer?.get("order")?.jsonArray?.map { it.jsonPrimitive.content })

        // 5. match rows & cloze bank
        val matchMeta = ExamQuestionMeta("q5", "p1", "s1", "match")
        val matchServer = ExamResponseCodec.toServerResponse(
            buildJsonObject { put("rows", buildJsonObject { put("r1", "c1") }) },
            matchMeta,
        )
        assertEquals("c1", matchServer?.get("rows")?.jsonObject?.get("r1")?.jsonPrimitive?.content)

        val clozeMeta = ExamQuestionMeta("q6", "p1", "s1", "cloze", pooledBlankIds = listOf("bl_1", "bl_2"))
        val clozeServer = ExamResponseCodec.toServerResponse(
            buildJsonObject { put("blanks", JsonArray(listOf(JsonPrimitive("a"), JsonPrimitive("b")))) },
            clozeMeta,
        )
        assertEquals("b", clozeServer?.get("blanks")?.jsonObject?.get("bl_2")?.jsonPrimitive?.content)
        val clozeClient = ExamResponseCodec.fromServerResponse(clozeServer, clozeMeta)
        assertEquals(listOf("a", "b"), clozeClient?.get("blanks")?.jsonArray?.map { it.jsonPrimitive.content })
    }

    @Test
    fun httpLearnExamApi对404与403标记isUnavailable并携带Bearer头不伪造Origin() = runTest {
        var authHeader: String? = null
        var originHeader: String? = null
        val engine = MockEngine { req ->
            authHeader = req.headers[HttpHeaders.Authorization]
            originHeader = req.headers[HttpHeaders.Origin]
            when (req.url.encodedPath) {
                "/v1/exam/exams" -> respond(
                    content = """{"code":"not_found","detail":"exam module disabled"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, "application/problem+json"),
                )
                "/v1/exam/attempts" -> respond(
                    content = """{"code":"forbidden","detail":"no permission"}""",
                    status = HttpStatusCode.Forbidden,
                    headers = headersOf(HttpHeaders.ContentType, "application/problem+json"),
                )
                else -> respond(
                    content = """{"code":"exam_session_replaced","detail":"taken over"}""",
                    status = HttpStatusCode.Conflict,
                    headers = headersOf(HttpHeaders.ContentType, "application/problem+json"),
                )
            }
        }
        val api = HttpLearnExamApi(
            config = ApiConfig(baseUrl = "https://api.test", origin = "https://legacy.origin"),
            engine = engine,
            token = { "learn.session_token=tok123.sig%2B456" },
        )

        val err404 = assertFailsWith<ExamApiException> { api.exams() }
        assertTrue(err404.isUnavailable)
        assertEquals("Bearer tok123.sig+456", authHeader)
        assertNull(originHeader, "REQ-001 Bearer 模式不发送伪造 Origin 头")

        val err403 = assertFailsWith<ExamApiException> { api.attempts() }
        assertTrue(err403.isUnavailable)

        val err409 = assertFailsWith<ExamApiException> { api.start("at_1", "sess_old") }
        assertFalse(err409.isUnavailable)
        assertTrue(err409.isSessionReplaced)
    }

    @Test
    fun extractReviewDetails解析正确答案与解析文本() {
        val reviewJson = EJson.parseToJsonElement(
            """
            {
              "id": "pp_1",
              "kind": "paper",
              "subject": "zh",
              "title": {"zh-Hans": "模拟卷"},
              "contentSchemaVersion": 2,
              "parts": [{
                "id": "pt_1",
                "title": {"zh-Hans": "阅读"},
                "maxScore": 100,
                "timing": {"mode": "countdown", "seconds": 600},
                "sections": [{
                  "id": "se_1",
                  "pointScore": 10,
                  "items": [{
                    "id": "q_1",
                    "kind": "question",
                    "stem": {"instruction": {"key": "stem.choose"}},
                    "materials": [{
                      "id": "m_1", "type": "text", "version": 1,
                      "payload": {"body": {"zh-Hans": "你叫什么名字？"}}
                    }],
                    "answer": {
                      "id": "a_1", "type": "choice", "version": 1,
                      "payload": {
                        "mode": "single",
                        "optionsLanguage": "source",
                        "options": [
                          {"id": "o1", "text": "我叫小明"},
                          {"id": "o2", "text": "谢谢"}
                        ],
                        "correctOptionIds": ["o1"]
                      }
                    },
                    "explanation": {"zh-Hans": "回答姓名用“我叫……”。", "en": "Answer with your name."}
                  }]
                }]
              }]
            }
            """.trimIndent(),
        ).jsonObject
        val details = ExamPaperConverter.extractReviewDetails(reviewJson, Langs.ZH)
        val q1 = assertNotNull(details["q_1"])
        assertEquals("你叫什么名字？", q1.promptText)
        assertEquals("我叫小明", q1.answerSummary)
        assertEquals("回答姓名用“我叫……”。", q1.explanation[Langs.ZH])
    }

    @Test
    fun examDtos解析REQ021新增字段与公开模考端点不发Bearer且404离线优雅降级() = runTest {
        val seenAuthHeaders = mutableListOf<String?>()
        val seenPaths = mutableListOf<String>()
        val engine = MockEngine { req ->
            seenAuthHeaders += req.headers[HttpHeaders.Authorization]
            seenPaths += req.url.encodedPath
            when (req.url.encodedPath) {
                "/v1/exam/public/exams" -> respond(
                    content = """
                        {
                          "exams": [
                            {
                              "id": "ex_pub_1",
                              "title": "HSK 2 正式模考",
                              "localizedTitle": {"zh-Hans": "HSK 2 正式模考", "en": "HSK 2 Official Mock", "id": "Ujian Resmi HSK 2"},
                              "tags": ["hsk2", "official"],
                              "totalScore": 200,
                              "passLine": 120,
                              "partCount": 2,
                              "questionCount": 60,
                              "totalDurationSeconds": 3300,
                              "publishedAt": "2026-12-10T00:00:00.000Z",
                              "updatedAt": "2026-12-20T00:00:00.000Z"
                            }
                          ],
                          "nextCursor": null
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                "/v1/exam/public/exams/ex_pub_1" -> respond(
                    content = """
                        {
                          "id": "ex_pub_1",
                          "title": "HSK 2 正式模考",
                          "localizedTitle": {"zh-Hans": "HSK 2 正式模考", "id": "Ujian Resmi HSK 2"},
                          "totalScore": 200,
                          "passLine": 120,
                          "parts": [
                            {"id": "pt_1", "title": {"zh-Hans": "听力"}, "timingMode": "recording", "durationSeconds": 1500, "questionCount": 35}
                          ]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
                else -> respond(
                    content = """{"code":"not_found"}""",
                    status = HttpStatusCode.NotFound,
                    headers = headersOf(HttpHeaders.ContentType, "application/problem+json"),
                )
            }
        }
        val api = HttpLearnExamApi(
            config = ApiConfig(baseUrl = "https://api.test"),
            engine = engine,
            token = { null },
        )

        val publicList = api.publicExams()
        assertEquals(1, publicList.size)
        val first = publicList.single()
        assertEquals("ex_pub_1", first.id)
        assertEquals("Ujian Resmi HSK 2", normalizedLocalizedText(first.localizedTitle)[Langs.ID])
        assertEquals(listOf("hsk2", "official"), first.tags)
        assertEquals(200.0, first.totalScore)
        assertEquals(120.0, first.passLine)
        assertEquals(2, first.partCount)
        assertEquals(60, first.questionCount)
        assertEquals(3300, first.totalDurationSeconds)
        assertEquals("2026-12-10T00:00:00.000Z", first.publishedAt)

        val publicDetail = assertNotNull(api.publicExam("ex_pub_1"))
        assertEquals("Ujian Resmi HSK 2", normalizedLocalizedText(publicDetail.localizedTitle)[Langs.ID])
        assertNull(publicDetail.activeAttempt)
        assertEquals(1, publicDetail.parts.size)

        assertNull(api.publicExam("ex_missing"))
        assertTrue(seenAuthHeaders.all { it == null }, "公开模考接口不得携带 Authorization 头")
        assertEquals(listOf("/v1/exam/public/exams", "/v1/exam/public/exams/ex_pub_1", "/v1/exam/public/exams/ex_missing"), seenPaths)

        // 404 / 离线优雅降级为空列表或 null
        val offlineApi = HttpLearnExamApi(
            config = ApiConfig(baseUrl = "https://api.test"),
            engine = MockEngine { throw kotlinx.io.IOException("offline") },
            token = { null },
        )
        assertEquals(emptyList(), offlineApi.publicExams())
        assertNull(offlineApi.publicExam("ex_pub_1"))

        // ExamAttemptResultDto 兼容解析新增 localizedTitle
        val resultWithLocale = EJson.decodeFromString(
            ExamAttemptResultDto.serializer(),
            """{"attemptId":"at_2","examId":"ex_pub_1","examTitle":"HSK 2","localizedTitle":{"id":"Ujian HSK 2","zh-Hans":"HSK 2 模考"},"status":"submitted"}""",
        )
        assertEquals("Ujian HSK 2", normalizedLocalizedText(resultWithLocale.localizedTitle)[Langs.ID])
    }

    private fun sampleTakerPaperJson(): String = """
        {
          "id": "pp_hsk1",
          "kind": "paper",
          "subject": "zh",
          "title": {"zh-Hans": "HSK 1 正式模考", "en": "HSK 1 Formal Exam"},
          "passLine": 120,
          "contentSchemaVersion": 2,
          "contentVersion": "1.2.0",
          "parts": [
            {
              "id": "pt_listen",
              "title": {"zh-Hans": "听力", "en": "Listening"},
              "maxScore": 100,
              "timing": {"mode": "recording", "bufferSeconds": 120},
              "recording": {
                "audio": {"kind": "media", "id": "med_rec"},
                "cues": []
              },
              "sections": [
                {
                  "id": "se_l1",
                  "pointScore": 5,
                  "items": [
                    {
                      "id": "q_sc",
                      "kind": "question",
                      "stem": {"instruction": {"key": "stem.choose"}},
                      "materials": [],
                      "answer": {
                        "id": "ci_sc",
                        "type": "choice",
                        "version": 1,
                        "payload": {
                          "mode": "single",
                          "optionsLanguage": "source",
                          "options": [
                            {"id": "o1", "text": "苹果"},
                            {"id": "o2", "text": "茶"}
                          ]
                        }
                      }
                    },
                    {
                      "id": "q_tf",
                      "kind": "question",
                      "stem": {"instruction": {"key": "stem.judge"}},
                      "materials": [],
                      "answer": {
                        "id": "ci_tf",
                        "type": "choice",
                        "version": 1,
                        "payload": {
                          "mode": "binary",
                          "optionsLanguage": "source",
                          "options": [
                            {"id": "opt_t", "text": "正确"},
                            {"id": "opt_f", "text": "错误"}
                          ]
                        }
                      }
                    }
                  ]
                }
              ]
            },
            {
              "id": "pt_read",
              "title": {"zh-Hans": "阅读", "en": "Reading"},
              "maxScore": 100,
              "timing": {"mode": "countdown", "seconds": 600},
              "sections": [
                {
                  "id": "se_r1",
                  "pointScore": 10,
                  "items": [
                    {
                      "id": "q_in",
                      "kind": "question",
                      "stem": {"instruction": {"key": "stem.input"}},
                      "materials": [],
                      "answer": {
                        "id": "ci_in",
                        "type": "input",
                        "version": 1,
                        "payload": {"inputMode": "text"}
                      }
                    }
                  ]
                }
              ]
            }
          ]
        }
    """.trimIndent()
}
