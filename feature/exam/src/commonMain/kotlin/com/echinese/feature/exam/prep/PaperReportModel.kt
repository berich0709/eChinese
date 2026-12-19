package com.echinese.feature.exam.prep

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.study.PaperHistory
import com.echinese.core.designsystem.components.seal.SealTone
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperContent
import kotlin.math.roundToInt

/*
 * V-16：模考 / 分项报告（P23）的状态与计算。
 *
 * 数据只来自 Repositories 与本机成绩历史（[PaperHistory]）：
 * - 最近一次 PaperResult：总分 / 满分 / 分项得分 / 薄弱考点；
 * - 上一条 PaperResult：和上次比（↑↓）；
 * - repos.syllabus.pointsByIds：薄弱考点的名称（点一行去 P19 词条）。
 * 分数一律四舍五入到整数显示（与 P20 / P21 一致）；isEstimate 为 true 时标题带「估算」。
 */

/** 报告里的一个分项：得分、该分项满分与进度。 */
internal data class ReportPartUi(
    val part: String = "",
    val score: Double = 0.0,
    val max: Double = 0.0,
) {
    val fraction: Float get() = if (max <= 0.0) 0f else (score / max).toFloat().coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100).roundToInt()
}

/** 薄弱考点的一行；[point] 查不到时为 null（界面回退显示 id）。 */
internal data class WeakPointUi(
    val pointId: String = "",
    val point: KnowledgePoint? = null,
)

/** 与上次相比的方向。 */
internal enum class ScoreTrend { Up, Down, Same }

/** 和上次比的结论：上次总分、差值（四舍五入到整数）与方向。 */
internal data class LastComparison(
    val previous: Double = 0.0,
    val delta: Int = 0,
    val trend: ScoreTrend = ScoreTrend.Same,
)

/** 模考报告的不可变状态；[found] 为 false 表示这张卷还没有成绩。 */
internal data class PaperReportUiState(
    val loaded: Boolean = false,
    val found: Boolean = false,
    val paperId: String = "",
    val title: LocalizedText = LocalizedText.Empty,
    val result: PaperResult? = null,
    val parts: List<ReportPartUi> = emptyList(),
    val comparison: LastComparison? = null,
    val weakPoints: List<WeakPointUi> = emptyList(),
    /** 及格线（来自考纲级别）；为 null 时报告不盖通过 / 未通过印章。 */
    val passLine: Double? = null,
)

/** 和上次比：没有上次成绩时为 null；差值四舍五入到整数，正数 ↑、负数 ↓、相等 →。 */
internal fun compareWithLast(current: PaperResult?, previous: PaperResult?): LastComparison? {
    if (current == null || previous == null) return null
    val delta = (current.total - previous.total).roundToInt()
    return LastComparison(
        previous = previous.total,
        delta = delta,
        trend = when {
            delta > 0 -> ScoreTrend.Up
            delta < 0 -> ScoreTrend.Down
            else -> ScoreTrend.Same
        },
    )
}

/**
 * 分项得分条：按听 / 读 / 写的顺序，结果里出现但不在常见顺序里的分项排在后面（按 id 排序）。
 * 每个分项的满分 = 总分满分 / 分项数（与写成绩时 computePaperResult 的算法一致）。
 */
internal fun reportPartRows(result: PaperResult?): List<ReportPartUi> {
    val scores = result?.parts.orEmpty()
    if (result == null || scores.isEmpty()) return emptyList()
    val partMax = if (result.totalMax > 0.0) result.totalMax / scores.size else 0.0
    val ordered = PART_ORDER.filter { it in scores } +
        (scores.keys - PART_ORDER.toSet()).sorted()
    return ordered.map { part ->
        ReportPartUi(part = part, score = scores.getValue(part), max = partMax)
    }
}

/** 考点的显示名（内容数据，跟随界面语言）；查不到时回退 id。 */
internal fun pointLabel(point: KnowledgePoint?, pointId: String, lang: LangCode): String = when (point) {
    is KnowledgePoint.Word -> point.hanzi.ifBlank { pointId }
    is KnowledgePoint.Char -> point.char.ifBlank { pointId }
    is KnowledgePoint.Grammar -> point.title[lang].trim().ifBlank { point.pattern.ifBlank { pointId } }
    is KnowledgePoint.Topic -> point.title[lang].trim().ifBlank { pointId }
    is KnowledgePoint.QuestionType -> point.name[lang].trim().ifBlank { pointId }
    else -> pointId
}

/** 把成绩与考点拼成整页状态（纯函数，单测直接调用）。 */
internal fun paperReportState(
    paperId: String,
    paper: PaperContent?,
    current: PaperResult?,
    previous: PaperResult?,
    points: List<KnowledgePoint>,
    passLine: Double? = null,
): PaperReportUiState {
    if (current == null) return PaperReportUiState(loaded = true, paperId = paperId)
    val pointById = points.associateBy { it.id }
    return PaperReportUiState(
        loaded = true,
        found = true,
        paperId = paperId,
        title = paper?.title ?: LocalizedText.Empty,
        result = current,
        parts = reportPartRows(current),
        comparison = compareWithLast(current, previous),
        weakPoints = current.weakPointIds.map { pointId -> WeakPointUi(pointId, pointById[pointId]) },
        passLine = passLine,
    )
}

/**
 * 成绩报告的印章语义：成绩与及格线都有时，总分 ≥ 及格线盖 Pass，否则盖 Fail；
 * 没有及格线（或没有成绩）时不盖印章。纯函数，界面和测试都直接调用。
 */
internal fun reportSealTone(result: PaperResult?, passLine: Double?): SealTone? {
    if (result == null || passLine == null) return null
    return if (result.total >= passLine) SealTone.Pass else SealTone.Fail
}

/** 报告的数据来源：本机成绩历史 + repos 内容仓库。 */
internal class PaperReportModel(
    private val repos: Repositories,
    private val history: PaperHistory,
) {
    suspend fun load(paperId: String): PaperReportUiState {
        val results = loadOrNull { history.results(paperId, PaperHistory.DEFAULT_LIMIT) }.orEmpty()
        val current = results.firstOrNull() ?: return PaperReportUiState(loaded = true, paperId = paperId)
        val paper = loadOrNull { repos.courses.paper(paperId) }
        val passLine = paper?.let { content ->
            loadOrNull { repos.syllabus.levels() }
                ?.firstOrNull { it.level == content.level }
                ?.passLine
                ?.toDouble()
        }
        val points = loadOrNull { repos.syllabus.pointsByIds(current.weakPointIds) }.orEmpty()
        return paperReportState(
            paperId = paperId,
            paper = paper,
            current = current,
            previous = results.getOrNull(1),
            points = points,
            passLine = passLine,
        )
    }
}
