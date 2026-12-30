package com.echinese.feature.learn.lesson

import com.echinese.core.model.play.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonAnswer
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepResolver

/**
 * 答题纸上的一格 = 一道作答类步骤。展示类步骤（词卡、讲解卡）不进答题纸；
 * 只有判分为 [ScoreResult.Graded] 且答对的才算对，其余未判分 / 跳过 / 没有记录的都算未作答。
 */
internal enum class AnswerMark { Correct, Wrong, Submitted, Unanswered }

/** 答题纸的一格：[number] 是答题纸上的题号（从 1 开始，只数作答类步骤）。 */
internal data class AnswerSheetCell(
    val number: Int,
    val step: Step,
    val answer: LessonAnswer?,
    val mark: AnswerMark,
)

/** 答题纸的统计：对 / 错 / 已提交待评 / 未作答。 */
internal data class AnswerSheetSummary(
    val correct: Int,
    val wrong: Int,
    val unanswered: Int,
    val submitted: Int = 0,
)

/**
 * 用本次课的 [steps] 和引擎记录的逐题作答 [answers] 生成答题纸。
 * 作答记录按 stepId 对齐（同一题重复检查时取最后一条记录的场景由引擎保证不会发生），
 * 课程里没有作答记录的题（跳过、没做到）保留为未作答格。
 */
internal fun answerSheetCells(
    steps: List<Step>,
    answers: List<LessonAnswer>,
    catalog: StepCatalog?,
): List<AnswerSheetCell> {
    val byStep = answers.associateBy { it.stepId }
    var number = 0
    return steps.mapNotNull { step ->
        if (!isAnswerable(step, catalog)) return@mapNotNull null
        number += 1
        val answer = byStep[step.id]
        AnswerSheetCell(number = number, step = step, answer = answer, mark = markOf(answer))
    }
}

internal fun answerSheetSummary(cells: List<AnswerSheetCell>): AnswerSheetSummary =
    AnswerSheetSummary(
        correct = cells.count { it.mark == AnswerMark.Correct },
        wrong = cells.count { it.mark == AnswerMark.Wrong },
        unanswered = cells.count { it.mark == AnswerMark.Unanswered },
        submitted = cells.count { it.mark == AnswerMark.Submitted },
    )

/**
 * 能进答题纸的步骤：有作答能力。
 * 没有步骤目录时（例如宿主没装配插件）退回「有判分规则的步骤」，让答题纸至少能画出格子；
 * 有目录时问插件，避免把不判分的展示类步骤算进题号。
 */
private fun isAnswerable(step: Step, catalog: StepCatalog?): Boolean {
    if (catalog == null) return step.scoring != null
    val playable = StepResolver.resolve(step, catalog, StepMode.Learn) as? Resolution.Playable ?: return false
    return playable.plugin.answerable
}

private fun markOf(answer: LessonAnswer?): AnswerMark {
    if (answer == null || answer.skipped) return AnswerMark.Unanswered
    return when (val res = answer.result) {
        is ScoreResult.Graded -> if (res.correct) AnswerMark.Correct else AnswerMark.Wrong
        is ScoreResult.Pending -> AnswerMark.Submitted
        else -> AnswerMark.Unanswered
    }
}
