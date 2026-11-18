package com.echinese.interactions.objective.multichoice

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/** 多选作答：勾选的选项 id 列表，按判分约定编码为 {"answer": [...]}。 */
data class MultiChoiceResponse(val answer: List<String> = emptyList())

/**
 * 多选的纯逻辑：切换选中项、从判分结果读标准答案、算每个选项的视觉状态。
 * 插件只负责界面；判分由 engine:scoring 的 set 规则做，这里只消费结果里的 detail.expected。
 */
object MultiChoiceLogic {
    /** 点一下切换；全部取消时返回 null，引擎据此禁用「检查」。 */
    fun toggle(current: MultiChoiceResponse?, id: String): MultiChoiceResponse? {
        val answer = current?.answer.orEmpty()
        val next = if (id in answer) answer - id else answer + id
        return next.takeIf { it.isNotEmpty() }?.let(::MultiChoiceResponse)
    }

    fun isSelected(current: MultiChoiceResponse?, id: String): Boolean = id in current?.answer.orEmpty()

    /** 标准答案来自 set 规则的 detail.expected；缺失或坏数据返回空集合，不标红。 */
    fun expectedIds(result: ScoreResult?): Set<String> {
        val detail = (result as? ScoreResult.Graded)?.detail ?: return emptySet()
        return (detail["expected"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.content?.takeIf(String::isNotBlank) }
            .toSet()
    }

    /**
     * 作答中：选中的品牌色；检查后（学习 / 复习）：应选标绿、误选标红，其余禁用；
     * 考试模式即使已出分也不显示对错。
     */
    fun visualOf(
        id: String,
        response: MultiChoiceResponse?,
        phase: StepPhase,
        mode: StepMode,
        result: ScoreResult?,
    ): OptionVisual {
        val selected = isSelected(response, id)
        val showResult = phase != StepPhase.Answering && mode != StepMode.Exam
        if (!showResult) return if (selected) OptionVisual.Selected else OptionVisual.Normal
        val expected = expectedIds(result)
        if (expected.isEmpty()) return if (selected) OptionVisual.Selected else OptionVisual.Disabled
        return when {
            id in expected -> OptionVisual.Right
            selected -> OptionVisual.Wrong
            else -> OptionVisual.Disabled
        }
    }
}
