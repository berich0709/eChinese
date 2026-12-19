package com.echinese.interactions.objective.choice

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.kit.AnswerMarkSpec
import com.echinese.engine.step.kit.choiceAnswerMark
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 单选的纯逻辑：标准答案 id 与提交后的选项标签。
 * 判分结果由引擎给（Graded.detail.expected 与 score >= max 表示整题答对），这里只消费。
 */
object ChoiceLogic {
    /** 标准答案（选项 id）；缺失或坏数据返回 null。 */
    fun expectedId(result: ScoreResult?): String? =
        ((result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonPrimitive)
            ?.takeIf { it.isString }
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }

    /**
     * 选项提交后的标签：学习 / 复习按对错标「你的答案 / 正确答案」，
     * 考试模式只给选中项标「你的答案」（不透露对错），作答中不标。
     */
    fun markOf(
        id: String,
        response: String?,
        phase: StepPhase,
        mode: StepMode,
        result: ScoreResult?,
    ): AnswerMarkSpec? {
        if (phase == StepPhase.Answering) return null
        val selected = id == response
        if (mode == StepMode.Exam) {
            return choiceAnswerMark(
                selected = selected,
                correct = null,
                allCorrect = false,
                graded = false,
                exam = true,
            )
        }
        val graded = result as? ScoreResult.Graded
        val expected = expectedId(result)
        return choiceAnswerMark(
            selected = selected,
            correct = expected?.let { id == it },
            allCorrect = graded?.correct == true,
            graded = graded != null,
            exam = false,
        )
    }
}
