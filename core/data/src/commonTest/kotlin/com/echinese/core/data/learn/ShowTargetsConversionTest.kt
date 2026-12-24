package com.echinese.core.data.learn

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.data.net.HttpCloudLearningApi
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ShowTargetsConversionTest {

    private val sampleKnowledgeJson = """
        {
          "schemaVersion": 2,
          "entries": {
            "ke_mh3n79j971qa": {
              "category": "term",
              "subject": "zh",
              "payloadVersion": 1,
              "payload": {
                "text": "老师",
                "readings": [
                  {
                    "id": "kg_1",
                    "pinyin": "lǎoshī",
                    "senses": [{"id": "kp_laoshi1", "gloss": "教学生的人"}]
                  }
                ]
              },
              "translations": {
                "en": {"seq": 1, "texts": {"kp_laoshi1.gloss": "teacher"}},
                "id": {"seq": 1, "texts": {"kp_laoshi1.gloss": "guru"}}
              }
            }
          }
        }
    """.trimIndent()

    private fun courseDocJson(showTargetsClause: String): String = """
        {
          "id": "cr_acgu4s58pdeq",
          "kind": "course",
          "contentSchemaVersion": 2,
          $showTargetsClause
          "title": {"zh-Hans": "HSK 1"},
          "outline": [
            {
              "id": "un_1",
              "title": {"zh-Hans": "第一单元"},
              "lessons": [
                {
                  "id": "ls_h1l100000000",
                  "title": {"zh-Hans": "你好"},
                  "sections": [
                    {
                      "id": "se_1",
                      "items": [
                        {
                          "id": "q_h1l1q1000000",
                          "kind": "question",
                          "stem": {"instruction": {"text": {"zh-Hans": "早上见到老师怎么说？"}}},
                          "targets": [{"refs": [{"entryId": "ke_mh3n79j971qa"}]}],
                          "answer": {
                            "id": "ci_1",
                            "type": "choice",
                            "version": 1,
                            "payload": {
                              "mode": "single",
                              "optionsLanguage": "source",
                              "correctOptionIds": ["opt_1"],
                              "options": [
                                {"id": "opt_1", "text": "老师好！"},
                                {"id": "opt_2", "text": "再见！"}
                              ]
                            }
                          }
                        }
                      ]
                    }
                  ]
                }
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `showTargets开启时解析并传递显式考点词条且自动标记需要加载字词快照`() {
        val doc = EJson.decodeFromString(CourseDocument.serializer(), courseDocJson("\"showTargets\": true,"))
        assertTrue(doc.showTargets)
        val lessonDoc = doc.lessonDocument("ls_h1l100000000")!!
        assertTrue(lessonDoc.needsKnowledge(doc.showTargets))

        val snapshot = EJson.decodeFromString(KnowledgeSnapshot.serializer(), sampleKnowledgeJson)
        val converted = doc.convertLesson(
            lessonId = "ls_h1l100000000",
            version = 1,
            mediaUrl = { it },
            knowledge = snapshot.entries,
            uiLang = { Langs.ID },
        )!!
        val item = converted.lesson.sections.single().items.single()
        assertEquals("ke_mh3n79j971qa", item.primaryPointId)
        assertEquals(1, item.displayTargets.size)
        val target = item.displayTargets.single()
        assertEquals("老师", target.hanzi)
        assertEquals("lǎoshī", target.pinyin)
        assertEquals("guru", target.meaning[Langs.ID])
        assertEquals("teacher", target.meaning[Langs.EN])
        assertEquals("教学生的人", target.meaning[Langs.ZH])
        assertEquals(1, item.toStep().displayTargets.size)
    }

    @Test
    fun `showTargets关闭或缺省时不生成展示考点但保留底层计分考点归因`() {
        val doc = EJson.decodeFromString(CourseDocument.serializer(), courseDocJson(""))
        assertFalse(doc.showTargets)
        val snapshot = EJson.decodeFromString(KnowledgeSnapshot.serializer(), sampleKnowledgeJson)
        val converted = doc.convertLesson(
            lessonId = "ls_h1l100000000",
            version = 1,
            mediaUrl = { it },
            knowledge = snapshot.entries,
            uiLang = { Langs.ID },
        )!!
        val item = converted.lesson.sections.single().items.single()
        assertEquals("ke_mh3n79j971qa", item.primaryPointId)
        assertTrue(item.displayTargets.isEmpty(), "课程未开 showTargets 时答题后不应显示考点")
        assertTrue(item.toStep().displayTargets.isEmpty())
    }

    @Test
    fun `偏好更新遇到Staging严格7字段422时自动剥离扩展字段重试成功`() = runTest {
        val bodies = mutableListOf<JsonObject>()
        val engine = MockEngine { request ->
            val raw = request.body.toByteArray().decodeToString()
            val json = EJson.decodeFromString(JsonObject.serializer(), raw)
            bodies += json
            if ("themeId" in json) {
                respond(
                    content = """{"code":"validation_failed","status":422}""",
                    status = HttpStatusCode.UnprocessableEntity,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            } else {
                respond(
                    content = """{"primaryGoal":"exam","pinnedCourseId":"cr_acgu4s58pdeq","selfAssessedLevel":"beginner","dailyGoalType":"lessons","dailyGoalTarget":2,"targetExamDate":"2027-01-20","onboardingCompleted":true}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }
        val api = HttpCloudLearningApi(
            config = ApiConfig(baseUrl = "https://14.103.84.225"),
            session = { Session(userId = "u-1", accessToken = "tok-1") },
            engine = engine,
        )
        try {
            val res = api.updatePreferences(
                UpdateCloudPreferencesRequestDto(
                    primaryGoal = "exam",
                    pinnedCourseId = "cr_acgu4s58pdeq",
                    onboardingCompleted = true,
                    themeId = "tangerine-pop",
                    colorMode = "dark",
                ),
            )
            assertNotNull(res)
            assertEquals(2, bodies.size)
            assertFalse("themeId" in bodies[1])
            assertEquals("true", bodies[1]["onboardingCompleted"].toString())
        } finally {
            api.close()
        }
    }
}
