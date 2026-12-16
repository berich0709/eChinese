package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * CT-5：填空占位符改用不着正则的手工扫描（安卓的 ICU 不接受未配对的 `}`，桌面 JVM 会放过它）。
 * 用 resources/learn-v5 的真实 cloze 题干断言空位 id 顺序与数量，再覆盖三个边界：
 * 未闭合占位、嵌套大括号、空题干。
 */
class LearnClozeStemTest {

    private val context = LearnAdapterContext(
        lessonId = "ls_x",
        itemId = "q_x",
        version = 1,
        mediaUrl = { "u/$it" },
        uiLang = { Langs.ZH },
    )

    @Test
    fun 真实cloze题干的空位id顺序与数量() {
        val cloze = clozeComponents(LearnSamples.document(LearnSamples.PACK1))
        assertEquals(2, cloze.size)
        val stems = cloze.map { component -> component.payload.string("stem") ?: error("cloze stem missing") }
        val ids = stems.map { stem -> clozeStemParts(stem).filterIsInstance<ClozeStemPart.Blank>().map { it.id } }
        assertEquals(1, ids[0].size)
        assertEquals(2, ids[1].size)
        assertEquals(listOf("bl_h1l2q2b10000"), ids[0])
        assertEquals(listOf("bl_h1l4q2b10000", "bl_h1l4q2b20000"), ids[1])
        // 解析不丢字：文字段 + `{{id}}` 拼回来等于原题干。
        for (stem in stems) {
            val restored = clozeStemParts(stem).joinToString("") { part ->
                when (part) {
                    is ClozeStemPart.Text -> part.value
                    is ClozeStemPart.Blank -> "{{${part.id}}}"
                }
            }
            assertEquals(stem, restored)
        }
    }

    @Test
    fun 未闭合占位当普通文字不抛异常() {
        assertEquals(
            listOf<ClozeStemPart>(ClozeStemPart.Text("你好{{bl_x")),
            clozeStemParts("你好{{bl_x"),
        )
        // 多出来的 `}}` 也只是普通文字。
        assertEquals(
            listOf(ClozeStemPart.Blank("bl_a"), ClozeStemPart.Text("}}b")),
            clozeStemParts("{{bl_a}}}}b"),
        )
        // 适配器遇到未闭合占位不崩：没有空槽，按现有降级跳过这道题。
        assertNull(LearnClozeAdapter.adapt(clozeComponent("你好{{bl_x", "bl_x"), context).itemOrNull())
    }

    @Test
    fun 嵌套大括号不抛异常() {
        assertEquals(
            listOf(ClozeStemPart.Text("{{a"), ClozeStemPart.Blank("bl_b"), ClozeStemPart.Text("c}}")),
            clozeStemParts("{{a{{bl_b}}c}}"),
        )
        // 空占位 `{{}}` 不算空位。
        assertEquals(listOf<ClozeStemPart>(ClozeStemPart.Text("{{}}")), clozeStemParts("{{}}"))
        // id 里带大括号的整段当普通文字。
        assertEquals(
            listOf<ClozeStemPart>(ClozeStemPart.Text("{{bl_{x}}}")),
            clozeStemParts("{{bl_{x}}}"),
        )
    }

    @Test
    fun 空题干不抛异常() {
        assertEquals(emptyList<ClozeStemPart>(), clozeStemParts(""))
        assertNull(LearnClozeAdapter.adapt(clozeComponent("", "bl_a"), context).itemOrNull())
    }

    // ── 构造 / 断言辅助 ──

    /** 同一份真实课程文档里的所有 cloze 组件（独立题、内容组、讲解卡都算）。 */
    private fun clozeComponents(document: CourseDocument): List<ComponentInstance> =
        document.outline
            .flatMap { node ->
                when (node) {
                    is CourseOutlineNode.UnitNode -> node.unit.lessons
                    is CourseOutlineNode.LessonNode -> listOf(node.lesson)
                }
            }
            .flatMap { lesson -> lesson.sections }
            .flatMap { section -> section.items }
            .flatMap { item ->
                when (item) {
                    is CardDocument -> item.components
                    is QuestionDocument -> item.materials + item.answer
                    is GroupDocument -> item.shared + item.questions.flatMap { question ->
                        listOf(question.answer) + question.materials
                    }
                }
            }
            .filter { it.type == "cloze" }

    private fun clozeComponent(stem: String, blankId: String): ComponentInstance = ComponentInstance(
        id = "ci_cloze",
        type = "cloze",
        payload = JsonObject(
            mapOf(
                "stem" to JsonPrimitive(stem),
                "blanks" to JsonArray(
                    listOf(
                        JsonObject(
                            mapOf(
                                "id" to JsonPrimitive(blankId),
                                "mode" to JsonPrimitive("input"),
                                "acceptedAnswers" to JsonArray(listOf(JsonPrimitive("好"))),
                            ),
                        ),
                    ),
                ),
            ),
        ),
    )
}
