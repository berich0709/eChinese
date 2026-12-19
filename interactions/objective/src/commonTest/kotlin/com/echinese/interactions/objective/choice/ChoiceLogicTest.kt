package com.echinese.interactions.objective.choice

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.kit.AnswerMarkKind
import com.echinese.engine.step.kit.AnswerMarkTone
import com.echinese.engine.step.kit.optionLetter
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** XLG-CS-3 单选：字母序号与提交后的答案标签（对齐网页 choice.tsx / answer-marks.tsx）。 */
class ChoiceLogicTest {
    private fun graded(score: Double, expected: String): ScoreResult = ScoreResult.Graded(
        score = score,
        detail = buildJsonObject {
            put("expected", JsonPrimitive(expected))
        },
    )

    @Test
    fun 字母序号按位置从A开始() {
        assertEquals("A", optionLetter(0))
        assertEquals("B", optionLetter(1))
        assertEquals("C", optionLetter(2))
        assertEquals("Z", optionLetter(25))
        assertEquals("AA", optionLetter(26))
    }

    @Test
    fun 旧grid载荷仍能解码() {
        val payload = SingleChoice.decode(
            buildJsonObject {
                put("layout", "grid2")
                put(
                    "options",
                    buildJsonArray {
                        add(buildJsonObject { put("id", "a"); put("text", "河") })
                        add(buildJsonObject { put("id", "b"); put("text", "海") })
                    },
                )
            },
        )
        assertEquals(2, payload.options.size)
    }

    @Test
    fun 标准答案从expected解析_缺失或坏数据返回null() {
        assertEquals("b", ChoiceLogic.expectedId(graded(0.0, "b")))
        assertNull(ChoiceLogic.expectedId(null))
        assertNull(ChoiceLogic.expectedId(ScoreResult.Ungraded))
        assertNull(ChoiceLogic.expectedId(ScoreResult.Graded(0.0)))
        assertNull(ChoiceLogic.expectedId(ScoreResult.Graded(0.0, detail = JsonObject(emptyMap()))))
        assertNull(ChoiceLogic.expectedId(ScoreResult.Graded(0.0, detail = buildJsonObject { put("expected", JsonPrimitive(7)) })))
    }

    @Test
    fun 答错时正确项标正确答案_错选标你的答案() {
        val result = graded(0.0, "a")
        assertEquals(
            AnswerMarkKind.CorrectAnswer to AnswerMarkTone.Success,
            ChoiceLogic.markOf("a", "c", StepPhase.Checked, StepMode.Learn, result)?.let { it.kind to it.tone },
        )
        assertEquals(
            AnswerMarkKind.YourAnswer to AnswerMarkTone.Danger,
            ChoiceLogic.markOf("c", "c", StepPhase.Checked, StepMode.Learn, result)?.let { it.kind to it.tone },
        )
        assertNull(ChoiceLogic.markOf("b", "c", StepPhase.Checked, StepMode.Learn, result))
    }

    @Test
    fun 整题答对只标选中的你的答案() {
        val result = graded(1.0, "a")
        assertEquals(
            AnswerMarkKind.YourAnswer to AnswerMarkTone.Success,
            ChoiceLogic.markOf("a", "a", StepPhase.Checked, StepMode.Learn, result)?.let { it.kind to it.tone },
        )
        assertNull(ChoiceLogic.markOf("b", "a", StepPhase.Checked, StepMode.Learn, result))
    }

    @Test
    fun 作答中不标_考试模式只标你的答案不显示对错() {
        val result = graded(0.0, "a")
        assertNull(ChoiceLogic.markOf("a", "a", StepPhase.Answering, StepMode.Learn, result))
        assertEquals(
            AnswerMarkKind.YourAnswer to AnswerMarkTone.Neutral,
            ChoiceLogic.markOf("c", "c", StepPhase.Checked, StepMode.Exam, result)?.let { it.kind to it.tone },
        )
        assertNull(ChoiceLogic.markOf("a", "c", StepPhase.Checked, StepMode.Exam, result))
    }
}
