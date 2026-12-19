package com.echinese.interactions.objective.multichoice

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.kit.AnswerMarkSpec
import com.echinese.engine.step.kit.choiceAnswerMark
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/** 多选作答：勾选的选项 id 列表，按判分约定编码为 {"answer": [...]}。 */
data class MultiChoiceResponse(val answer: List<String> = emptyList())

/**
 * 多选的纯逻辑：切换选中项、从判分结果读标准答案、算每个选项的视觉状态与提交后的答案标签。
 * 插件只负责界面；判分由 engine:scoring 的 set 规则做，这里只消费结果里的 detail.expected。
 */
object MultiChoiceLogic {
    /**
     * 点一下切换；全部取消时返回 null，引擎据此禁用「检查」。
     * [limit] 是精确选择数量（后端 selectCount）：选满后不能再加新的选项，但已选的仍可取消。
     */
    fun toggle(current: MultiChoiceResponse?, id: String, limit: Int? = null): MultiChoiceResponse? {
        val answer = current?.answer.orEmpty()
        val next = when {
            id in answer -> answer - id
            limit != null && answer.size >= limit -> answer
            else -> answer + id
        }
        return next.takeIf { it.isNotEmpty() }?.let(::MultiChoiceResponse)
    }

    fun isSelected(current: MultiChoiceResponse?, id: String): Boolean = id in current?.answer.orEmpty()

    /** 是否已选满 [limit]（没有限选时永远是 false）。 */
    fun isFull(current: MultiChoiceResponse?, limit: Int?): Boolean =
        limit != null && current?.answer.orEmpty().size >= limit

    /** 还差几项才选满 [limit]；没有限选返回 null，选满为 0。 */
    fun remaining(current: MultiChoiceResponse?, limit: Int?): Int? =
        limit?.let { (it - current?.answer.orEmpty().size).coerceAtLeast(0) }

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
        limit: Int? = null,
    ): OptionVisual {
        val selected = isSelected(response, id)
        val showResult = phase != StepPhase.Answering && mode != StepMode.Exam
        if (!showResult) {
            return when {
                selected -> OptionVisual.Selected
                // 作答中选满上限：其余选项不可再选（灰掉 / 不可点）。
                phase == StepPhase.Answering && isFull(response, limit) -> OptionVisual.Disabled
                else -> OptionVisual.Normal
            }
        }
        val expected = expectedIds(result)
        if (expected.isEmpty()) return if (selected) OptionVisual.Selected else OptionVisual.Disabled
        return when {
            id in expected -> OptionVisual.Right
            selected -> OptionVisual.Wrong
            else -> OptionVisual.Disabled
        }
    }

    /**
     * 选项提交后的标签（对齐网页 choice.tsx）：学习 / 复习按对错标「你的答案 / 正确答案」，
     * 整题答对只标选中的「你的答案」；考试模式只给选中项标「你的答案」（不透露对错）。
     */
    fun markOf(
        id: String,
        response: MultiChoiceResponse?,
        phase: StepPhase,
        mode: StepMode,
        result: ScoreResult?,
    ): AnswerMarkSpec? {
        if (phase == StepPhase.Answering) return null
        val selected = isSelected(response, id)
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
        val expected = expectedIds(result)
        return choiceAnswerMark(
            selected = selected,
            correct = if (expected.isEmpty()) null else id in expected,
            allCorrect = graded?.correct == true,
            graded = graded != null,
            exam = false,
        )
    }
}
