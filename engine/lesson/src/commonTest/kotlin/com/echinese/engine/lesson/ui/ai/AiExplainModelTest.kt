package com.echinese.engine.lesson.ui.ai

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.content.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AiExplainModelTest {
    private val strings = Strings("id", listOf(LessonStrings))

    @Test fun 没有AI服务时问AI入口隐藏() {
        assertEquals(AskAiState.Hidden, askAiState(available = false, online = true))
        assertEquals(AskAiState.Hidden, askAiState(available = false, online = false))
    }

    @Test fun 离线时问AI入口置灰() {
        assertEquals(AskAiState.NeedsInternet, askAiState(available = true, online = false))
    }

    @Test fun 在线且接入AI时问AI入口可用() {
        assertEquals(AskAiState.Enabled, askAiState(available = true, online = true))
    }

    @Test fun 讲解线程按步骤区分() {
        assertEquals("explain/s1", explainThreadId("s1"))
        assertEquals("explain/step-42", explainThreadId("step-42"))
    }

    @Test fun 失败原因各有一条界面文案() {
        assertEquals("lesson.ai.failure.offline", aiFailureMessageKey(AiFailure.Offline))
        assertEquals("lesson.ai.failure.quota", aiFailureMessageKey(AiFailure.QuotaExceeded))
        assertEquals("lesson.ai.failure.unavailable", aiFailureMessageKey(AiFailure.Unavailable))
    }

    @Test fun 纯文本按空行分段且保留段内换行() {
        assertEquals(listOf("baris satu", "baris dua"), aiParagraphs("baris satu\n\nbaris dua"))
        assertEquals(listOf("baris satu\nbaris dua"), aiParagraphs("baris satu\nbaris dua"))
        assertEquals(listOf("a", "b"), aiParagraphs("  a  \n \t \n  b  "))
        assertEquals(emptyList(), aiParagraphs("\n\n   "))
    }

    @Test fun explain请求带作答JSON标准答案和讲解语言() {
        val request = aiExplainRequest(state(), "id", strings)
        assertEquals("s1", request.stepId)
        assertEquals("id", request.lang)
        assertEquals("菜单", request.answerText)
        assertEquals("米饭", request.response?.get("answer")?.jsonPrimitive?.content)
    }

    @Test fun 没有作答时explain请求的response为空() {
        val request = aiExplainRequest(state(response = null), "id", strings)
        assertNull(request.response)
        assertEquals("菜单", request.answerText)
    }

    @Test fun 输入为空或正在流式时不能发送() {
        assertFalse(AiExplainUiState().canSend)
        assertFalse(AiExplainUiState(input = "   ").canSend)
        assertTrue(AiExplainUiState(input = "kenapa?").canSend)
        assertFalse(AiExplainUiState(input = "kenapa?", busy = true).canSend)
    }

    private fun state(response: String? = "米饭") = LessonState(
        lessonId = "l1",
        index = 0,
        total = 1,
        resolution = Resolution.Playable(
            step = Step(id = "s1", type = AnswerPlugin.type),
            plugin = AnswerPlugin,
            payload = Unit,
            degraded = false,
        ),
        response = response,
        phase = StepPhase.Checked,
        result = ScoreResult.Graded(
            score = 0.0,
            detail = buildJsonObject { put("expected", "菜单") },
        ),
    )
}

/** 测试用插件：作答编码成 {"answer": ...}，和真实插件一样。 */
private object AnswerPlugin : StepPlugin<Unit, String> {
    override val type = "ai_test_answer"
    override val answerable = true

    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = buildJsonObject { put("answer", response) }
    override fun decodeResponse(json: JsonObject) = json["answer"]!!.jsonPrimitive.content
    @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}
