package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * CT-6：Item.version 是题型 payload 版本（后端 ComponentInstance.version），不是课程包 contentVersion。
 *
 * StepCatalog 按 Step.version 对插件的最高版本；把课程包版本（0.1.0 → 1000，真机曾误写成 1_000_000）
 * 写进 Item.version 会让每一步都降级成「需要更新 App」。这里用 resources/learn-v5 的真实样例
 * （2026-12-09 预发服务器）逐步骤对照后端文档里的组件版本，并锁住课程 / 课时的版本仍是课程包版本。
 * 步骤 type → shell Plugins.kt 注册表的识别由 shell 的 LearnStepRegistryTest 做（core:data 不能依赖 shell）。
 */
class LearnStepVersionTest {

    /** 真实样例的课程包版本（0.1.0 → learnVersionInt = 1000；不是 1_000_000）。 */
    private val courseVersion = learnVersionInt(LearnSamples.VERSION)

    private val documents = listOf(
        Triple(LearnSamples.PACK1, LearnSamples.document(LearnSamples.PACK1), LearnSamples.knowledge(LearnSamples.PACK1)),
        Triple(LearnSamples.PACK2, LearnSamples.document(LearnSamples.PACK2), LearnSamples.knowledge(LearnSamples.PACK2)),
    )

    @Test
    fun 真实样例的每个步骤版本等于后端组件payload版本() {
        var steps = 0
        for ((packId, document, knowledge) in documents) {
            val lessons = document.allLessonDocuments()
            assertTrue(lessons.isNotEmpty(), "$packId has no lessons")
            for (lesson in lessons) {
                val expected = lesson.stepVersions()
                val converted = document.convertLesson(
                    lessonId = lesson.id,
                    version = courseVersion,
                    mediaUrl = LearnSamples.mediaUrl(packId),
                    knowledge = knowledge,
                    uiLang = { Langs.ZH },
                )?.lesson ?: error("lesson ${lesson.id} not found")
                // 课程包的 contentVersion 仍然只给 CourseLesson（②）。
                assertEquals(courseVersion, converted.version, "lesson ${lesson.id}")
                val items = converted.sections.flatMap { it.items }
                assertEquals(expected.keys, items.map { it.id }.toSet(), "steps of lesson ${lesson.id}")
                for (item in items) {
                    val version = expected[item.id] ?: error("no expected source for item ${item.id}")
                    // ① Item.version = 产生这一步的 payload 版本：
                    // 讲解卡一步 composite_card 用插件版本 1，题 / 题组用作答组件的 payload 版本。
                    assertEquals(version, item.version, "item ${item.id} (${item.type})")
                    if (item.type == "composite_card") {
                        assertEquals(1, item.version, "item ${item.id}")
                    } else {
                        assertTrue(item.version in 1..MAX_ANSWER_VERSION, "item ${item.id} version out of range")
                    }
                    // 回归：不能是课程包版本（0.1.0 → 1000 / 1.0.0 → 1_000_000）。
                    assertNotEquals(courseVersion, item.version, "item ${item.id} used course version")
                    assertNotEquals(1_000_000, item.version, "item ${item.id} used the old 1_000_000 course version")
                    steps++
                }
            }
        }
        assertTrue(steps > 0, "no steps converted")
    }

    @Test
    fun 课程大纲和课时的版本仍是课程包版本() {
        val outline = documents[0].second.toCourseOutline(LearnSamples.HSK1, level = 1, version = courseVersion)
        assertEquals(courseVersion, outline.version)
        assertTrue(outline.units.flatMap { it.lessons }.all { it.version == courseVersion })

        val lesson = documents[0].second.convertLesson(
            lessonId = "ls_h1l100000000",
            version = courseVersion,
            mediaUrl = LearnSamples.mediaUrl(LearnSamples.PACK1),
            knowledge = documents[0].third,
            uiLang = { Langs.ZH },
        )?.lesson ?: error("lesson not found")
        assertEquals(courseVersion, lesson.version)
        assertTrue(lesson.sections.flatMap { it.items }.all { it.version == 1 })
    }

    @Test
    fun 课程包版本1_0_0时步骤版本仍是组件版本() {
        val document = CourseDocument(
            id = "cr_version",
            contentVersion = "1.0.0",
            outline = listOf(
                CourseOutlineNode.UnitNode(
                    UnitDocument(
                        id = "un_version",
                        lessons = listOf(
                            LessonDocument(
                                id = "ls_version",
                                sections = listOf(
                                    SectionDocument(
                                        id = "se_version",
                                        items = listOf(
                                            QuestionDocument(
                                                id = "q_version",
                                                answer = ComponentInstance(
                                                    id = "ci_version",
                                                    type = "choice",
                                                    version = 1,
                                                    payload = buildJsonObject {
                                                        put("mode", JsonPrimitive("single"))
                                                        put("correctOptionIds", buildJsonArray { add(JsonPrimitive("a")) })
                                                        put(
                                                            "options",
                                                            buildJsonArray {
                                                                add(option("a", "甲"))
                                                                add(option("b", "乙"))
                                                            },
                                                        )
                                                    },
                                                ),
                                            ),
                                        ),
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val version1000 = learnVersionInt("1.0.0")
        assertEquals(1_000_000, version1000)
        val lesson = document.convertLesson(
            lessonId = "ls_version",
            version = version1000,
            mediaUrl = { "u/$it" },
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        )?.lesson ?: error("lesson not found")
        assertEquals(version1000, lesson.version)
        val item = lesson.sections.single().items.single()
        assertEquals(1, item.version)
        assertEquals("single_choice", item.type)
    }

    @Test
    fun 转换出来的步骤类型与现有题型插件一致() {
        // shell/Plugins.kt 里与后端内容对应的 StepPlugin；shell 的 LearnStepRegistryTest 断言这些都被注册。
        val supported = setOf(
            "composite_card",
            "single_choice",
            "multi_choice",
            "true_false",
            "match",
            "reorder",
            "fill_blank",
        )
        val produced = buildSet {
            for ((packId, document, knowledge) in documents) {
                for (lesson in document.allLessonDocuments()) {
                    val converted = document.convertLesson(
                        lessonId = lesson.id,
                        version = courseVersion,
                        mediaUrl = LearnSamples.mediaUrl(packId),
                        knowledge = knowledge,
                        uiLang = { Langs.ZH },
                    )?.lesson ?: continue
                    converted.sections.flatMap { it.items }.forEach { add(it.type) }
                }
            }
        }
        assertTrue(produced.all { it in supported }, "unknown step types: ${produced - supported}")
        assertEquals(supported, produced)
    }

    // ── 辅助 ──

    /**
     * 与转换逻辑同构：讲解卡一张一步（composite_card 插件版本 1，id 用卡片 id）；
     * 卡内混入的作答组件各自成步；题 / 题组用题目 id 与作答组件版本。
     */
    private fun LessonDocument.stepVersions(): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        for (section in sections) {
            for (item in section.items) {
                when (item) {
                    is CardDocument -> {
                        val composite = item.components.any { component ->
                            component.type in COMPOSITE_CARD_COMPONENT_TYPES &&
                                LearnComponentAdapters.find(component.type, component.version) != null
                        }
                        if (composite) result[item.id] = 1
                        for (component in item.components) {
                            if (component.type in COMPOSITE_CARD_COMPONENT_TYPES) continue
                            if (LearnComponentAdapters.find(component.type, component.version) != null) {
                                result[component.id] = component.version
                            }
                        }
                    }
                    is QuestionDocument -> if (LearnComponentAdapters.find(item.answer.type, item.answer.version) != null) {
                        result[item.id] = item.answer.version
                    }
                    is GroupDocument -> for (question in item.questions) {
                        if (LearnComponentAdapters.find(question.answer.type, question.answer.version) != null) {
                            result[question.id] = question.answer.version
                        }
                    }
                }
            }
        }
        return result
    }

    private fun option(id: String, text: String): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(id))
        put("text", JsonPrimitive(text))
    }

    private companion object {
        const val MAX_ANSWER_VERSION = 1
    }
}
