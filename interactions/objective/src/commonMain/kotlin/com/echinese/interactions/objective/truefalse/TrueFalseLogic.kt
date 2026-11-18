package com.echinese.interactions.objective.truefalse

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * 判断题的纯逻辑：从 exact 规则的 detail.expected 读标准答案，并计算对 / 错两个按钮的视觉状态。
 * 判分由 engine:scoring 负责，插件只消费结果，不在这里算分。
 */
object TrueFalseLogic {
    /** 标准答案来自 exact 规则的 detail.expected；缺失或坏数据返回 null，不误标对错。 */
    fun expected(result: ScoreResult?): Boolean? {
        val detail = (result as? ScoreResult.Graded)?.detail ?: return null
        val raw = detail["expected"] as? JsonPrimitive ?: return null
        return raw.booleanOrNull ?: raw.content.toBooleanStrictOrNull()
    }

    /**
     * 作答中：选中的按钮用品牌色；检查后（学习 / 复习）：标准答案标绿、误选标红，其余禁用。
     * 考试模式即使已经出分也不显示对错。
     */
    fun visualOf(
        answer: Boolean,
        response: Boolean?,
        phase: StepPhase,
        mode: StepMode,
        result: ScoreResult?,
    ): OptionVisual {
        val selected = response == answer
        val showResult = phase != StepPhase.Answering && mode != StepMode.Exam
        if (!showResult) return if (selected) OptionVisual.Selected else OptionVisual.Normal
        val expected = expected(result) ?: return if (selected) OptionVisual.Selected else OptionVisual.Disabled
        return when {
            answer == expected -> OptionVisual.Right
            selected -> OptionVisual.Wrong
            else -> OptionVisual.Disabled
        }
    }
}
