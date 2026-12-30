package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.ExamButton
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.feature.exam.prep.PrepTopBar
import com.echinese.feature.exam.prep.formatScore

/*
 * 正式考试全流程的准备 / 需更新 App / 判分中 / 错误页（成绩单与逐题解析在 [OnlineExamResultScreen.kt]）。
 */

@Composable
internal fun OnlineExamPrepScreen(
    phase: OnlineExamPhase.Preparing,
    onRetryMedia: () -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val detail = phase.detail
    val progress = phase.mediaProgress
    val hasFailed = progress.finished && progress.failed.isNotEmpty()
    val mediaLabel = when {
        !progress.finished -> s.format("exam.hall.online.media_progress", progress.done, progress.total)
        hasFailed -> s.format("exam.hall.online.media_failed", progress.failed.size)
        else -> s["exam.hall.online.media_ready"]
    }
    val mediaTone = when {
        !progress.finished -> BadgeTone.Brand
        hasFailed -> BadgeTone.Gold
        else -> BadgeTone.Ok
    }

    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        PrepTopBar(
            title = detail.title.ifBlank { s["exam.hall.online.prep_title"] },
            backLabel = s["exam.hall.online.back"],
            onBack = onBack,
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = t.spacing.page, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "summary") {
                ECard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EText(s["exam.hall.online.structure"], style = TextStyles.Title, color = t.colors.ink)
                            StatusBadge(text = s["exam.hall.online.badge"], tone = BadgeTone.Exam)
                        }
                        val scoreMeta = detail.passLine?.let { line ->
                            s.format("exam.hall.online.pass_line", formatScore(detail.totalScore), formatScore(line))
                        } ?: s.format("exam.hall.online.total_score", formatScore(detail.totalScore))
                        EText(scoreMeta, style = TextStyles.Small, color = t.colors.muted)
                        detail.parts.forEach { part ->
                            val mins = ((part.durationSeconds + 59) / 60).coerceAtLeast(1)
                            val modeTag = if (part.timingMode == "recording") {
                                s["exam.hall.online.part_recording"]
                            } else {
                                s["exam.hall.online.part_countdown"]
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    EText(
                                        text = normalizedLocalizedText(part.title)[s.lang].ifBlank { part.id },
                                        style = TextStyles.Body,
                                        color = t.colors.ink,
                                    )
                                    EText(modeTag, style = TextStyles.Micro, color = t.colors.muted)
                                }
                                EText(
                                    text = s.format("exam.hall.online.part_meta", part.questionCount, mins),
                                    style = TextStyles.Small,
                                    color = t.colors.brandInk,
                                )
                            }
                        }
                    }
                }
            }
            item(key = "media") {
                ECard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EText(s["exam.hall.online.media_title"], style = TextStyles.Title, color = t.colors.ink)
                            StatusBadge(text = mediaLabel, tone = mediaTone)
                        }
                        MiniBar(
                            progress = progress.fraction,
                            color = if (hasFailed) t.colors.gold else if (progress.allOk) t.colors.ok else t.colors.brand,
                        )
                        if (hasFailed) {
                            LineButton(
                                text = s["exam.hall.online.media_retry"],
                                onClick = onRetryMedia,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            if (phase.needsClaim) {
                item(key = "claim-hint") {
                    ECard(
                        modifier = Modifier.fillMaxWidth(),
                        background = t.colors.goldSoft,
                        borderColor = t.colors.gold,
                        padding = PaddingValues(14.dp),
                    ) {
                        EText(s["exam.hall.online.claim_hint"], style = TextStyles.Small, color = t.colors.goldDark)
                    }
                }
            }
            phase.noticeKey?.let { key ->
                item(key = "notice") {
                    ECard(
                        modifier = Modifier.fillMaxWidth(),
                        background = t.colors.badBg,
                        borderColor = t.colors.bad,
                        padding = PaddingValues(14.dp),
                    ) {
                        EText(s[key], style = TextStyles.Small, color = t.colors.badDark)
                    }
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(t.colors.card)
                .navigationBarsPadding()
                .padding(horizontal = t.spacing.page, vertical = 12.dp),
        ) {
            val cta = when {
                phase.starting -> s["exam.hall.online.starting"]
                phase.needsClaim -> s["exam.hall.online.claim_start"]
                else -> s["exam.hall.online.start"]
            }
            ExamButton(
                text = cta,
                onClick = { if (!phase.starting) onStart() },
                primary = true,
                modifier = Modifier.fillMaxWidth().alpha(if (phase.starting) 0.5f else 1f),
            )
        }
    }
}

@Composable
internal fun OnlineExamNeedUpdateScreen(onBack: () -> Unit) {
    val s = LocalStrings.current
    CenteredExamCard(
        icon = EIcons.Exam,
        title = s["exam.hall.online.update_title"],
        desc = s["exam.hall.online.update_desc"],
        primaryText = s["exam.hall.online.back"],
        onPrimary = onBack,
    )
}

@Composable
internal fun OnlineExamGradingScreen(
    phase: OnlineExamPhase.Grading,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val s = LocalStrings.current
    CenteredExamCard(
        icon = EIcons.Exam,
        title = s["exam.hall.online.grading_title"],
        desc = s["exam.hall.online.grading_desc"],
        primaryText = s["exam.hall.online.grading_refresh"],
        onPrimary = onRefresh,
        secondaryText = s["exam.hall.online.back"],
        onSecondary = onBack,
    )
}

@Composable
internal fun OnlineExamErrorScreen(
    phase: OnlineExamPhase.Error,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onGoVerify: (() -> Unit)? = null,
) {
    val s = LocalStrings.current
    if (phase.needsVerification && onGoVerify != null) {
        CenteredExamCard(
            icon = EIcons.Exam,
            title = s[phase.messageKey],
            desc = s["exam.hall.online.verify_desc"],
            primaryText = s["exam.hall.online.go_verify"],
            onPrimary = onGoVerify,
            secondaryText = s["exam.hall.online.retry"],
            onSecondary = onRetry,
        )
        return
    }
    CenteredExamCard(
        icon = EIcons.X,
        title = s[phase.messageKey],
        desc = "",
        primaryText = if (phase.canRetry) s["exam.hall.online.retry"] else s["exam.hall.online.back"],
        onPrimary = if (phase.canRetry) onRetry else onBack,
        secondaryText = if (phase.canRetry) s["exam.hall.online.back"] else null,
        onSecondary = if (phase.canRetry) onBack else null,
    )
}

@Composable
private fun CenteredExamCard(
    icon: ImageVector,
    title: String,
    desc: String,
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    Box(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(t.spacing.page),
        contentAlignment = Alignment.Center,
    ) {
        ECard(modifier = Modifier.fillMaxWidth(), raised = true, padding = PaddingValues(t.spacing.xxl)) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(t.colors.exam),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(icon, t.colors.onBrand, size = 30.dp)
                }
                EText(title, style = TextStyles.H2, color = t.colors.ink, align = TextAlign.Center)
                if (desc.isNotBlank()) {
                    EText(desc, style = TextStyles.Small, color = t.colors.muted, align = TextAlign.Center)
                }
                ExamButton(text = primaryText, onClick = onPrimary, primary = true, modifier = Modifier.fillMaxWidth())
                if (secondaryText != null && onSecondary != null) {
                    LineButton(text = secondaryText, onClick = onSecondary, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
