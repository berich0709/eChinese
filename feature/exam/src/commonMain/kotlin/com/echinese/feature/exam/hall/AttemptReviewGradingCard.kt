package com.echinese.feature.exam.hall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.learner.LearnerSoftCard
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.feature.exam.prep.formatScore

/**
 * 主观写作题人工/AI 评分详情卡（对齐 Web ExamReviewView 评分维度拆解 + 老师评语展示）。
 */
@Composable
internal fun AttemptReviewGradingCard(question: ReviewQuestionUi) {
    val hasTeacherData = question.gradingSource == "human" ||
        question.gradingSource == "ai" ||
        !question.teacherFeedback.isNullOrBlank() ||
        question.rubricBreakdown.isNotEmpty()
    if (!hasTeacherData) return

    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    LearnerSoftCard(gap = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EText(
                text = s["learner.exam.teacher_comment_title"],
                style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                color = c.brandInk,
            )
            if (question.score != null && question.maxScore != null) {
                LearnerSoftTag(
                    text = "${formatScore(question.score)} / ${formatScore(question.maxScore)}",
                    tone = LearnerTagTone.Gold,
                )
            }
        }
        if (question.rubricBreakdown.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                question.rubricBreakdown.forEachIndexed { idx, br ->
                    val dimLabel = br.title[s.lang].trim()
                        .ifEmpty { s.format("learner.exam.rubric_dim_fallback", idx + 1) }
                    val ratio = if (br.maxScore > 0.0) (br.score / br.maxScore).toFloat().coerceIn(0f, 1f) else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            EText(text = dimLabel, style = TextStyles.Small, color = c.ink)
                            EText(
                                text = "${formatScore(br.score)} / ${formatScore(br.maxScore)}",
                                style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                                color = c.brandInk,
                            )
                        }
                        MiniBar(progress = ratio, color = c.exam)
                    }
                }
            }
        }
        question.teacherFeedback?.let { comment ->
            EText(text = comment, style = TextStyles.Body, color = c.ink)
        }
    }
}
