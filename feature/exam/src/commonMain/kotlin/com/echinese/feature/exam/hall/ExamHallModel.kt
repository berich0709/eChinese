package com.echinese.feature.exam.hall

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.PaperSummary
import com.echinese.feature.exam.run.syncPendingPaperResults
import kotlinx.coroutines.CancellationException

/** 模考大厅筛选分类（Figma M-B5）。 */
internal enum class ExamHallFilter(val labelKey: String) {
    All("exam.hall.filter.all"),
    Mock("exam.hall.filter.mock"),
    Section("exam.hall.filter.section"),
    Unit("exam.hall.filter.unit"),
}

internal data class ExamHallPaperItem(
    val id: String,
    val level: Int,
    val kind: String,
    val title: LocalizedText,
    val questionCount: Int,
    val durationMinutes: Int?,
    val lastScore: Int?,
    val passed: Boolean,
    val hasDraft: Boolean,
)

internal data class ExamHallUiState(
    val loaded: Boolean = false,
    val guest: Boolean = true,
    val level: Int = 1,
    val papers: List<ExamHallPaperItem> = emptyList(),
    val activeDraft: ExamHallPaperItem? = null,
    val takenCount: Int = 0,
    val passedCount: Int = 0,
    val latestScore: Int? = null,
)

/** 加载模考大厅全部试卷、草稿续考态与战绩汇总。 */
internal suspend fun loadExamHallState(repos: Repositories): ExamHallUiState {
    safe { syncPendingPaperResults(repos) }
    val session = repos.account.session.value
    val guest = session == null || session.guest
    val goalLevel = repos.study.goal().value?.level ?: 1
    val rawAll = safe { repos.courses.papers(null, null) }.orEmpty()
    val rawPapers = rawAll.ifEmpty {
        (1..3).flatMap { lvl -> safe { repos.courses.papers(lvl, null) }.orEmpty() }
    }.distinctBy { it.id }

    val items = rawPapers.sortedWith(compareBy<PaperSummary>({ it.level }, { it.id })).map { p ->
        val draft = safe { repos.study.paperDraft(p.id) } != null
        val result = p.lastResult
        val score = result?.total?.toInt()
        val passLine = result?.totalMax?.takeIf { it > 0.0 }?.let { it * 0.6 } ?: 120.0
        val passed = result != null && result.total >= passLine
        ExamHallPaperItem(
            id = p.id,
            level = p.level.coerceAtLeast(1),
            kind = p.kind,
            title = p.title,
            questionCount = p.questionCount,
            durationMinutes = p.durationSec?.takeIf { it > 0 }?.let { (it + 59) / 60 },
            lastScore = score,
            passed = passed,
            hasDraft = draft,
        )
    }

    val done = items.filter { it.lastScore != null }
    return ExamHallUiState(
        loaded = true,
        guest = guest,
        level = goalLevel,
        papers = items,
        activeDraft = items.firstOrNull { it.hasDraft },
        takenCount = done.size,
        passedCount = done.count { it.passed },
        latestScore = done.firstOrNull()?.lastScore,
    )
}

internal fun filterExamHallPapers(
    papers: List<ExamHallPaperItem>,
    filter: ExamHallFilter,
): List<ExamHallPaperItem> = when (filter) {
    ExamHallFilter.All -> papers
    ExamHallFilter.Mock -> papers.filter { it.kind == "mock" }
    ExamHallFilter.Section -> papers.filter { it.kind == "section" }
    ExamHallFilter.Unit -> papers.filter { it.kind == "unit_test" || it.kind == "quick" }
}

private suspend fun <T> safe(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
