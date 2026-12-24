package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.ai.CloudAiDiagnosticReportDto
import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.CloudRemedialLessonDto
import com.echinese.core.data.ai.pickCloudLocalizedText
import com.echinese.core.data.placement.CloudPlacementAttemptSummaryDto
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
 * 定级结果页的「AI 母语诊断报告」卡片（REQ-023）：
 * 仅当已登录用户存在云端摸底档案时展示；无云端档案或 404 时保持 Hidden 静默不显示，
 * 不干扰既有本地 3 目的快测与截图测试。
 */

/** 定级结果页 AI 母语诊断卡片状态机。 */
internal sealed interface PlacementAiDiagnosisUiState {
    /** 无云端摸底档案 / 未登录 / 404 / 未接入云端接口：静默隐藏。 */
    data object Hidden : PlacementAiDiagnosisUiState

    /** 检测到云端摸底档案，等待用户一键触发生成诊断报告。 */
    data class Available(val attempt: CloudPlacementAttemptSummaryDto) : PlacementAiDiagnosisUiState

    /** 正在拉取或生成 AI 母语诊断报告。 */
    data class Loading(val attempt: CloudPlacementAttemptSummaryDto) : PlacementAiDiagnosisUiState

    /** 已拿到持久化或新生成的 AI 母语诊断报告。 */
    data class Ready(
        val attempt: CloudPlacementAttemptSummaryDto,
        val report: CloudAiDiagnosticReportDto,
    ) : PlacementAiDiagnosisUiState

    /** 生成失败（配额耗尽 / 离线 / 暂不可用等）；允许在可恢复场景下重试。 */
    data class Failed(
        val attempt: CloudPlacementAttemptSummaryDto,
        val errorKind: CloudAiErrorKind,
    ) : PlacementAiDiagnosisUiState
}

/** 根据云端错误分类返回对应三语文案键（纯函数，便于单测验证）。 */
internal fun placementAiErrorKey(kind: CloudAiErrorKind): String = when (kind) {
    CloudAiErrorKind.QuotaExceeded, CloudAiErrorKind.RateLimited -> "account.onboard.ai.error_quota"
    CloudAiErrorKind.EmailVerificationRequired, CloudAiErrorKind.Forbidden -> "account.onboard.ai.error_forbidden"
    CloudAiErrorKind.Offline -> "account.onboard.ai.error_offline"
    else -> "account.onboard.ai.error_unavailable"
}

@Composable
internal fun PlacementAiDiagnosisCard(
    state: PlacementAiDiagnosisUiState,
    onGenerate: () -> Unit,
    onOpenRemedialLesson: ((courseId: String, lessonId: String) -> Unit)? = null,
) {
    if (state is PlacementAiDiagnosisUiState.Hidden) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    val attempt = when (state) {
        is PlacementAiDiagnosisUiState.Available -> state.attempt
        is PlacementAiDiagnosisUiState.Loading -> state.attempt
        is PlacementAiDiagnosisUiState.Ready -> state.attempt
        is PlacementAiDiagnosisUiState.Failed -> state.attempt
        PlacementAiDiagnosisUiState.Hidden -> return
    }

    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(0.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(AiRailWidth).fillMaxHeight().background(t.colors.ai))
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
                        text = s["account.onboard.ai.badge"],
                        tone = BadgeTone.Ai,
                        icon = EIcons.Spark,
                    )
                    EText(
                        text = s.format(
                            "account.onboard.ai.bands",
                            attempt.oral.band,
                            attempt.literacy.band,
                        ),
                        style = TextStyles.Micro,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
                when (state) {
                    is PlacementAiDiagnosisUiState.Available -> {
                        EText(
                            text = s["account.onboard.ai.prompt"],
                            style = TextStyles.Small,
                            color = t.colors.ink2,
                        )
                        GhostButton(
                            text = s["account.onboard.ai.generate"],
                            onClick = onGenerate,
                            color = t.colors.ai,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    is PlacementAiDiagnosisUiState.Loading -> {
                        EText(
                            text = s["account.onboard.ai.loading"],
                            style = TextStyles.Small,
                            color = t.colors.ai,
                        )
                    }
                    is PlacementAiDiagnosisUiState.Failed -> {
                        EText(
                            text = s[placementAiErrorKey(state.errorKind)],
                            style = TextStyles.Small,
                            color = t.colors.badDark,
                        )
                        if (state.errorKind != CloudAiErrorKind.QuotaExceeded) {
                            GhostButton(
                                text = s["account.onboard.ai.retry"],
                                onClick = onGenerate,
                                color = t.colors.ai,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    is PlacementAiDiagnosisUiState.Ready -> {
                        DiagnosisReportBody(
                            report = state.report,
                            onOpenRemedialLesson = onOpenRemedialLesson,
                        )
                    }
                    PlacementAiDiagnosisUiState.Hidden -> Unit
                }
            }
        }
    }
}

@Composable
private fun DiagnosisReportBody(
    report: CloudAiDiagnosticReportDto,
    onOpenRemedialLesson: ((courseId: String, lessonId: String) -> Unit)?,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    if (report.headline.isNotBlank()) {
        EText(text = report.headline, style = TextStyles.Title, color = t.colors.ink)
    }
    if (report.summary.isNotBlank()) {
        EText(text = report.summary, style = TextStyles.Small, color = t.colors.ink2)
    }
    if (report.strengths.isNotEmpty()) {
        BulletSection(
            title = s["account.onboard.ai.strengths"],
            items = report.strengths,
            accent = t.colors.okDark,
        )
    }
    if (report.weaknesses.isNotEmpty()) {
        BulletSection(
            title = s["account.onboard.ai.weaknesses"],
            items = report.weaknesses,
            accent = t.colors.badDark,
        )
    }
    if (report.actionSteps.isNotEmpty()) {
        BulletSection(
            title = s["account.onboard.ai.actions"],
            items = report.actionSteps,
            accent = t.colors.ai,
        )
    }
    if (report.remedialLessons.isNotEmpty()) {
        RemedialLessonsSection(
            lessons = report.remedialLessons,
            onOpenRemedialLesson = onOpenRemedialLesson,
        )
    }
    EText(
        text = s["account.onboard.ai.disclaimer"],
        style = TextStyles.Micro,
        color = t.colors.muted,
    )
}

@Composable
private fun BulletSection(
    title: String,
    items: List<String>,
    accent: androidx.compose.ui.graphics.Color,
) {
    val t = LocalTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        EText(text = title, style = TextStyles.Micro, color = accent)
        items.forEach { line ->
            EText(text = "• $line", style = TextStyles.Small, color = t.colors.ink2)
        }
    }
}

@Composable
private fun RemedialLessonsSection(
    lessons: List<CloudRemedialLessonDto>,
    onOpenRemedialLesson: ((courseId: String, lessonId: String) -> Unit)?,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        EText(text = s["account.onboard.ai.remedial"], style = TextStyles.Micro, color = t.colors.brandInk)
        lessons.take(MAX_REMEDIAL_LESSONS).forEach { item ->
            val courseName = pickCloudLocalizedText(item.courseTitle, s.lang).ifBlank { item.courseId }
            val lessonName = pickCloudLocalizedText(item.lessonTitle, s.lang).ifBlank { item.lessonId }
            val label = "$courseName · $lessonName"
            val shape = RoundedCornerShape(t.radii.sm)
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(t.colors.aiSoft, shape)
                    .clickable(
                        enabled = onOpenRemedialLesson != null,
                        role = Role.Button,
                        onClick = { onOpenRemedialLesson?.invoke(item.courseId, item.lessonId) },
                    )
                    .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
            ) {
                EText(text = label, style = TextStyles.Small, color = t.colors.ai, maxLines = 2)
            }
        }
    }
}

private val AiRailWidth = 4.dp
private const val MAX_REMEDIAL_LESSONS = 4
