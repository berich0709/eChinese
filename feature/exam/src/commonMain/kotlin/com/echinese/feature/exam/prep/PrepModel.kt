package com.echinese.feature.exam.prep

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.calendarDaysBetween
import com.echinese.core.designsystem.i18n.formatShortDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.Goal
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.syllabus.Skill
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.math.roundToInt

/*
 * 备考首页（P20）的状态与计算。
 *
 * 数据只来自 Repositories（docs/tasks/V-15.md「数据」）：
 * - repos.study.goal / scoreEstimate：目标级别、预计分数（总分 / 分项 / 题型正确率）；
 * - repos.syllabus.questionTypes(级别)：题型名称、所属部分与权重（estimate.qtypes 只给 rate）；
 * - repos.courses.papers(级别, mock)：模考列表与最近一次成绩。
 * 日期一律按设备时区算日历日（Dates.kt）；界面只渲染 [PrepHomeUiState]，不含任何仓库调用。
 */

/** 分项顺序：听 / 读 / 写（与原型、考纲一致）。 */
internal val PART_ORDER: List<String> = listOf(Skill.LISTENING, Skill.READING, Skill.WRITING)

/** 一个分项：0–100 的分数与题型正确率。 */
internal data class PartUi(
    val part: String = Skill.LISTENING,
    val score: Double = 0.0,
    val qtypes: List<QtypeRateUi> = emptyList(),
) {
    val fraction: Float get() = (score / 100.0).toFloat().coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100).roundToInt()
}

/** 一个题型的正确率；名称与权重来自考纲，rate 来自预计分数。 */
internal data class QtypeRateUi(
    val qtypeId: String = "",
    val name: LocalizedText = LocalizedText.Empty,
    val part: String = "",
    val rate: Double = 0.0,
    val weight: Double = 0.0,
) {
    val ratePercent: Int get() = (rate * 100).roundToInt().coerceIn(0, 100)
    val weightPercent: Int get() = (weight * 100).roundToInt().coerceIn(0, 100)
}

/** 一张模考卷：标题、题数、时长与最近一次成绩（没做过时为 null）。 */
internal data class MockPaperUi(
    val id: String = "",
    val title: LocalizedText = LocalizedText.Empty,
    val questionCount: Int = 0,
    val durationSec: Int? = null,
    val lastScore: Double? = null,
    val lastTotalMax: Double = 0.0,
    val lastAtMs: Long? = null,
) {
    val taken: Boolean get() = lastScore != null && lastAtMs != null
}

/** 做过的卷才有「看报告」入口（要有上次分数和交卷时间）；没做过的卷只能整行点进去开考。 */
internal fun showReport(mock: MockPaperUi): Boolean = mock.taken

/** 备考首页的不可变状态；[loaded] 为 false 表示还在取数据（不渲染假数字）。 */
internal data class PrepHomeUiState(
    val loaded: Boolean = false,
    /** 没有目标：整页一张引导卡（预计分数要知道目标级别）。 */
    val goalMissing: Boolean = false,
    val level: Int = 0,
    val examDaysLeft: Int? = null,
    val score: ScoreEstimate? = null,
    val parts: List<PartUi> = emptyList(),
    val mocks: List<MockPaperUi> = emptyList(),
    /** 考前 4 周内才提示「建议每两周一次模考」。 */
    val showMockTip: Boolean = false,
)

/**
 * 把 repos 仓库的数据拼成 [PrepHomeUiState]。
 *
 * 目标变化时重新取考纲与模考卷；预计分数每次变化都重算整页，
 * 做完一组练习回到这页数字立刻刷新。辅助请求失败按空数据降级，不阻塞整页。
 */
internal class PrepModel(
    private val repos: Repositories,
    private val clock: Clock,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<PrepHomeUiState> = repos.study.goal()
        .flatMapLatest { goal ->
            if (goal == null) flowOf(PrepHomeUiState(loaded = true, goalMissing = true)) else homeFlow(goal)
        }
        .distinctUntilChanged()

    private fun homeFlow(goal: Goal): Flow<PrepHomeUiState> = flow {
        val level = goal.level
        val questionTypes = loadOrNull { repos.syllabus.questionTypes(level) }.orEmpty().associateBy { it.id }
        val mocks = loadOrNull { repos.courses.papers(level, PAPER_KIND_MOCK) }.orEmpty()
        scoreFlow().collect { estimate ->
            val now = clock.nowMs()
            emit(
                prepHomeState(
                    level = level,
                    examDaysLeft = examDaysLeft(goal.examDate, now, zone),
                    estimate = estimate,
                    questionTypes = questionTypes,
                    mocks = mocks,
                ),
            )
        }
    }

    private fun scoreFlow(): Flow<ScoreEstimate?> = repos.study.scoreEstimate().catch { e ->
        if (e is CancellationException) throw e
        emit(null)
    }
}

/** 把仓库数据拼成整页状态（纯函数，单测直接调用）。 */
internal fun prepHomeState(
    level: Int,
    examDaysLeft: Int?,
    estimate: ScoreEstimate?,
    questionTypes: Map<String, KnowledgePoint.QuestionType>,
    mocks: List<PaperSummary>,
): PrepHomeUiState = PrepHomeUiState(
    loaded = true,
    level = level,
    examDaysLeft = examDaysLeft,
    score = estimate,
    parts = partRows(estimate, questionTypes),
    mocks = mockRows(mocks),
    showMockTip = showMockTip(examDaysLeft),
)

/** 听 / 读 / 写三个分项；没有预计分数时返回空表（界面显示空态而不是假 0 分）。 */
internal fun partRows(
    estimate: ScoreEstimate?,
    questionTypes: Map<String, KnowledgePoint.QuestionType>,
): List<PartUi> {
    if (estimate == null) return emptyList()
    return PART_ORDER.map { part ->
        PartUi(
            part = part,
            score = (estimate.parts[part] ?: 0.0).coerceIn(0.0, 100.0),
            qtypes = questionTypeRows(part, estimate, questionTypes),
        )
    }
}

/** 某部分的题型正确率：顺序按考纲（estimate.qtypes 的顺序），名称 / 权重查考纲。 */
internal fun questionTypeRows(
    part: String,
    estimate: ScoreEstimate,
    questionTypes: Map<String, KnowledgePoint.QuestionType>,
): List<QtypeRateUi> = estimate.qtypes.mapNotNull { qtype ->
    val info = questionTypes[qtype.qtypeId] ?: return@mapNotNull null
    if (info.part != part) return@mapNotNull null
    QtypeRateUi(
        qtypeId = qtype.qtypeId,
        name = info.name,
        part = part,
        rate = qtype.rate,
        weight = info.examWeight,
    )
}

/** 模考列表；有成绩的排在前面（最近做过的优先），其余保持仓库顺序。 */
internal fun mockRows(papers: List<PaperSummary>): List<MockPaperUi> = papers
    .map { paper ->
        val result = paper.lastResult
        MockPaperUi(
            id = paper.id,
            title = paper.title,
            questionCount = paper.questionCount,
            durationSec = paper.durationSec,
            lastScore = result?.total,
            lastTotalMax = result?.totalMax ?: 0.0,
            lastAtMs = result?.atMs,
        )
    }
    .sortedWith(compareByDescending<MockPaperUi> { it.lastAtMs ?: Long.MIN_VALUE })

/** 最弱分项（分数最低）；并列取听 / 读 / 写顺序里的第一个。 */
internal fun weakestPart(parts: List<PartUi>): PartUi? = parts.minByOrNull { it.score }

/** 考前 4 周内（含考试当天）提示模考节奏；考试已过或没有考试日期时不提示。 */
internal fun showMockTip(examDaysLeft: Int?): Boolean = examDaysLeft != null && examDaysLeft in 0..MOCK_TIP_DAYS

/**
 * 模考一行的说明：做过显示「上次 138 分 · 11月10日」，没做过显示题数与时长（缺时长只显示题数）。
 * 日期按设备时区交给 Dates.kt 的短日期格式。
 */
internal fun mockSubtitle(mock: MockPaperUi, strings: Strings, zone: TimeZone = TimeZone.currentSystemDefault()): String {
    val atMs = mock.lastAtMs
    val score = mock.lastScore
    if (atMs != null && score != null) {
        return strings.format("exam.prep.mock_last", formatScore(score), strings.formatShortDate(atMs, zone))
    }
    val minutes = mock.durationSec?.takeIf { it > 0 }?.let { (it + 59) / 60 }
    return if (minutes != null) {
        strings.format("exam.prep.mock_meta", mock.questionCount, minutes)
    } else {
        strings.format("exam.prep.mock_meta_questions", mock.questionCount)
    }
}

/** 考试倒计时（日历日）；没有考试日期或格式不对时为 null（按设备时区，走 Dates.kt）。 */
internal fun examDaysLeft(examDate: String?, nowMs: Long, zone: TimeZone): Int? {
    val date = examDate?.takeIf { it.isNotBlank() }?.let { parseDate(it) } ?: return null
    return calendarDaysBetween(nowMs, date.atStartOfDayIn(zone).toEpochMilliseconds(), zone)
}

/** 分数显示：四舍五入到整数。 */
internal fun formatScore(value: Double): String = value.roundToInt().toString()

/** 带符号的增减：+11 / -3 / 0。 */
internal fun signedGain(value: Int): String = if (value >= 0) "+$value" else value.toString()

private fun parseDate(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()

/** 辅助请求失败按空数据降级；协程取消照常抛出，不吞掉。 */
internal suspend fun <T> loadOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** 试题卷类别（PaperSummary.kind）。 */
internal const val PAPER_KIND_MOCK = "mock"
internal const val PAPER_KIND_SECTION = "section"

/** 考前多少天内提示模考节奏。 */
private const val MOCK_TIP_DAYS = 28
