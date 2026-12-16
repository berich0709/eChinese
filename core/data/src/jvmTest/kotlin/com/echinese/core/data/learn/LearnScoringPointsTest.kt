package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseLesson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * CT-9 ⑤⑨：每种适配器写进 scoring spec 的 points 与后端 componentSpec.scoringPoints 对照。
 *
 * 后端 scoringPoints（packages/edu/specs/src/specs/choice.ts 等）：
 * - choice / input / order：作答组件实例 id（question.answer.id，ci_…）一个点；
 * - cloze：每个空位 bl_…；
 * - match：每个左项 ct_…（按 left 顺序）。
 */
class LearnScoringPointsTest {

    private val version = learnVersionInt(LearnSamples.VERSION)
    private val documents = listOf(
        LearnSamples.PACK1 to LearnSamples.document(LearnSamples.PACK1) to LearnSamples.knowledge(LearnSamples.PACK1),
        LearnSamples.PACK2 to LearnSamples.document(LearnSamples.PACK2) to LearnSamples.knowledge(LearnSamples.PACK2),
    )

    @Test
    fun 两门课所有题的points与后端scoringPoints逐条一致() {
        var checked = 0
        for ((packAndDoc, knowledge) in documents) {
            val (packId, document) = packAndDoc
            val expectedByQuestion = document.allQuestions().associate { question ->
                question.id to backendScoringPoints(question.answer)
            }
            val converted = HashMap<String, String>()
            for (lesson in document.allLessonDocuments()) {
                val courseLesson = document.convertLesson(
                    lessonId = lesson.id,
                    version = version,
                    mediaUrl = LearnSamples.mediaUrl(packId),
                    knowledge = knowledge,
                    uiLang = { Langs.ZH },
                )?.lesson ?: error("lesson ${lesson.id} not found")
                for (item in courseLesson.sections.flatMap { it.items }) {
                    val expected = expectedByQuestion[item.id] ?: continue
                    val points = (item.scoring?.spec?.get("points") as? JsonArray)
                        ?.mapNotNull { (it as? JsonPrimitive)?.content }
                        .orEmpty()
                    assertEquals(expected, points, "${packId}/${lesson.id}/${item.id} (${item.type})")
                    assertTrue(points.isNotEmpty() && points.size <= 64)
                    converted[item.id] = item.type
                }
            }
            assertEquals(expectedByQuestion.keys, converted.keys, "$packId 的每道题都要转换并带计分点")
            checked += converted.size
        }
        assertEquals(19, checked, "两门课的题目数（HSK1 11 + HSK2 8）")
    }

    @Test
    fun 每种组件的点id与后端规则一致() {
        val course1 = lessonsOf(LearnSamples.PACK1, LearnSamples.document(LearnSamples.PACK1))
        val course2 = lessonsOf(LearnSamples.PACK2, LearnSamples.document(LearnSamples.PACK2))
        assertEquals(listOf("ci_h1l1q1a00000"), pointsOf(course1, "q_h1l1q1000000"))
        assertEquals(listOf("ci_h1l1q2a00000"), pointsOf(course1, "q_h1l1q2000000"))
        assertEquals(listOf("ci_h1l4q1a00000"), pointsOf(course1, "q_h1l4q1000000"))
        assertEquals(
            listOf("ct_h1l2q1l10000", "ct_h1l2q1l20000", "ct_h1l2q1l30000", "ct_h1l2q1l40000"),
            pointsOf(course1, "q_h1l2q1000000"),
        )
        assertEquals(listOf("bl_h1l2q2b10000"), pointsOf(course1, "q_h1l2q2000000"))
        assertEquals(listOf("bl_h1l4q2b10000", "bl_h1l4q2b20000"), pointsOf(course1, "q_h1l4q2000000"))
        assertEquals(listOf("ci_h1l3q1a00000"), pointsOf(course1, "q_h1l3q1000000"))
        assertEquals(listOf("ci_h1l3q2a00000"), pointsOf(course1, "q_h1l3q2000000"))
        assertEquals(
            listOf("ct_h2l3q1l10000", "ct_h2l3q1l20000", "ct_h2l3q1l30000", "ct_h2l3q1l40000"),
            pointsOf(course2, "q_h2l3q1000000"),
        )
        assertEquals(listOf("ci_h2l1q2a00000"), pointsOf(course2, "q_h2l1q2000000"))
    }

    @Test
    fun 配对题left项缺pair时整题降级跳过() {
        val component = ComponentInstance(
            id = "ci_match",
            type = "match",
            payload = JsonObject(
                mapOf(
                    "optionsLanguage" to JsonPrimitive("source"),
                    "left" to JsonArray(
                        listOf(
                            item("ct_l1", "你"),
                            item("ct_l2", "好"),
                        ),
                    ),
                    "right" to JsonArray(
                        listOf(
                            item("ct_r1", "ni"),
                            item("ct_r2", "hao"),
                        ),
                    ),
                    "pairs" to JsonArray(
                        listOf(
                            JsonObject(
                                mapOf(
                                    "id" to JsonPrimitive("pr_1"),
                                    "leftId" to JsonPrimitive("ct_l1"),
                                    "rightId" to JsonPrimitive("ct_r1"),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val context = LearnAdapterContext(
            lessonId = "ls_x",
            itemId = "q_x",
            version = 1,
            mediaUrl = { "u/$it" },
            uiLang = { Langs.ZH },
        )
        val skipped = LearnMatchAdapter.adapt(component, context)
        assertNull(skipped.itemOrNull())
        assertEquals(LearnSkipReason.MissingField, (skipped as LearnAdaptation.Skipped).reason)
    }

    @Test
    fun 配对题partialCredit为none时写all_or_nothing() {
        val component = ComponentInstance(
            id = "ci_match",
            type = "match",
            payload = JsonObject(
                mapOf(
                    "optionsLanguage" to JsonPrimitive("source"),
                    "partialCredit" to JsonPrimitive("none"),
                    "left" to JsonArray(listOf(item("ct_l1", "你"), item("ct_l2", "好"))),
                    "right" to JsonArray(listOf(item("ct_r1", "ni"), item("ct_r2", "hao"))),
                    "pairs" to JsonArray(
                        listOf(
                            pair("pr_1", "ct_l1", "ct_r1"),
                            pair("pr_2", "ct_l2", "ct_r2"),
                        ),
                    ),
                ),
            ),
        )
        val context = LearnAdapterContext(
            lessonId = "ls_x",
            itemId = "q_x",
            version = 1,
            mediaUrl = { "u/$it" },
            uiLang = { Langs.ZH },
        )
        val item = LearnMatchAdapter.adapt(component, context).itemOrNull() ?: error("no item")
        assertEquals("all_or_nothing", (item.scoring?.spec?.get("mode") as JsonPrimitive).content)
        assertEquals(listOf("ct_l1", "ct_l2"), pointsOfItem(item))
    }

    private fun lessonsOf(packId: String, document: CourseDocument): List<CourseLesson> {
        val knowledge = LearnSamples.knowledge(packId)
        return document.allLessonDocuments().map { lesson ->
            document.convertLesson(
                lessonId = lesson.id,
                version = version,
                mediaUrl = LearnSamples.mediaUrl(packId),
                knowledge = knowledge,
                uiLang = { Langs.ZH },
            )?.lesson ?: error("lesson ${lesson.id} not found")
        }
    }

    private fun pointsOf(lessons: List<CourseLesson>, questionId: String): List<String> {
        val item = lessons.flatMap { it.sections }.flatMap { it.items }.firstOrNull { it.id == questionId }
            ?: error("question $questionId not converted")
        return pointsOfItem(item)
    }

    private fun pointsOfItem(item: com.echinese.core.model.course.Item): List<String> =
        (item.scoring?.spec?.get("points") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            .orEmpty()

    /** 后端 componentSpec.scoringPoints 的独立实现（从原始 payload 取）。 */
    private fun backendScoringPoints(component: ComponentInstance): List<String> = when (component.type) {
        "choice", "input", "order" -> listOf(component.id)
        "cloze" -> idsOf(component.payload["blanks"])
        "match" -> idsOf(component.payload["left"])
        else -> emptyList()
    }

    private fun idsOf(element: kotlinx.serialization.json.JsonElement?): List<String> =
        (element as? JsonArray).orEmpty().mapNotNull { entry ->
            val id = ((entry as? JsonObject)?.get("id") as? JsonPrimitive)?.content
            id?.takeIf { it.isNotBlank() }
        }

    private fun CourseDocument.allQuestions(): List<QuestionDocument> =
        allLessonDocuments().flatMap { lesson ->
            lesson.sections.flatMap { section ->
                section.items.flatMap { item ->
                    when (item) {
                        is QuestionDocument -> listOf(item)
                        is GroupDocument -> item.questions
                        is CardDocument -> emptyList()
                    }
                }
            }
        }

    private fun item(id: String, text: String): JsonObject = JsonObject(
        mapOf("id" to JsonPrimitive(id), "text" to JsonPrimitive(text)),
    )

    private fun pair(id: String, left: String, right: String): JsonObject = JsonObject(
        mapOf(
            "id" to JsonPrimitive(id),
            "leftId" to JsonPrimitive(left),
            "rightId" to JsonPrimitive(right),
        ),
    )
}
