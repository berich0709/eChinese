package com.echinese.core.data.learn

import com.echinese.core.model.course.Item
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/** REQ-010：后端题提取真实考点 id（targets → answer → stem → materials，义项 partId 优先）与兜底保留课时 id。 */
class LearnQuestionPointsTest {

    private fun jsonObj(raw: String): JsonObject = Json.parseToJsonElement(raw) as JsonObject

    private fun baseItem(lessonId: String = "ls_h1l1") = Item(
        id = "q_1",
        type = "single_choice",
        primaryPointId = lessonId,
    )

    @Test
    fun 按targets_answer_stem_materials顺序提取并去重_partId优先entryId() {
        val question = QuestionDocument(
            id = "q_1",
            targets = Json.parseToJsonElement(
                """[{"entryId":"ke_target","partId":"kp_target"},{"entryId":"ke_only"}]""",
            ),
            stem = StemDocument(
                content = ComponentInstance(
                    id = "c_stem",
                    type = "text",
                    payload = jsonObj("""{"ref":{"entryId":"ke_stem","partId":"kp_stem"},"dup":{"entryId":"ke_only"}}"""),
                ),
            ),
            materials = listOf(
                ComponentInstance(
                    id = "c_mat",
                    type = "entry-card",
                    payload = jsonObj("""{"entryId":"ke_mat"}"""),
                ),
            ),
            answer = ComponentInstance(
                id = "c_ans",
                type = "choice",
                payload = jsonObj(
                    """{"options":[{"entryId":"ke_ans","partId":"kp_ans"},{"entryId":"ke_target","partId":"kp_target"}]}""",
                ),
            ),
        )

        assertEquals(
            listOf("kp_target", "ke_only", "kp_ans", "kp_stem", "ke_mat"),
            question.referencedPointIds(),
        )

        val mapped = baseItem("ls_h1l1").withQuestionPoints(question, "ls_h1l1")
        assertEquals("kp_target", mapped.primaryPointId)
        // 其余考点保留顺序，且课时 id 留在 pointIds 末尾供后端上报定位课时。
        assertEquals(listOf("ke_only", "kp_ans", "kp_stem", "ke_mat", "ls_h1l1"), mapped.pointIds)
    }

    @Test
    fun targets被课程包剥离后从作答与题干组件提取真实考点() {
        val question = QuestionDocument(
            id = "q_2",
            targets = null,
            stem = StemDocument(
                content = ComponentInstance(
                    id = "c_stem",
                    type = "entry-card",
                    payload = jsonObj("""{"entryId":"ke_nihao","partId":"kp_nihao"}"""),
                ),
            ),
            answer = ComponentInstance(
                id = "c_ans",
                type = "choice",
                payload = jsonObj("""{"options":[{"id":"o1","text":"你好"}]}"""),
            ),
        )

        val mapped = baseItem("ls_h1l1").withQuestionPoints(question, "ls_h1l1")
        assertEquals("kp_nihao", mapped.primaryPointId)
        assertEquals(listOf("ls_h1l1"), mapped.pointIds)
    }

    @Test
    fun 题里完全没有字词引用时保持原样兜底课时id() {
        val question = QuestionDocument(
            id = "q_3",
            targets = null,
            answer = ComponentInstance(
                id = "c_ans",
                type = "true_false",
                payload = jsonObj("""{"correct":true}"""),
            ),
        )

        val original = baseItem("ls_h1l1")
        val mapped = original.withQuestionPoints(question, "ls_h1l1")
        assertEquals(original, mapped)
        assertEquals("ls_h1l1", mapped.primaryPointId)
        assertEquals(emptyList(), mapped.pointIds)
    }
}
