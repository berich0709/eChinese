package com.echinese.engine.step.fallback

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.content.Step
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

private class FakePlugin(
    override val type: String,
    override val version: Int = 1,
    override val supportedModes: Set<StepMode> = StepMode.entries.toSet(),
    override val capabilities: Set<String> = emptySet(),
) : StepPlugin<String, String> {
    override val answerable = true
    override fun decode(payload: JsonObject): String =
        (payload["ok"] as? JsonPrimitive)?.content ?: throw PayloadException("缺少 ok")
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content
    @Composable override fun Content(payload: String, state: StepUiState<String>, host: StepHost) {}
}

class FallbackPolicyTest {
    private val ok = JsonObject(mapOf("ok" to JsonPrimitive("y")))
    private val catalog = StepCatalog(
        steps = listOf(
            FakePlugin("single_choice"),
            FakePlugin("learn_only", supportedModes = setOf(StepMode.Learn)),
            FakePlugin("needs_pen", capabilities = setOf("stylus")),
        ),
        stems = emptyList(),
        options = emptyList(),
    )

    private fun step(type: String, version: Int = 1, payload: JsonObject = ok, fallback: List<Step> = emptyList()) =
        Step(id = "s-$type", type = type, version = version, payload = payload, fallback = fallback)

    @Test
    fun 学习模式未知步骤可以跳过() {
        val outcome = assertIs<FallbackOutcome.Skippable>(
            FallbackPolicy.forStep(step("drag_classify"), catalog, StepMode.Learn),
        )
        assertEquals("drag_classify", outcome.unsupported.step.type)
        assertTrue(outcome.unsupported.reason.contains("not registered"))
    }

    @Test
    fun 复习和预览模式同样可以跳过() {
        assertIs<FallbackOutcome.Skippable>(FallbackPolicy.forStep(step("drag_classify"), catalog, StepMode.Review))
        assertIs<FallbackOutcome.Skippable>(FallbackPolicy.forStep(step("drag_classify"), catalog, StepMode.Preview))
    }

    @Test
    fun 考试模式未知步骤拒绝开考() {
        val outcome = assertIs<FallbackOutcome.ExamBlocked>(
            FallbackPolicy.forStep(step("drag_classify"), catalog, StepMode.Exam),
        )
        assertEquals(listOf("drag_classify"), outcome.unsupported.map { it.step.type })
    }

    @Test
    fun 考试预检列出所有不能播放的题目() {
        val outcome = assertIs<FallbackOutcome.ExamBlocked>(
            FallbackPolicy.forExam(
                listOf(step("single_choice"), step("drag_classify"), step("learn_only"), step("needs_pen")),
                catalog,
            ),
        )
        assertEquals(listOf("drag_classify", "learn_only", "needs_pen"), outcome.unsupported.map { it.step.type })
    }

    @Test
    fun 考试预检全部可播放时允许开考() {
        assertSame(FallbackOutcome.Clear, FallbackPolicy.forExam(listOf(step("single_choice")), catalog))
    }

    @Test
    fun 降级链能播放时不需要降级() {
        val original = step("drag_classify", fallback = listOf(step("single_choice")))
        assertSame(FallbackOutcome.Clear, FallbackPolicy.forStep(original, catalog, StepMode.Learn))
        assertSame(FallbackOutcome.Clear, FallbackPolicy.forStep(original, catalog, StepMode.Exam))
    }

    @Test
    fun 版本过高按不支持处理() {
        val outcome = assertIs<FallbackOutcome.Skippable>(
            FallbackPolicy.forStep(step("single_choice", version = 2), catalog, StepMode.Learn),
        )
        assertTrue(outcome.unsupported.reason.contains("version"))
    }

    @Test
    fun payload不合法时按不支持处理() {
        val outcome = assertIs<FallbackOutcome.Skippable>(
            FallbackPolicy.forStep(step("single_choice", payload = JsonObject(emptyMap())), catalog, StepMode.Learn),
        )
        assertTrue(outcome.unsupported.reason.contains("invalid payload"))
    }

    @Test
    fun 三种语言的文案键完整() {
        assertEquals(emptyList(), FallbackStrings.problems())
    }
}
