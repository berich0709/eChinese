package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.echinese.core.data.ai.CloudAiDiagnosticReportDto
import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.pickCloudLocalizedText
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * 正式考试出分后的「AI 母语诊断报告」卡片（REQ-024，对应 POST /v1/learning/ai/exam-diagnostics/{attemptId}）。
 * 拆成独立小组件保持 OnlineExamResultScreen ≤ 400 行。
 */

internal sealed interface OnlineExamDiagnosisUiState {
    data object Idle : OnlineExamDiagnosisUiState
    data object Loading : OnlineExamDiagnosisUiState
    data class Ready(val report: CloudAiDiagnosticReportDto) : OnlineExamDiagnosisUiState
    data class Failed(val errorKind: CloudAiErrorKind) : OnlineExamDiagnosisUiState
}

/** 模考 AI 诊断错误分类 → 友好三语文案键（纯函数，单测直接断言 403 / 404 / 429 / 离线映射）。 */
internal fun examDiagnosisErrorKey(kind: CloudAiErrorKind): String = when (kind) {
    CloudAiErrorKind.EmailVerificationRequired -> "exam.hall.online.ai.error_verify"
    CloudAiErrorKind.Forbidden -> "exam.hall.online.ai.error_forbidden"
    CloudAiErrorKind.NotFound -> "exam.hall.online.ai.error_not_found"
    CloudAiErrorKind.QuotaExceeded, CloudAiErrorKind.RateLimited -> "exam.hall.online.ai.error_quota"
    CloudAiErrorKind.Unauthenticated -> "exam.hall.online.ai.error_unauth"
    CloudAiErrorKind.Offline -> "exam.hall.online.ai.error_offline"
    else -> "exam.hall.online.ai.error_unavailable"
}

internal fun examDiagnosisCanRetry(kind: CloudAiErrorKind): Boolean =
    kind != CloudAiErrorKind.QuotaExceeded &&
        kind != CloudAiErrorKind.NotFound &&
        kind != CloudAiErrorKind.EmailVerificationRequired &&
        kind != CloudAiErrorKind.Forbidden

@Composable
internal fun OnlineExamDiagnosisCard(
    state: OnlineExamDiagnosisUiState,
    onGenerate: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(0.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(DiagnosisRailWidth).fillMaxHeight().background(t.colors.ai))
            Column(
                Modifier.weight(1f).padding(t.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusBadge(
                        text = s["exam.hall.online.ai.badge"],
                        tone = BadgeTone.Ai,
                        icon = EIcons.Spark,
                    )
                    if (state is OnlineExamDiagnosisUiState.Ready && state.report.cached) {
                        EText(
                            text = s["exam.hall.online.ai.cached"],
                            style = TextStyles.Micro,
                            color = t.colors.muted,
                            maxLines = 1,
                        )
                    }
                }
                when (state) {
                    OnlineExamDiagnosisUiState.Idle -> {
                        EText(
                            text = s["exam.hall.online.ai.desc"],
                            style = TextStyles.Small,
                            color = t.colors.ink2,
                        )
                        GhostButton(
                            text = s["exam.hall.online.ai.generate"],
                            onClick = onGenerate,
                            color = t.colors.ai,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OnlineExamDiagnosisUiState.Loading -> {
                        EText(
                            text = s["exam.hall.online.ai.loading"],
                            style = TextStyles.Small,
                            color = t.colors.ai,
                        )
                    }
                    is OnlineExamDiagnosisUiState.Failed -> {
                        EText(
                            text = s[examDiagnosisErrorKey(state.errorKind)],
                            style = TextStyles.Small,
                            color = t.colors.badDark,
                        )
                        if (examDiagnosisCanRetry(state.errorKind)) {
                            GhostButton(
                                text = s["exam.hall.online.ai.retry"],
                                onClick = onGenerate,
                                color = t.colors.ai,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    is OnlineExamDiagnosisUiState.Ready -> {
                        ExamDiagnosisReportContent(state.report)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamDiagnosisReportContent(report: CloudAiDiagnosticReportDto) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    if (report.headline.isNotBlank()) {
        EText(text = report.headline, style = TextStyles.Title, color = t.colors.ink)
    }
    if (report.summary.isNotBlank()) {
        EText(text = report.summary, style = TextStyles.Small, color = t.colors.ink2)
    }
    if (report.strengths.isNotEmpty()) {
        ExamBulletGroup(
            title = s["exam.hall.online.ai.strengths"],
            lines = report.strengths,
            accent = t.colors.okDark,
        )
    }
    if (report.weaknesses.isNotEmpty()) {
        ExamBulletGroup(
            title = s["exam.hall.online.ai.weaknesses"],
            lines = report.weaknesses,
            accent = t.colors.badDark,
        )
    }
    if (report.weakWords.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(text = s["exam.hall.online.ai.weak_words"], style = TextStyles.Micro, color = t.colors.goldDark)
            report.weakWords.take(MAX_WEAK_WORDS).forEach { w ->
                val head = buildString {
                    append(w.text?.takeIf { it.isNotBlank() } ?: w.entryId)
                    w.pinyin?.takeIf { it.isNotBlank() }?.let { append(" ($it)") }
                }
                val shape = RoundedCornerShape(t.radii.sm)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(t.colors.aiSoft, shape)
                        .padding(horizontal = t.spacing.md, vertical = t.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    EText(text = head, style = TextStyles.Small, color = t.colors.ink)
                    if (w.tip.isNotBlank()) {
                        EText(text = w.tip, style = TextStyles.Micro, color = t.colors.ink2)
                    }
                }
            }
        }
    }
    if (report.actionSteps.isNotEmpty()) {
        ExamBulletGroup(
            title = s["exam.hall.online.ai.actions"],
            lines = report.actionSteps,
            accent = t.colors.ai,
        )
    }
    if (report.remedialLessons.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(text = s["exam.hall.online.ai.remedial"], style = TextStyles.Micro, color = t.colors.brandInk)
            report.remedialLessons.take(MAX_REMEDIAL_ITEMS).forEach { lesson ->
                val courseTitle = pickCloudLocalizedText(lesson.courseTitle, s.lang).ifBlank { lesson.courseId }
                val lessonTitle = pickCloudLocalizedText(lesson.lessonTitle, s.lang).ifBlank { lesson.lessonId }
                EText(
                    text = "• $courseTitle · $lessonTitle",
                    style = TextStyles.Small,
                    color = t.colors.ink2,
                )
            }
        }
    }
    EText(
        text = s["exam.hall.online.ai.disclaimer"],
        style = TextStyles.Micro,
        color = t.colors.muted,
    )
}

@Composable
private fun ExamBulletGroup(title: String, lines: List<String>, accent: Color) {
    val t = LocalTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        EText(text = title, style = TextStyles.Micro, color = accent)
        lines.forEach { line ->
            EText(text = "• $line", style = TextStyles.Small, color = t.colors.ink2)
        }
    }
}

private val DiagnosisRailWidth = 4.dp
private const val MAX_WEAK_WORDS = 6
private const val MAX_REMEDIAL_ITEMS = 4
