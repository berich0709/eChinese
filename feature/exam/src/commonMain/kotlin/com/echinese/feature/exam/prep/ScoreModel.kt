package com.echinese.feature.exam.prep

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlin.math.roundToInt

/*
 * 预计分数详情（P21）的状态与计算。
 *
 * 数据只来自 Repositories：goal / scoreEstimate / scoreHistory（近 4 周）、
 * syllabus.questionTypes（题型名称与权重）、courses.courseForLevel（播放 id 的 courseId）与
 * courses.papers(section) + paper(id)（提分建议对应的题）。日期按设备时区算日历日。
 */

/** 曲线上的一个点：[x] 为 0–1 的日期位置，[y] 为 0–1 的分数位置。 */
internal data class ScorePointUi(
    val x: Float = 0f,
    val y: Float = 0f,
    val total: Double = 0.0,
)

/** 预计分数详情的不可变状态。 */
internal data class ScoreDetailUiState(
    val loaded: Boolean = false,
    val goalMissing: Boolean = false,
    val level: Int = 0,
    val score: ScoreEstimate? = null,
    val parts: List<PartUi> = emptyList(),
    val coverage: List<CoverageUi> = emptyList(),
    val suggestion: SuggestionUi? = null,
    /** 近 4 周预计分数（按日期升序，x / y 已归一化）。 */
    val history: List<ScorePointUi> = emptyList(),
    /** 近 4 周总分变化（最后一个点减第一个点）；不足两个点时为 null。 */
    val historyDelta: Int? = null,
    val courseId: String = "",
)

/** 把 repos 仓库的数据拼成 [ScoreDetailUiState]。 */
internal class ScoreDetailModel(
    private val repos: Repositories,
    private val clock: Clock,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
    private val suggestions = SuggestionSource(repos.courses)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<ScoreDetailUiState> = repos.study.goal()
        .flatMapLatest { goal ->
            if (goal == null) flowOf(ScoreDetailUiState(loaded = true, goalMissing = true)) else detailFlow(goal)
        }
        .distinctUntilChanged()

    private fun detailFlow(goal: Goal): Flow<ScoreDetailUiState> = flow {
        val level = goal.level
        val courseId = loadOrNull { repos.courses.courseForLevel(level, Purpose.primary(goal.purposes)) }?.id.orEmpty()
        val questionTypes = loadOrNull { repos.syllabus.questionTypes(level) }.orEmpty().associateBy { it.id }
        scoreFlow().collect { estimate ->
            val now = clock.nowMs()
            val to = localDate(now, zone)
            val from = to.minus(HISTORY_DAYS - 1, DateTimeUnit.DAY)
            val rawHistory = loadOrNull { repos.study.scoreHistory(from.toString(), to.toString()) }.orEmpty()
            val points = scoreHistoryPoints(rawHistory, from, to, estimate?.totalMax ?: 0.0)
            emit(
                scoreDetailState(
                    level = level,
                    estimate = estimate,
                    questionTypes = questionTypes,
                    suggestion = resolveSuggestion(estimate?.suggestion, questionTypes, suggestions, level),
                    history = points,
                    courseId = courseId,
                ),
            )
        }
    }

    private fun scoreFlow(): Flow<ScoreEstimate?> = repos.study.scoreEstimate().catch { e ->
        if (e is CancellationException) throw e
        emit(null)
    }
}

/** 把仓库数据拼成详情页状态（纯函数，单测直接调用）。 */
internal fun scoreDetailState(
    level: Int,
    estimate: ScoreEstimate?,
    questionTypes: Map<String, KnowledgePoint.QuestionType>,
    suggestion: SuggestionUi?,
    history: List<ScorePointUi>,
    courseId: String,
): ScoreDetailUiState = ScoreDetailUiState(
    loaded = true,
    level = level,
    score = estimate,
    parts = partRows(estimate, questionTypes),
    coverage = coverageRows(estimate?.coverage),
    suggestion = suggestion,
    history = history,
    historyDelta = historyDelta(history),
    courseId = courseId,
)

/**
 * 近 4 周的分数点：日期映射到 0–1 的横轴，分数映射到 0–totalMax 的纵轴。
 * 不在 [from, to] 内的快照跳过；[totalMax] 非法时用序列里的最高分兜底，避免除零。
 */
internal fun scoreHistoryPoints(
    history: List<ScoreEstimate>,
    from: LocalDate,
    to: LocalDate,
    totalMax: Double,
): List<ScorePointUi> {
    val span = (to.toEpochDays() - from.toEpochDays()).toInt().coerceAtLeast(1)
    val fallbackMax = history.maxOfOrNull { it.total }?.takeIf { it > 0.0 } ?: 1.0
    val max = if (totalMax > 0.0) totalMax else fallbackMax
    return history.mapNotNull { estimate ->
        val date = runCatching { LocalDate.parse(estimate.at) }.getOrNull() ?: return@mapNotNull null
        if (date < from || date > to) return@mapNotNull null
        val x = ((date.toEpochDays() - from.toEpochDays()).toFloat() / span).coerceIn(0f, 1f)
        val y = (estimate.total / max).toFloat().coerceIn(0f, 1f)
        ScorePointUi(x = x, y = y, total = estimate.total)
    }.sortedBy { it.x }
}

/** 近 4 周总分变化：最后一个点减第一个点，四舍五入；不足两个点时为 null。 */
internal fun historyDelta(points: List<ScorePointUi>): Int? {
    if (points.size < 2) return null
    return (points.last().total - points.first().total).roundToInt()
}

/** 总分进度（0–1）；满分为 0 时返回 0。 */
internal fun scoreFraction(estimate: ScoreEstimate): Float {
    if (estimate.totalMax <= 0.0) return 0f
    return (estimate.total / estimate.totalMax).toFloat().coerceIn(0f, 1f)
}

/** 及格线在进度条上的位置（0–1）；没有及格线或满分为 0 时为 null。 */
internal fun passFraction(estimate: ScoreEstimate): Float? {
    val passLine = estimate.passLine ?: return null
    if (estimate.totalMax <= 0.0) return null
    return (passLine / estimate.totalMax).toFloat().coerceIn(0f, 1f)
}

/** 「近 4 周」的窗口天数（含今天）。 */
internal const val HISTORY_DAYS = 28
