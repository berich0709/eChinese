package com.echinese.feature.exam.result

import com.echinese.core.model.LangCode
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.SheetCell
import com.echinese.feature.exam.run.sectionTabLabel

/*
 * 成绩报告的纯逻辑：格子状态、分部待评分判断、用时分钟和用于渲染的分部 / 题号分组。
 * 不读 Compose、不读会话状态，方便在 commonTest 里直接覆盖边界情况。
 */

/** 作答详情里一格的状态；图例只有对 / 错 / 等评分三种。 */
internal enum class AnswerState { Correct, Wrong, Pending }

/** 一格题号。[number] 是整卷题号（从 1 开始）。 */
internal data class AnswerCellUi(val number: Int, val state: AnswerState)

/** 一个分部的题号网格；[title] 已经按界面语言拼好。 */
internal data class AnswerSectionUi(
    val title: String,
    val first: Int,
    val last: Int,
    val cells: List<AnswerCellUi>,
)

/** 分部得分卡的一行；[pending] 表示这个分部还有题在等老师 / AI 评分。 */
internal data class SectionScoreUi(
    val sectionId: String,
    val title: String,
    val score: Int,
    val max: Int,
    val pending: Boolean,
) {
    val fraction: Float get() = scoreFraction(score, max)
}

/** 单题判分 → 格子状态。未判分（空作答、展示类步骤、未知类型）按错处理。 */
internal fun answerState(result: ScoreResult?): AnswerState = when (result) {
    is ScoreResult.Pending -> AnswerState.Pending
    is ScoreResult.Graded -> if (result.correct) AnswerState.Correct else AnswerState.Wrong
    else -> AnswerState.Wrong
}

/** 这个分部里有没有题在待评分列表里。 */
internal fun sectionAwaiting(
    section: Int,
    cells: List<SheetCell>,
    pendingItemIds: Set<String>,
): Boolean = cells.any { it.position.section == section && it.itemId in pendingItemIds }

/** 用时分钟：不足一分钟按一分钟算，0 秒仍是 0 分钟。 */
internal fun durationMinutes(durationSec: Int): Int {
    val safe = durationSec.coerceAtLeast(0)
    return if (safe == 0) 0 else (safe + 59) / 60
}

/** 进度条比例；满分为 0 或数据非法时按 0 处理。 */
internal fun scoreFraction(score: Int, max: Int): Float {
    if (max <= 0) return 0f
    return (score.toFloat() / max.toFloat()).coerceIn(0f, 1f)
}

/** 把引擎的分部成绩和试卷分部标题拼成渲染用的行；分部标题缺失时退回 sectionId。 */
internal fun resultSectionScores(
    paper: Paper,
    result: ExamResult,
    sheet: List<SheetCell>,
    lang: LangCode,
): List<SectionScoreUi> {
    val pending = result.pendingItemIds.toSet()
    return result.sections.mapIndexed { index, sectionResult ->
        val section = paper.sections.getOrNull(index)
        SectionScoreUi(
            sectionId = sectionResult.sectionId,
            title = section?.let { sectionTabLabel(it.title, lang) } ?: sectionResult.sectionId,
            score = sectionResult.score,
            max = sectionResult.max,
            pending = sectionAwaiting(index, sheet, pending),
        )
    }
}

/** 按分部分组题号网格；没有题的分部不出现，顺序与整卷题号一致。 */
internal fun answerSections(
    paper: Paper,
    sheet: List<SheetCell>,
    items: Map<String, ScoreResult>,
    pendingItemIds: Set<String>,
    lang: LangCode,
): List<AnswerSectionUi> = sheet
    .groupBy { it.position.section }
    .toSortedMap()
    .mapNotNull { (index, sectionCells) ->
        val cells = sectionCells.sortedBy { it.number }
        if (cells.isEmpty()) return@mapNotNull null
        val section = paper.sections.getOrNull(index)
        AnswerSectionUi(
            title = section?.let { sectionTabLabel(it.title, lang) }.orEmpty(),
            first = cells.first().number,
            last = cells.last().number,
            cells = cells.map { cell ->
                AnswerCellUi(
                    number = cell.number,
                    state = if (cell.itemId in pendingItemIds) {
                        AnswerState.Pending
                    } else {
                        answerState(items[cell.itemId])
                    },
                )
            },
        )
    }
