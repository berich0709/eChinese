package com.echinese.engine.exam.session

import com.echinese.core.model.ext.Position
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.Section
import com.echinese.core.model.play.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.SectionResult
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.encodeResponse
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

/**
 * 交卷判分（从 [DefaultExamSession] 拆出，保持单文件行数上限）：
 * 逐题按插件判分 → 汇总分部得分 / 待出分题 → 生成 [ExamResult]。
 */
internal fun examResult(
    paper: Paper,
    positions: List<Position>,
    responses: Map<String, Any>,
    resolve: (Position) -> Resolution,
    scoring: ScoringEngine,
    nowMs: Long,
    startedAtMs: Long,
): ExamResult {
    val scored = positions.map { position ->
        val step = stepAt(paper, position)
        ScoredItem(position, step, scoreItem(scoring, resolve(position), step, responses[step.id]))
    }
    val sectionResults = paper.sections.mapIndexed { index, section ->
        sectionResult(paper, section, scored.filter { it.position.section == index })
    }
    val total = sectionResults.sumOf { it.score }
    val passLine = paper.scoring.passLine
    return ExamResult(
        paperId = paper.id,
        total = total,
        totalMax = paper.scoring.totalMax,
        passed = passLine?.let { total >= it },
        sections = sectionResults,
        items = scored.associate { it.step.id to it.result },
        pendingItemIds = scored.filter { it.result is ScoreResult.Pending }.map { it.step.id },
        durationSec = ((nowMs - startedAtMs).coerceAtLeast(0) / 1000L).toInt(),
    )
}

private data class ScoredItem(val position: Position, val step: Step, val result: ScoreResult)

/** 题目在试卷中的位置；空题组不在 positions 里，所以这里一定存在。 */
private fun stepAt(paper: Paper, position: Position): Step =
    paper.sections[position.section].groups[position.group].items[position.item]

private fun scoreItem(
    scoring: ScoringEngine,
    resolution: Resolution,
    step: Step,
    response: Any?,
): ScoreResult {
    if (response == null) {
        val spec = step.scoring ?: return ScoreResult.Ungraded
        return ScoreResult.Graded(score = 0.0, max = unansweredMax(spec))
    }
    val playable = resolution as? Resolution.Playable ?: return ScoreResult.Ungraded
    return scoring.score(playable.step.scoring, encodeResponse(playable.plugin, response))
}

/**
 * 未作答题的满分，必须和该题判分规则一致，否则分部得分率的分母会被低估：
 * 规则参数里有 max 用 max；填空 / 多空题（per_blank）按空数（answers 的长度）；其余按 1。
 */
private fun unansweredMax(scoring: ScoringSpec): Double {
    val explicit = (scoring.spec["max"] as? JsonPrimitive)?.content?.toDoubleOrNull()
    if (explicit != null && explicit > 0.0) return explicit
    if (scoring.rule == PER_BLANK_RULE) {
        val blanks = (scoring.spec["answers"] as? JsonArray)?.size ?: 0
        if (blanks > 0) return blanks.toDouble()
    }
    return DEFAULT_ITEM_MAX
}

private fun sectionResult(paper: Paper, section: Section, items: List<ScoredItem>): SectionResult {
    val graded = items.mapNotNull { it.result as? ScoreResult.Graded }
    val correct = graded.count { it.correct }
    val configuredMax = paper.scoring.sectionMax[section.id]
    val score = if (configuredMax == null) {
        correct
    } else {
        val maxSum = graded.sumOf { it.max }
        if (maxSum <= 0.0) 0 else (graded.sumOf { it.score } / maxSum * configuredMax).roundToInt()
    }
    return SectionResult(
        sectionId = section.id,
        score = score,
        max = configuredMax ?: items.size,
        correct = correct,
        count = items.size,
    )
}

/** 填空 / 多空题的判分规则名；只有它的 answers 表示「每个空的可接受答案」。 */
private const val PER_BLANK_RULE = "per_blank"

/** 规则没有提供满分的题目按一题一分计。 */
private const val DEFAULT_ITEM_MAX = 1.0
