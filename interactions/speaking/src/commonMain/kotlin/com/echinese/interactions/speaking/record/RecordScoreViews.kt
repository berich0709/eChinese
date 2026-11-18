package com.echinese.interactions.speaking.record

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens

/** 评分头部（原型 .sp-result 的环形分数 + 文案）：分数 / 等级在句子卡片上方。 */
@Composable
internal fun RecordScoreHeader(score: RecordScore) {
    val t = LocalTokens.current
    val gradeColor = when (score.grade) {
        RecordGrade.Excellent -> t.colors.okDark
        RecordGrade.Good -> t.colors.brandInk
        RecordGrade.Practice -> t.colors.goldDark
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScoreRing(score.percent)
        Spacer(Modifier.width(t.spacing.lg))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EText(str("speaking.record.score_label"), style = TextStyles.Label, color = t.colors.muted, maxLines = 1)
            EText(
                text = LocalStrings.current.format("speaking.record.score", score.percent),
                style = TextStyles.H1,
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(str(score.grade.labelKey), style = TextStyles.Title, color = gradeColor, maxLines = 1)
        }
    }
}

/** 圆环分数（原型 .ring）：轨道 + 按百分比画的弧，中间是数字。 */
@Composable
private fun ScoreRing(percent: Int) {
    val t = LocalTokens.current
    Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(88.dp)) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = t.colors.line,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (percent > 0) {
                drawArc(
                    color = t.colors.ok,
                    startAngle = -90f,
                    sweepAngle = 360f * percent.coerceIn(0, 100) / 100f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        EText(percent.toString(), style = TextStyles.H1, color = t.colors.okDark, maxLines = 1)
    }
}

/** 问题字说明（原型逐字标注）：红色字 + 小点 + 问题类型文案，列在句子下方。 */
@Composable
internal fun RecordIssueNotes(issues: List<RecordIssue>) {
    val visible = issues.filter { it.char.isNotEmpty() || it.kind != RecordIssueKind.Unknown }
    if (visible.isEmpty()) return
    val t = LocalTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        visible.forEach { issue ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (issue.char.isNotEmpty()) {
                    EText(issue.char, style = TextStyles.Title, color = t.colors.bad, maxLines = 1)
                    Box(Modifier.size(4.dp).clip(CircleShape).background(t.colors.bad))
                }
                issue.kind.labelKey?.let { key ->
                    EText(str(key), style = TextStyles.Small, color = t.colors.ink2, maxLines = 1)
                }
            }
        }
    }
}
