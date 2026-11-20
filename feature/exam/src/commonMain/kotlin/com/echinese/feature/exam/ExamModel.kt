package com.echinese.feature.exam

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.exam.PaperScoring
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

/** 考试 Tab 的界面状态（不可变）。 */
internal data class ExamUiState(
    val goal: LearningGoal? = null,
    /** 距考试还有几天；没有目标或没有考试日期时为 null。 */
    val daysLeft: Int? = null,
    /** 生成这份状态时的时钟快照，用于「N 天前」这类相对时间。 */
    val nowMs: Long = 0L,
    val predictedScore: Int? = null,
    val totalMax: Int = DEFAULT_TOTAL_MAX,
    val passLine: Int = DEFAULT_PASS_LINE,
    val mockPapers: List<ExamPaperUi> = emptyList(),
    val sectionPapers: List<ExamPaperUi> = emptyList(),
    val recent: List<ExamPaperUi> = emptyList(),
    /** 错题本里的题数（考试 Tab 的错题本入口）。 */
    val wrongCount: Int = 0,
) {
    companion object {
        const val DEFAULT_TOTAL_MAX = 300
        const val DEFAULT_PASS_LINE = 180
    }
}

/**
 * 把仓库数据拼成 [ExamUiState]：目标决定等级，等级决定试卷列表和预估分；
 * 及格线 / 满分取该等级第一张整卷模考的 scoring，取不到时用 300 / 180。
 * 距离考试天数用注入的 [Clock]，不直接读系统时间。
 */
internal class ExamModel(private val repos: Repositories, private val clock: Clock) {
    private var cachedScoring: Pair<String, PaperScoring>? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<ExamUiState> = repos.account.goal.flatMapLatest { goal ->
        val level = goal?.targetLevel ?: DEFAULT_LEVEL
        combine(
            repos.papers.papers(SUBJECT_ID, level),
            repos.papers.predictedScore(level),
            repos.entitlements.entitlements,
            repos.learning.wrongBook(),
        ) { papers, predicted, entitlements, wrongBook ->
            val now = clock.nowMs()
            val scoring = scoringFor(papers)
            val rows = papers.map { ExamPaperUi(it, paperRowState(it, entitlements, now)) }
            ExamUiState(
                goal = goal,
                daysLeft = goal?.examDateMs?.let { daysUntil(it, now) },
                nowMs = now,
                predictedScore = predicted,
                totalMax = scoring.totalMax,
                passLine = scoring.passLine ?: ExamUiState.DEFAULT_PASS_LINE,
                mockPapers = rows.filter { it.summary.kind == PAPER_KIND_MOCK },
                sectionPapers = rows.filter { it.summary.kind == PAPER_KIND_SECTION },
                recent = rows
                    .filter { it.summary.kind == PAPER_KIND_MOCK && it.summary.lastScore != null }
                    .sortedByDescending { it.summary.lastAtMs ?: 0L },
                wrongCount = wrongBook.size,
            )
        }
    }

    /** 及格线 / 满分取第一张整卷模考的 scoring；缓存住，权益变化时不重复请求。 */
    private suspend fun scoringFor(papers: List<PaperSummary>): PaperScoring {
        val firstMock = papers.firstOrNull { it.kind == PAPER_KIND_MOCK } ?: return DEFAULT_SCORING
        cachedScoring?.let { (id, scoring) -> if (id == firstMock.id) return scoring }
        val fetched = runCatching { repos.papers.paper(firstMock.id).scoring }.getOrNull()
        val valid = fetched?.takeIf { it.totalMax > 0 && (it.passLine ?: 0) > 0 }
        val result = valid ?: DEFAULT_SCORING
        cachedScoring = firstMock.id to result
        return result
    }

    private companion object {
        const val SUBJECT_ID = "hsk"
        const val DEFAULT_LEVEL = "HSK 4"
    }
}

private val DEFAULT_SCORING = PaperScoring(
    totalMax = ExamUiState.DEFAULT_TOTAL_MAX,
    passLine = ExamUiState.DEFAULT_PASS_LINE,
)
