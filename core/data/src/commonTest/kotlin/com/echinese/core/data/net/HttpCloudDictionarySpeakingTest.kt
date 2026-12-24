package com.echinese.core.data.net

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.learning.CloudSpeakingTurnRequestDto
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 新增冻结云端契约单测：
 * - overview / preferences 扩展字段（themeId, colorMode, targetExamDate, starredEntryIds, notificationsReadAt, activeMistakeCount, savedVocabCount, explanationLocale 置 null）；
 * - GET /v1/learning/dictionary（支持未登录游客与带 Bearer 会话）；
 * - GET /v1/learning/speaking/scenarios 与 POST /v1/learning/ai/speaking-turn。
 */
class HttpCloudDictionarySpeakingTest {

    private val config = ApiConfig(baseUrl = "http://127.0.0.1:3000/v2", origin = "http://127.0.0.1:3000")
    private val session = Session(userId = "u-1", accessToken = "tok.sig")

    @Test
    fun `overview与preferences支持主题_考期_生词收藏_已读时间及置空字段`() = runTest {
        var lastBody = ""
        val api = HttpCloudLearningApi(config, { session }, MockEngine { req ->
            if (req.method == HttpMethod.Put) {
                lastBody = req.body.toByteArray().decodeToString()
                respond(
                    content = """
                        {
                          "primaryGoal": "exam",
                          "pinnedCourseId": null,
                          "explanationLocale": null,
                          "themeId": "tangerine-pop",
                          "colorMode": "dark",
                          "targetExamDate": "2027-03-15",
                          "starredEntryIds": ["ent_1", "ent_2"],
                          "notificationsReadAt": "2026-12-23T02:00:00Z"
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
                )
            } else {
                respond(
                    content = """
                        {
                          "todayCompletedLessons": 1,
                          "todayStudyMinutes": 15,
                          "totalCompletedLessons": 8,
                          "activeMistakeCount": 4,
                          "savedVocabCount": 12,
                          "preferences": {
                            "themeId": "tangerine-pop",
                            "colorMode": "light",
                            "targetExamDate": "2027-03-15",
                            "starredEntryIds": ["ent_1"],
                            "notificationsReadAt": "2026-12-22T00:00:00Z"
                          }
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
                )
            }
        })

        val ov = assertNotNull(api.overview())
        assertEquals(4, ov.activeMistakeCount)
        assertEquals(12, ov.savedVocabCount)
        assertEquals("tangerine-pop", ov.preferences.themeId)
        assertEquals("2027-03-15", ov.preferences.targetExamDate)
        assertEquals(listOf("ent_1"), ov.preferences.starredEntryIds)

        val pref = assertNotNull(
            api.updatePreferences(
                UpdateCloudPreferencesRequestDto(
                    themeId = "tangerine-pop",
                    colorMode = "dark",
                    targetExamDate = "2027-03-15",
                    starredEntryIds = listOf("ent_1", "ent_2"),
                    notificationsReadAt = "2026-12-23T02:00:00Z",
                    clearExplanationLocale = true,
                    clearPinnedCourseId = true,
                ),
            ),
        )
        val parsed = EJson.parseToJsonElement(lastBody).jsonObject
        assertEquals(JsonNull, parsed["explanationLocale"])
        assertEquals(JsonNull, parsed["pinnedCourseId"])
        assertEquals("tangerine-pop", parsed["themeId"]?.jsonPrimitive?.content)
        assertEquals("dark", parsed["colorMode"]?.jsonPrimitive?.content)
        assertEquals(2, parsed["starredEntryIds"]?.jsonArray?.size)
        assertEquals("dark", pref.colorMode)
    }

    @Test
    fun `searchDictionary支持游客无凭证与已登录带Bearer查询`() = runTest {
        var seenAuth: String? = null
        var seenUrl = ""
        var currentSession: Session? = null
        val api = HttpCloudLearningApi(config, { currentSession }, MockEngine { req ->
            seenAuth = req.headers[HttpHeaders.Authorization]
            seenUrl = req.url.toString()
            respond(
                content = """
                    {
                      "items": [
                        {
                          "entryId": "ent_coffee",
                          "hanzi": "咖啡",
                          "pinyin": "kāfēi",
                          "category": "word",
                          "level": "HSK 2",
                          "partOfSpeech": "n.",
                          "gloss": "kopi",
                          "exampleHanzi": "我想喝咖啡。",
                          "examplePinyin": "Wǒ xiǎng hē kāfēi.",
                          "exampleTranslation": "Saya ingin minum kopi."
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
            )
        })

        // 游客查询不带 Authorization 头仍正常请求
        val guestRes = assertNotNull(api.searchDictionary(query = "咖啡", locale = "id", limit = 20))
        assertNull(seenAuth)
        assertTrue(seenUrl.startsWith("http://127.0.0.1:3000/v2/v1/learning/dictionary?"))
        assertTrue("locale=id" in seenUrl)
        assertTrue("subject=zh" in seenUrl)
        assertEquals("咖啡", guestRes.items.single().hanzi)
        assertEquals("kopi", guestRes.items.single().gloss)

        // 已登录自动附带 Bearer
        currentSession = session
        assertNotNull(api.searchDictionary(query = null, locale = "en"))
        assertEquals("Bearer tok.sig", seenAuth)
    }

    @Test
    fun `speakingScenarios与speakingTurn解析情景回合与教练反馈`() = runTest {
        val api = HttpCloudLearningApi(config, { session }, MockEngine { req ->
            when {
                req.url.encodedPath.endsWith("/v1/learning/speaking/scenarios") -> respond(
                    content = """
                        {
                          "items": [
                            {
                              "id": "coffee",
                              "category": "daily",
                              "level": "HSK 1",
                              "tag": "点单",
                              "title": "咖啡店点单",
                              "subtitle": "练习热美式与少冰表达",
                              "targetWords": ["热美式", "少冰"],
                              "turns": [
                                {
                                  "aiPinyin": "Nǐ hǎo, hē diǎn shénme?",
                                  "aiHanzi": "你好，喝点什么？",
                                  "aiTranslation": "Hello, what would you like to drink?",
                                  "quickReplies": ["我要一杯热美式。", "冰拿铁，少冰。"],
                                  "hint": "可以说想要冷的还是热的"
                                }
                              ]
                            }
                          ]
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
                )
                else -> respond(
                    content = """
                        {
                          "scenarioId": "coffee",
                          "turnIndex": 0,
                          "hitTargetWords": ["热美式"],
                          "coachFeedback": "表达很自然，准确用上了「热美式」！",
                          "nextTurn": {
                            "aiPinyin": "Hǎo de, dà bēi háishì zhōng bēi?",
                            "aiHanzi": "好的，大杯还是中杯？",
                            "aiTranslation": "Sure, large or medium?",
                            "quickReplies": ["中杯，谢谢。"],
                            "hint": "选择杯型"
                          },
                          "finished": false
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = Headers.build { append(HttpHeaders.ContentType, ContentType.Application.Json.toString()) },
                )
            }
        })

        val scenarios = assertNotNull(api.speakingScenarios(category = "daily", locale = "zh"))
        assertEquals("coffee", scenarios.items.single().id)
        assertEquals(listOf("热美式", "少冰"), scenarios.items.single().targetWords)

        val turn = assertNotNull(
            api.speakingTurn(
                CloudSpeakingTurnRequestDto(
                    scenarioId = "coffee",
                    turnIndex = 0,
                    userText = "我要一杯热美式。",
                    locale = "zh",
                ),
            ),
        )
        assertEquals(listOf("热美式"), turn.hitTargetWords)
        assertTrue(turn.coachFeedback.contains("热美式"))
        assertEquals("好的，大杯还是中杯？", turn.nextTurn?.aiHanzi)
    }
}
