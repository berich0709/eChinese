package com.echinese.feature.exam.books

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.exam.ExamAttemptListItemDto
import com.echinese.core.data.exam.ExamSummaryDto
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.Session
import com.echinese.feature.exam.prep.formatScore
import kotlinx.coroutines.CancellationException

/*
 * 书房模考书的「后端正式考试」区块（REQ-006 / REQ-021 / REQ-025）：
 * - 已登录且配置了 examApi 时并发拉 /v1/exam/exams 与 /v1/exam/attempts；
 * - 游客态且配置了 examApi 时拉公开只读 /v1/exam/public/exams 展示正式考试摘要，点击引导登录开考；
 * - 后端返回 404/403（未部署或无权限）、401 或离线时静默降级返回空列表，不报错不白屏，
 *   页面照常只展示本地演示卷。
 */

/** 书房模考里的一条后端正式考试展示模型。 */
internal data class OnlineExamRowUi(
    val examId: String,
    val title: String,
    /** 多语言考试标题（REQ-021；优先按当前语言展示，无则回退 [title]）。 */
    val localizedTitle: LocalizedText = LocalizedText.Empty,
    /** 若有未交卷作答（in_progress / preparing），点击直接接管续考。 */
    val activeAttemptId: String? = null,
    /** 最近一次已交卷作答（submitted / finalized），供直接查看报告。 */
    val latestCompletedAttemptId: String? = null,
    val latestScore: Double? = null,
    val latestMaxTotal: Double? = null,
    val gradingPending: Boolean = false,
    val partCount: Int = 0,
    val questionCount: Int = 0,
    val totalDurationSeconds: Int = 0,
    val totalScore: Double = 0.0,
    val passLine: Double? = null,
    val tags: List<String> = emptyList(),
    /** 游客浏览公开模考列表时为 true：点击后跳转登录页开考（REQ-025）。 */
    val requiresLogin: Boolean = false,
) {
    fun displayTitle(lang: LangCode): String =
        localizedTitle[lang].ifBlank { title.ifBlank { examId } }
}

/** 加载并合并正式考试与本人作答；游客态拉公开只读列表；未配置或后端不可用时静默返回空列表。 */
internal suspend fun loadOnlineExamRows(examApi: ExamApi?, session: Session?): List<OnlineExamRowUi> {
    if (examApi == null) return emptyList()
    if (session == null || session.guest) {
        val publicExams = safeExamCall { examApi.publicExams() }.orEmpty()
        return mergePublicOnlineExams(publicExams)
    }
    val exams = safeExamCall { examApi.exams() } ?: return emptyList()
    if (exams.isEmpty()) return emptyList()
    val attempts = safeExamCall { examApi.attempts() }.orEmpty()
    return mergeOnlineExams(exams, attempts)
}

/** 游客公开考试摘要转换（纯函数，单测直接覆盖）。 */
internal fun mergePublicOnlineExams(exams: List<ExamSummaryDto>): List<OnlineExamRowUi> =
    exams.map { exam ->
        OnlineExamRowUi(
            examId = exam.id,
            title = exam.title.ifBlank { exam.id },
            localizedTitle = normalizedLocalizedText(exam.localizedTitle),
            partCount = exam.partCount.coerceAtLeast(0),
            questionCount = exam.questionCount.coerceAtLeast(0),
            totalDurationSeconds = exam.totalDurationSeconds.coerceAtLeast(0),
            totalScore = exam.totalScore.coerceAtLeast(0.0),
            passLine = exam.passLine,
            tags = exam.tags,
            requiresLogin = true,
        )
    }

/** 纯合并逻辑（供单测直接调用）：为每场上线考试匹配未交卷 attempt 与最近成绩。 */
internal fun mergeOnlineExams(
    exams: List<ExamSummaryDto>,
    attempts: List<ExamAttemptListItemDto>,
): List<OnlineExamRowUi> {
    val byExam = attempts.groupBy { it.examId }
    return exams.map { exam ->
        val list = byExam[exam.id].orEmpty()
        val active = list.firstOrNull { it.status == "in_progress" || it.status == "preparing" }
        val completed = list.firstOrNull { it.status == "finalized" || it.status == "submitted" }
        OnlineExamRowUi(
            examId = exam.id,
            title = exam.title.ifBlank { exam.id },
            localizedTitle = normalizedLocalizedText(exam.localizedTitle),
            activeAttemptId = active?.id,
            latestCompletedAttemptId = completed?.id,
            latestScore = completed?.total,
            latestMaxTotal = completed?.maxTotal,
            gradingPending = completed != null && completed.status == "submitted" && completed.total == null,
            partCount = exam.partCount.coerceAtLeast(0),
            questionCount = exam.questionCount.coerceAtLeast(0),
            totalDurationSeconds = exam.totalDurationSeconds.coerceAtLeast(0),
            totalScore = exam.totalScore.coerceAtLeast(0.0),
            passLine = exam.passLine,
            tags = exam.tags,
            requiresLogin = false,
        )
    }
}

/** 正式考试摘要副行：按后端返回的新字段动态拼接「题数 · 时长 · 及格线」，缺省自动省略。 */
internal fun onlineExamMetaText(row: OnlineExamRowUi, strings: Strings): String {
    val parts = buildList {
        if (row.questionCount > 0) {
            add(strings.format("exam.books.online.meta_questions", row.questionCount))
        }
        if (row.totalDurationSeconds > 0) {
            val minutes = (row.totalDurationSeconds + 59) / 60
            add(strings.format("exam.books.online.meta_minutes", minutes))
        }
        row.passLine?.let { line ->
            add(strings.format("exam.books.online.meta_pass_line", formatScore(line)))
        }
    }
    return parts.joinToString(" · ")
}

@Composable
internal fun PapersOnlineSection(
    exams: List<OnlineExamRowUi>,
    onOpenExam: (examId: String, attemptId: String?) -> Unit,
    onRequireLogin: () -> Unit = {},
) {
    if (exams.isEmpty()) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EText(
            text = s["exam.books.online.section"],
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
        exams.forEach { row ->
            val cardClick: () -> Unit = if (row.requiresLogin) {
                onRequireLogin
            } else {
                { onOpenExam(row.examId, row.activeAttemptId) }
            }
            ECard(
                modifier = Modifier.fillMaxWidth(),
                onClick = cardClick,
                padding = PaddingValues(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusBadge(text = s["exam.books.online.badge"], tone = BadgeTone.Exam)
                        if (row.activeAttemptId != null) {
                            StatusBadge(text = s["exam.books.online.resume"], tone = BadgeTone.Gold)
                        } else if (row.gradingPending) {
                            StatusBadge(text = s["exam.books.online.grading"], tone = BadgeTone.Brand)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            EText(
                                text = row.displayTitle(s.lang),
                                style = TextStyles.Title,
                                color = t.colors.ink,
                                maxLines = 2,
                            )
                            val meta = onlineExamMetaText(row, s)
                            if (meta.isNotEmpty()) {
                                EText(text = meta, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
                            }
                            val score = row.latestScore
                            val max = row.latestMaxTotal
                            if (score != null && max != null && max > 0.0) {
                                EText(
                                    text = s.format("exam.books.online.score", formatScore(score), formatScore(max)),
                                    style = TextStyles.Small,
                                    color = t.colors.muted,
                                    maxLines = 1,
                                )
                            }
                        }
                        when {
                            row.requiresLogin -> Chip(
                                text = s["exam.books.online.login_to_start"],
                                tone = ChipTone.Brand,
                                onClick = onRequireLogin,
                            )
                            row.activeAttemptId != null -> Chip(
                                text = s["exam.books.online.resume"],
                                tone = ChipTone.Brand,
                                onClick = { onOpenExam(row.examId, row.activeAttemptId) },
                            )
                            row.latestCompletedAttemptId != null -> Chip(
                                text = s["exam.books.online.report"],
                                tone = ChipTone.Grey,
                                onClick = { onOpenExam(row.examId, row.latestCompletedAttemptId) },
                            )
                            else -> Chip(
                                text = s["exam.books.online.start"],
                                tone = ChipTone.Brand,
                                onClick = { onOpenExam(row.examId, null) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private suspend fun <T> safeExamCall(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    // 404/403/401/网络异常均静默降级，不报错不白屏。
    null
}
