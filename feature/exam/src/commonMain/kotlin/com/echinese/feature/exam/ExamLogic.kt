package com.echinese.feature.exam

import com.echinese.core.designsystem.i18n.calendarDaysBetween
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.i18n.formatDaysAgo
import com.echinese.core.designsystem.i18n.formatDaysLeft
import kotlinx.datetime.TimeZone
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.commerce.ContentRef
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.commerce.covers
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.route.Route

/** 试卷在列表里的状态：免费、已完成、已拥有（兑换 / 购买）或锁定。 */
internal sealed interface PaperRowState {
    data object Free : PaperRowState
    data object Completed : PaperRowState
    data object Owned : PaperRowState
    data class Locked(val offerIds: List<String>) : PaperRowState
}

/** 试卷列表项：摘要 + 当前状态。 */
internal data class ExamPaperUi(
    val summary: PaperSummary,
    val state: PaperRowState,
)

internal const val PAPER_KIND_MOCK = "mock"
internal const val PAPER_KIND_SECTION = "section"
internal const val PAPER_PACK_SCOPE = "paper_pack"
internal const val PAPER_MODE_EXAM = "exam"
internal const val PAPER_MODE_PRACTICE = "practice"
internal const val DAY_MS = 86_400_000L

/**
 * 试卷状态判定：
 * - 有最近成绩的一律算已完成（列表里直接显示分数）；
 * - free 或没有 offerIds 的免费；
 * - 否则看权益 [covers]（按注入的时钟判断有效期），拥有则 Owned，没有则锁定。
 */
internal fun paperRowState(summary: PaperSummary, entitlements: List<Entitlement>, nowMs: Long): PaperRowState {
    if (summary.lastScore != null) return PaperRowState.Completed
    if (summary.free || summary.offerIds.isEmpty()) return PaperRowState.Free
    if (entitlements.covers(ContentRef(PAPER_PACK_SCOPE, summary.id), nowMs)) return PaperRowState.Owned
    return PaperRowState.Locked(summary.offerIds)
}

/** 点击试卷行去哪：分部练走练习模式；锁定的整卷模考打开解锁面板；其余进考试模式。 */
internal fun ExamPaperUi.route(): Route {
    if (summary.kind == PAPER_KIND_SECTION) return Route.PaperRoute(summary.id, PAPER_MODE_PRACTICE)
    return when (val current = state) {
        is PaperRowState.Locked -> Route.UnlockRoute(current.offerIds)
        else -> Route.PaperRoute(summary.id, PAPER_MODE_EXAM)
    }
}

/** 试卷行副标题：已完成显示成绩与通过情况，未完成显示题数与时长。 */
internal fun paperSubtitle(paper: ExamPaperUi, totalMax: Int, strings: Strings): String {
    if (paper.state == PaperRowState.Completed) {
        val score = paper.summary.lastScore ?: 0
        return when (paper.summary.lastPassed) {
            true -> strings.format("exam.done_pass", score, totalMax)
            false -> strings.format("exam.done_fail", score, totalMax)
            null -> strings.format("exam.done_scored", score, totalMax)
        }
    }
    val count = paper.summary.questionCount
    val minutes = paper.summary.durationSec?.let { (it + 59) / 60 }?.takeIf { it > 0 }
    return if (minutes == null) strings.format("exam.meta_questions", count) else strings.format("exam.meta", count, minutes)
}

/** 等级方块折行：HSK 4 → 两行「HSK」「4」；没有等级时返回空列表。 */
internal fun levelLines(level: String?): List<String> {
    val value = level?.trim().orEmpty()
    if (value.isEmpty()) return emptyList()
    val parts = value.split(' ', limit = 2)
    return if (parts.size == 2) parts else listOf(value)
}

/** 距考试的天数（按设备时区的日历日）：目标日 - 今天，已过期为负数。 */
internal fun daysUntil(targetMs: Long, nowMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): Int =
    calendarDaysBetween(nowMs, targetMs, zone)

/** 距今过去的天数（按设备时区的日历日），不会为负。 */
internal fun daysAgo(atMs: Long, nowMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): Int =
    calendarDaysBetween(atMs, nowMs, zone).coerceAtLeast(0)

/** 考试日期按界面语言格式化（设计系统 Dates.kt）。 */
internal fun formatExamDate(epochMs: Long, strings: Strings): String = strings.formatDate(epochMs)

internal fun formatDaysLeft(days: Int, strings: Strings): String = strings.formatDaysLeft(days)

internal fun formatDaysAgo(days: Int, strings: Strings): String = strings.formatDaysAgo(days)
