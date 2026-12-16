package com.echinese.interactions.objective.truefalse

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** I-01 判断题：空 payload 解码、{answer} 编码往返、expected 解析和检查后的对错标记。 */
class TrueFalsePluginTest {
    private fun graded(expected: Boolean) = ScoreResult.Graded(
        score = 1.0,
        detail = buildJsonObject { put("expected", expected) },
    )

    @Test
    fun 空payload可以解码() {
        assertEquals(TrueFalsePayload(), TrueFalsePlugin.decode(JsonObject(emptyMap())))
    }

    @Test
    fun 解码对错选项的feedback() {
        val payload = TrueFalsePlugin.decode(
            buildJsonObject {
                put("feedbackTrue", buildJsonObject { put("id", "「您」adalah bentuk hormat.") })
                put("feedbackFalse", buildJsonObject { put("en", "「您」 is a respectful form.") })
            },
        )
        assertEquals("「您」adalah bentuk hormat.", payload.feedbackTrue?.get("id"))
        assertEquals("「您」 is a respectful form.", payload.feedbackFalse?.get("en"))
    }

    @Test
    fun 坏feedback数据按没有处理() {
        val payload = TrueFalsePlugin.decode(
            buildJsonObject {
                put("feedbackTrue", "not-an-object")
                put("feedbackFalse", buildJsonObject { put("id", "  ") })
            },
        )
        assertNull(payload.feedbackTrue)
        assertNull(payload.feedbackFalse)
    }

    @Test
    fun 编码为answer布尔并可以解码往返() {
        val encodedTrue = TrueFalsePlugin.encodeResponse(true)
        assertEquals("""{"answer":true}""", encodedTrue.toString())
        assertTrue(TrueFalsePlugin.decodeResponse(encodedTrue))

        val encodedFalse = TrueFalsePlugin.encodeResponse(false)
        assertEquals("""{"answer":false}""", encodedFalse.toString())
        assertFalse(TrueFalsePlugin.decodeResponse(encodedFalse))
    }

    @Test
    fun 解码缺失或坏answer按未选处理不崩溃() {
        assertFalse(TrueFalsePlugin.decodeResponse(JsonObject(emptyMap())))
        assertFalse(
            TrueFalsePlugin.decodeResponse(
                buildJsonObject { put("answer", "maybe") },
            ),
        )
        assertFalse(
            TrueFalsePlugin.decodeResponse(
                buildJsonObject { put("answer", JsonObject(emptyMap())) },
            ),
        )
    }

    @Test
    fun 标准答案从exact规则的expected解析() {
        assertEquals(true, TrueFalseLogic.expected(graded(true)))
        assertEquals(false, TrueFalseLogic.expected(graded(false)))
        assertNull(TrueFalseLogic.expected(null))
        assertNull(TrueFalseLogic.expected(ScoreResult.Ungraded))
        assertNull(TrueFalseLogic.expected(ScoreResult.Graded(0.0)))
        assertNull(
            TrueFalseLogic.expected(
                ScoreResult.Graded(
                    0.0,
                    detail = buildJsonObject { put("expected", JsonObject(emptyMap())) },
                ),
            ),
        )
    }

    @Test
    fun 作答中显示选中_未选显示普通() {
        assertEquals(OptionVisual.Selected, TrueFalseLogic.visualOf(true, true, StepPhase.Answering, StepMode.Learn, null))
        assertEquals(OptionVisual.Normal, TrueFalseLogic.visualOf(false, true, StepPhase.Answering, StepMode.Learn, null))
        assertEquals(OptionVisual.Normal, TrueFalseLogic.visualOf(true, null, StepPhase.Answering, StepMode.Learn, null))
    }

    @Test
    fun 学习模式检查后按expected标对错() {
        // 选了「错」但标准答案是「对」：对应按钮分别标红 / 标绿。
        val result = graded(true)
        assertEquals(OptionVisual.Right, TrueFalseLogic.visualOf(true, false, StepPhase.Checked, StepMode.Learn, result))
        assertEquals(OptionVisual.Wrong, TrueFalseLogic.visualOf(false, false, StepPhase.Checked, StepMode.Learn, result))

        // 选对时标准答案标绿，另一个按钮禁用。
        assertEquals(OptionVisual.Right, TrueFalseLogic.visualOf(true, true, StepPhase.Checked, StepMode.Learn, result))
        assertEquals(OptionVisual.Disabled, TrueFalseLogic.visualOf(false, true, StepPhase.Checked, StepMode.Learn, result))
    }

    @Test
    fun 考试模式即使已出分也不显示对错() {
        val result = graded(true)
        assertEquals(OptionVisual.Selected, TrueFalseLogic.visualOf(true, true, StepPhase.Checked, StepMode.Exam, result))
        assertEquals(OptionVisual.Normal, TrueFalseLogic.visualOf(false, true, StepPhase.Checked, StepMode.Exam, result))
        assertEquals(OptionVisual.Selected, TrueFalseLogic.visualOf(false, false, StepPhase.Checked, StepMode.Exam, result))
        assertEquals(OptionVisual.Normal, TrueFalseLogic.visualOf(true, false, StepPhase.Checked, StepMode.Exam, result))
    }

    @Test
    fun 缺少标准答案时不误标对错() {
        assertEquals(OptionVisual.Selected, TrueFalseLogic.visualOf(true, true, StepPhase.Checked, StepMode.Learn, null))
        assertEquals(OptionVisual.Disabled, TrueFalseLogic.visualOf(false, true, StepPhase.Checked, StepMode.Learn, null))
    }

    @Test
    fun 判断题点选即交() {
        assertTrue(TrueFalsePlugin.submitOnSelect)
    }

    @Test
    fun 标准答案文字保持默认null由引擎显示通用对错() {
        assertNull(TrueFalsePlugin.answerText(TrueFalsePayload(), JsonPrimitive(true)))
        assertNull(TrueFalsePlugin.answerText(TrueFalsePayload(), JsonPrimitive(false)))
        assertNull(TrueFalsePlugin.answerText(TrueFalsePayload(), JsonObject(emptyMap())))
    }

    @Test
    fun 文案表三种语言键完整() {
        assertTrue(TrueFalseStrings.problems().isEmpty(), TrueFalseStrings.problems().joinToString())
    }
}
