package com.echinese.feature.learn.study

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.data.learning.CloudReviewSummaryDto
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus

/** 首页生词速听条的一张小卡（M-B1 / M-B1b）。 */
internal data class HomeVocabItem(
    val pointId: String,
    val hanzi: String,
    val pinyin: String,
    val meaning: LocalizedText,
)

/** Figma v6 首页聚合附加态：避免把 StudyHomeModel.kt 撑过 400 行红线。 */
internal data class HomeV6Extras(
    val displayName: String = "",
    val guest: Boolean = true,
    val dueReviewCount: Int = 0,
    val todayStudyMinutes: Int = 0,
    val todayCompletedLessons: Int = 0,
    val vocabItems: List<HomeVocabItem> = emptyList(),
    val weekActiveDays: List<Boolean> = List(7) { false },
    val activePaperDraftId: String? = null,
    val recommendedPaperId: String? = null,
    val recommendedPaperTitle: LocalizedText = LocalizedText.Empty,
    val latestExamScore: Int? = null,
)

/**
 * 加载首页 v6 视图数据（任何单项失败均温和降级为空，不阻塞首页首帧）。
 * REQ-022：已登录非游客且注入 [cloudLearning] 时，融合云端 `review/summary` 的待复习数与
 * `overview` 的今日分钟 / 课数 / 7 日足迹；404 或离线时保留本地 `due <= now` 与本地统计。
 */
internal suspend fun loadHomeV6Extras(
    repos: Repositories,
    clock: Clock,
    courseId: String,
    level: Int,
    zone: TimeZone = TimeZone.currentSystemDefault(),
    cloudLearning: CloudLearningApi? = null,
): HomeV6Extras {
    val session = repos.account.session.value
    val isGuest = session == null || session.guest
    val states = safeLoad { repos.study.knowledgeStates().first() }.orEmpty()
    val nowMs = clock.nowMs()
    // REQ-012：待复习 = 到期的考点（due ≤ now），与书房 / 复习页同一口径。
    val localDueCount = homeDueCount(states.values, nowMs)
    val today = localDate(nowMs, zone).toString()
    val start = weekStartDate(nowMs, zone)
    val end = start.plus(6, DateTimeUnit.DAY)
    val summaries = safeLoad { repos.study.dailySummaries(start.toString(), end.toString()) }
    val localToday = summaries?.days?.firstOrNull { it.date == today }
    val localTodayMinutes = localToday?.minutes?.coerceAtLeast(0) ?: 0
    val localTodayLessons = localToday?.lessons?.coerceAtLeast(0) ?: 0
    val localActiveDates = summaries?.days
        ?.filter { it.minutes > 0 || it.attempts > 0 }
        ?.map { it.date }
        ?.toSet()
        .orEmpty()

    val cloudOverview: CloudLearningOverviewDto? = if (!isGuest && cloudLearning != null) {
        safeLoad { cloudLearning.overview() }
    } else {
        null
    }
    val cloudReview: CloudReviewSummaryDto? = if (!isGuest && cloudLearning != null) {
        safeLoad { cloudLearning.reviewSummary(subject = "zh") } ?: cloudOverview?.reviewSummary
    } else {
        null
    }

    val dueCount = cloudReview?.dueCount?.coerceAtLeast(0) ?: localDueCount
    val todayStudyMinutes = maxOf(localTodayMinutes, cloudOverview?.todayStudyMinutes?.coerceAtLeast(0) ?: 0)
    val todayCompletedLessons = maxOf(localTodayLessons, cloudOverview?.todayCompletedLessons?.coerceAtLeast(0) ?: 0)
    val activeDates = localActiveDates + cloudOverview?.activeDates7d.orEmpty()
    val weekDays = (0..6).map { offset -> start.plus(offset, DateTimeUnit.DAY).toString() in activeDates }

    val targetLevel = level.coerceAtLeast(1)
    val points = safeLoad { repos.syllabus.points(targetLevel, "word").first() }.orEmpty()
    val vocab = points.filterIsInstance<KnowledgePoint.Word>().take(5).map { w ->
        HomeVocabItem(
            pointId = w.id,
            hanzi = w.hanzi,
            pinyin = w.pinyin,
            meaning = w.meaning,
        )
    }

    val papers = safeLoad { repos.courses.papers(targetLevel, null) }.orEmpty()
    val draftPaperId = papers.firstOrNull { p ->
        safeLoad { repos.study.paperDraft(p.id) } != null
    }?.id
    val latestScore = papers.mapNotNull { it.lastResult?.total?.toInt() }.maxOrNull()
    val topPaper = papers.firstOrNull()

    return HomeV6Extras(
        displayName = session?.displayName.orEmpty(),
        guest = isGuest,
        dueReviewCount = dueCount,
        todayStudyMinutes = todayStudyMinutes,
        todayCompletedLessons = todayCompletedLessons,
        vocabItems = vocab,
        weekActiveDays = weekDays,
        activePaperDraftId = draftPaperId,
        recommendedPaperId = topPaper?.id,
        recommendedPaperTitle = topPaper?.title ?: LocalizedText.Empty,
        latestExamScore = latestScore,
    )
}

/** 首页「待复习」数：有 due 且已到期（due ≤ now）的考点；已标熟（due = null）与未到期的不算。 */
internal fun homeDueCount(states: Collection<KnowledgeState>, nowMs: Long): Int =
    states.count { state -> state.due?.let { it <= nowMs } == true }

private suspend fun <T> safeLoad(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
