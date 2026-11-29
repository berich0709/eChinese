package com.echinese.feature.exam.prep

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.study.PaperHistory
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.study.Purpose
import kotlin.math.roundToInt

/*
 * V-16：模考 / 分项报告（P23）的状态与计算。
 *
 * 数据只来自 Repositories 与本机成绩历史（[PaperHistory]）：
 * - 最近一次 PaperResult：总分 / 满分 / 分项得分 / 薄弱考点；
 * - 上一条 PaperResult：和上次比（↑↓）；
 * - repos.syllabus.pointsByIds：薄弱考点的名称（点一行去 P19 词条）；
 * - repos.courses.paper(id)：薄弱考点对应的题（用 PlayIds.items("weak", …) 立刻练）；
 * - repos.courses.courseForLevel：拼练习播放 id 需要的 repos 课程 id。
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
    val weakPlayId: String? = null,
    val courseId: String = "",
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

/** 薄弱考点对应的题：按卷内顺序取挂了这些考点的题，最多 [limit] 道（去重）。 */
internal fun weakItemIds(paper: PaperContent?, weakPointIds: List<String>, limit: Int): List<String> {
    if (paper == null || weakPointIds.isEmpty() || limit <= 0) return emptyList()
    val weak = weakPointIds.toSet()
    val ids = LinkedHashSet<String>()
    for (group in paper.parts.flatMap { it.groups }) {
        for (item in group.items) {
            if (item.allPointIds.any { it in weak }) ids += item.id
            if (ids.size >= limit) return ids.toList()
        }
    }
    return ids.toList()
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

/** 把成绩、考点与课程拼成整页状态（纯函数，单测直接调用）。 */
internal fun paperReportState(
    paperId: String,
    paper: PaperContent?,
    current: PaperResult?,
    previous: PaperResult?,
    points: List<KnowledgePoint>,
    courseId: String,
    weakItems: List<String>,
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
        weakPlayId = if (courseId.isEmpty() || weakItems.isEmpty()) null else PlayIds.items(WEAK_KEY, weakItems),
        courseId = courseId,
    )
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
        val level = paper?.level ?: 0
        val purpose = repos.study.goal().value?.let { Purpose.primary(it.purposes) } ?: Purpose.EXAM
        val points = loadOrNull { repos.syllabus.pointsByIds(current.weakPointIds) }.orEmpty()
        val courseId = loadOrNull { repos.courses.courseForLevel(level, purpose) }?.id.orEmpty()
        val weak = weakItemIds(paper, current.weakPointIds, WEAK_ITEM_LIMIT)
        return paperReportState(
            paperId = paperId,
            paper = paper,
            current = current,
            previous = results.getOrNull(1),
            points = points,
            courseId = courseId,
            weakItems = weak,
        )
    }
}

/** 「加入今天」的播放 key：练习来源（AttemptRecorder 记为 DRILL）。 */
private const val WEAK_KEY = "weak"

/** 一次最多把多少道薄弱题放进练习（少量多练，别一次抛出整张卷）。 */
private const val WEAK_ITEM_LIMIT = 10
