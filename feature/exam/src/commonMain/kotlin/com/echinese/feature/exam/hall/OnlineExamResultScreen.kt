package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.ai.CloudLearningAiApi
import com.echinese.core.data.exam.ExamReviewPointDto
import com.echinese.core.data.exam.ExamReviewQuestionDetail
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.seal.Seal
import com.echinese.core.designsystem.components.seal.SealShape
import com.echinese.core.designsystem.components.seal.SealTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.feature.exam.prep.PrepTopBar
import com.echinese.feature.exam.prep.formatScore
import kotlinx.coroutines.launch

/*
 * 正式考试成绩单与逐题回看解析页（REQ-006）：展示总分、及格线、分部得分以及 review / review-content 逐题解析。
 */

@Composable
internal fun OnlineExamResultScreen(
    phase: OnlineExamPhase.Result,
    onBack: () -> Unit,
    cloudLearningAi: CloudLearningAiApi? = null,
    sessionProvider: () -> Session? = { null },
    explainLang: String = Langs.ID,
    onReload: (() -> Unit)? = null,
    onOpenFullReview: ((Int?) -> Unit)? = null,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val resultDto = phase.result
    val value = resultDto.result
    var expandedQuestionId by remember { mutableStateOf<String?>(null) }
    var diagnosisState by remember(resultDto.attemptId, cloudLearningAi) {
        mutableStateOf<OnlineExamDiagnosisUiState>(OnlineExamDiagnosisUiState.Idle)
    }

    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding().navigationBarsPadding()) {
        PrepTopBar(
            title = resultDto.examTitle.ifBlank { s["exam.hall.online.result_title"] },
            backLabel = s["exam.hall.online.back"],
            onBack = onBack,
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = t.spacing.page, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val grading = resultDto.grading
            if (value == null && grading != null) {
                item(key = "awaiting-teacher-hero") {
                    ECard(modifier = Modifier.fillMaxWidth(), raised = true, padding = PaddingValues(18.dp)) {
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StatusBadge(text = s["exam.hall.online.awaiting_teacher_title"], tone = BadgeTone.Gold)
                            grading.objective?.let { obj ->
                                EText(
                                    text = s.format(
                                        "exam.hall.online.objective_prelim",
                                        formatScore(obj.score),
                                        formatScore(obj.maxScore),
                                    ),
                                    style = TextStyles.H2,
                                    color = t.colors.ink,
                                )
                            }
                            EText(
                                text = s.format("exam.hall.online.awaiting_teacher_desc", grading.pendingCount.coerceAtLeast(1)),
                                style = TextStyles.Small,
                                color = t.colors.ink2,
                            )
                            if (onReload != null) {
                                LearnerPillCta(
                                    text = s["exam.hall.online.grading_refresh"],
                                    style = LearnerPillStyle.Solid,
                                    onClick = onReload,
                                )
                            }
                        }
                    }
                }
            }
            if (value != null) {
                item(key = "score-hero") {
                    ECard(modifier = Modifier.fillMaxWidth(), raised = true, padding = PaddingValues(18.dp)) {
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusBadge(text = s["exam.hall.online.badge"], tone = BadgeTone.Exam)
                            EText(
                                text = "${formatScore(value.total)} / ${formatScore(value.maxTotal)}",
                                style = TextStyles.PageTitle,
                                color = t.colors.ink,
                            )
                            value.passed?.let { passed ->
                                Seal(
                                    text = s[if (passed) "exam.hall.online.passed" else "exam.hall.online.failed"],
                                    shape = SealShape.Round,
                                    tone = if (passed) SealTone.Pass else SealTone.Fail,
                                )
                            }
                            value.passLine?.let { line ->
                                EText(
                                    text = s.format("exam.hall.online.pass_line", formatScore(value.maxTotal), formatScore(line)),
                                    style = TextStyles.Micro,
                                    color = t.colors.muted,
                                )
                            }
                        }
                    }
                }
                if (value.parts.isNotEmpty()) {
                    item(key = "parts") {
                        ECard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                EText(s["exam.hall.online.parts_title"], style = TextStyles.Title, color = t.colors.ink)
                                value.parts.forEach { part ->
                                    val ratio = if (part.maxScore > 0.0) (part.score / part.maxScore).toFloat().coerceIn(0f, 1f) else 0f
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            EText(
                                                text = normalizedLocalizedText(part.title)[s.lang].ifBlank { part.partId },
                                                style = TextStyles.Body,
                                                color = t.colors.ink,
                                            )
                                            EText(
                                                text = "${formatScore(part.score)} / ${formatScore(part.maxScore)}",
                                                style = TextStyles.Small,
                                                color = t.colors.brandInk,
                                            )
                                        }
                                        MiniBar(progress = ratio, color = t.colors.exam)
                                        part.sections.forEach { sec ->
                                            val secTitle = normalizedLocalizedText(sec.title)[s.lang]
                                            val stat = s.format("exam.hall.online.section_correct", sec.correctCount, sec.pointCount)
                                            EText(
                                                text = if (secTitle.isNotBlank()) "$secTitle · $stat" else stat,
                                                style = TextStyles.Micro,
                                                color = t.colors.muted,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (cloudLearningAi != null) {
                    item(key = "ai-diagnosis") {
                        OnlineExamDiagnosisCard(
                            state = diagnosisState,
                            onGenerate = {
                                if (diagnosisState is OnlineExamDiagnosisUiState.Loading) return@OnlineExamDiagnosisCard
                                val retry = diagnosisState is OnlineExamDiagnosisUiState.Failed
                                scope.launch {
                                    diagnosisState = OnlineExamDiagnosisUiState.Loading
                                    diagnosisState = when (
                                        val res = cloudLearningAi.examDiagnostics(
                                            session = sessionProvider(),
                                            attemptId = resultDto.attemptId,
                                            locale = explainLang,
                                            retryFailed = retry,
                                        )
                                    ) {
                                        is CloudAiResult.Success -> OnlineExamDiagnosisUiState.Ready(res.value)
                                        is CloudAiResult.Failure -> OnlineExamDiagnosisUiState.Failed(res.error.kind)
                                    }
                                }
                            },
                        )
                    }
                }
            }
            val points = phase.review?.points
            val showReviewSection = phase.reviewLoading || points != null || resultDto.grading?.writing != "awaiting_teacher"
            if (showReviewSection) {
                item(key = "review-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EText(s["exam.hall.online.review_title"], style = TextStyles.Title, color = t.colors.ink)
                        if (onOpenFullReview != null && points != null) {
                            LearnerPillCta(
                                text = s["learner.exam.review_title"],
                                style = LearnerPillStyle.Soft,
                                onClick = { onOpenFullReview(null) },
                            )
                        }
                    }
                }
            }
            when {
                phase.reviewLoading -> item(key = "review-loading") {
                    EText(s["exam.hall.online.review_loading"], style = TextStyles.Small, color = t.colors.muted)
                }
                points == null -> if (resultDto.grading?.writing != "awaiting_teacher") {
                    item(key = "review-disabled") {
                        ECard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
                            EText(s["exam.hall.online.review_score_only"], style = TextStyles.Small, color = t.colors.muted)
                        }
                    }
                }
                else -> items(points, key = { "${it.questionId}:${it.pointId}:${it.number}" }) { point ->
                    val detail = phase.reviewDetails[point.questionId]
                    val expanded = expandedQuestionId == point.questionId
                    ReviewPointCard(
                        point = point,
                        detail = detail,
                        expanded = expanded,
                        onToggle = { expandedQuestionId = if (expanded) null else point.questionId },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewPointCard(
    point: ExamReviewPointDto,
    detail: ExamReviewQuestionDetail?,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val (labelKey, tone) = when (point.outcome) {
        "correct" -> "exam.hall.online.outcome_correct" to BadgeTone.Ok
        "partial" -> "exam.hall.online.outcome_partial" to BadgeTone.Gold
        else -> "exam.hall.online.outcome_incorrect" to BadgeTone.Danger
    }
    ECard(
        modifier = Modifier.fillMaxWidth().clickable(enabled = detail != null, role = Role.Button, onClick = onToggle),
        padding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(
                    text = "${s.format("exam.hall.online.question_no", point.number)} · ${formatScore(point.score)}/${formatScore(point.maxScore)}",
                    style = TextStyles.Title,
                    color = t.colors.ink,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (point.source == "human") {
                        StatusBadge(text = s["exam.hall.online.source_human"], tone = BadgeTone.Brand)
                    } else if (point.source == "ai") {
                        StatusBadge(text = s["exam.hall.online.source_ai"], tone = BadgeTone.Brand)
                    }
                    StatusBadge(text = s[labelKey], tone = tone)
                }
            }
            val breakdown = point.breakdown
            if (!breakdown.isNullOrEmpty()) {
                breakdown.forEachIndexed { idx, br ->
                    val dimTitle = detail?.rubricTitles?.get(br.rubricItemId)?.get(s.lang)?.takeIf { it.isNotBlank() }
                        ?: s.format("learner.exam.rubric_dim_fallback", idx + 1)
                    EText(
                        text = "$dimTitle: ${formatScore(br.score)} / ${formatScore(br.maxScore)}",
                        style = TextStyles.Micro,
                        color = t.colors.brandInk,
                    )
                }
            }
            if (!point.feedback.isNullOrBlank()) {
                EText(
                    text = "${s["exam.hall.online.teacher_feedback"]}: ${point.feedback}",
                    style = TextStyles.Small,
                    color = t.colors.ink,
                )
            }
            if (detail != null) {
                if (detail.promptText.isNotBlank()) {
                    EText(detail.promptText, style = TextStyles.Small, color = t.colors.ink2, maxLines = if (expanded) 12 else 2)
                }
                if (detail.answerSummary.isNotBlank()) {
                    EText(s.format("exam.hall.online.correct_answer", detail.answerSummary), style = TextStyles.Small, color = t.colors.ok)
                }
                if (expanded) {
                    val exp = detail.explanation[s.lang]
                    if (exp.isNotBlank()) {
                        EText(s["exam.hall.online.explanation"], style = TextStyles.Micro, color = t.colors.muted)
                        EText(exp, style = TextStyles.Small, color = t.colors.ink)
                    }
                    val transcript = detail.transcript?.trim().orEmpty()
                    if (transcript.isNotEmpty()) {
                        EText(s["exam.hall.online.transcript"], style = TextStyles.Micro, color = t.colors.muted)
                        EText(transcript, style = TextStyles.Small, color = t.colors.ink2)
                    }
                }
            }
        }
    }
}
