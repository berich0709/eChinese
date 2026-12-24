package com.echinese.feature.exam.prep

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.seal.Seal
import com.echinese.core.designsystem.components.seal.SealShape
import com.echinese.core.designsystem.components.seal.SealTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatShortDate
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.AiSlot
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.PaperResult
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Composable
internal fun PaperReportScreen(state: PaperReportUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding().navigationBarsPadding()) {
        PrepTopBar(title = reportTitle(state, s), backLabel = s["exam.prep.back"], onBack = nav::back)
        when {
            !state.loaded -> Unit
            !state.found -> ReportEmpty(Modifier.weight(1f))
            else -> ReportList(state, nav, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ReportList(state: PaperReportUiState, nav: Navigator, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.xs,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        item(key = "total") { TotalScoreCard(state) }
        if (state.parts.isNotEmpty()) {
            item(key = "parts") { PartScoresCard(state.parts) }
        }
        item(key = "weak") { WeakPointsCard(state, nav) }
        item(key = "ai") {
            val payload = buildJsonObject {
                put("paperId", state.paperId)
                state.result?.let { res ->
                    put("total", res.total)
                    put("totalMax", res.totalMax)
                }
            }
            AiSlot(slot = AiSlots.SESSION_COMPLETE, payload = payload)
        }
        item(key = "actions") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.paperId.isNotBlank()) {
                    LearnerPillCta(
                        text = s["exam.prep.report_review"],
                        style = LearnerPillStyle.Outline,
                        modifier = Modifier.weight(1f),
                        onClick = { nav.go(Route.AttemptReviewRoute(state.paperId)) },
                    )
                }
                LearnerTactileButton(
                    text = s["exam.prep.report_back_exams"],
                    modifier = Modifier.weight(1f),
                    onClick = nav::back,
                )
            }
        }
        item(key = "note") {
            EText(
                text = s["exam.prep.report_note"],
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.muted,
            )
        }
    }
}

@Composable
private fun TotalScoreCard(state: PaperReportUiState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val result = state.result ?: return
    val sealTone = reportSealTone(result, state.passLine)
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xxl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.xl),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                EText(
                    text = if (result.isEstimate) s["exam.prep.report_total_estimate"] else s["exam.prep.report_total"],
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = t.spacing.xs)) {
                    EText(
                        text = formatScore(result.total),
                        style = ReportScoreStyle,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    EText(
                        text = s.format("exam.prep.score_max", formatScore(result.totalMax)),
                        modifier = Modifier.padding(start = t.spacing.xs, bottom = t.spacing.sm),
                        style = TextStyles.Body,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
                val line = comparisonText(state.comparison, s) ?: takenAtText(result, s)
                if (line != null) {
                    EText(
                        text = line,
                        modifier = Modifier.padding(top = t.spacing.xs),
                        style = TextStyles.Small,
                        color = trendColor(state.comparison),
                        maxLines = 1,
                    )
                }
            }
            if (sealTone != null) {
                Seal(
                    text = s[if (sealTone == SealTone.Pass) "exam.result.seal_pass" else "exam.result.seal_fail"],
                    shape = SealShape.Round,
                    tone = sealTone,
                    size = ReportSealSize,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
    }
}

@Composable
private fun PartScoresCard(parts: List<ReportPartUi>) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            parts.forEach { part ->
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    EText(text = partLabel(part.part, s), style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
                    EText(text = formatScore(part.score), style = TextStyles.H1, color = t.colors.ink, maxLines = 1)
                    MiniBar(progress = part.fraction, height = 6.dp, color = partTint(part.part))
                }
            }
        }
    }
}

@Composable
private fun WeakPointsCard(state: PaperReportUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(text = s["exam.prep.report_weak_title"], style = TextStyles.H2, color = t.colors.ink, maxLines = 1)
            if (state.weakPoints.isEmpty()) {
                EText(text = s["exam.prep.report_weak_empty"], style = TextStyles.Body, color = t.colors.muted)
            } else {
                state.weakPoints.forEachIndexed { index, point ->
                    if (index > 0) ReportDivider()
                    WeakPointRow(
                        label = pointLabel(point.point, point.pointId, s.lang),
                        onClick = { nav.go(Route.PointRoute(point.pointId)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WeakPointRow(label: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.md))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        EText(text = label, modifier = Modifier.weight(1f), style = TextStyles.Title, color = t.colors.ink, maxLines = 2)
        EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
    }
}

@Composable
private fun ReportDivider() {
    val t = LocalTokens.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
}

@Composable
private fun ReportEmpty(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(modifier.fillMaxWidth().padding(horizontal = t.spacing.page), contentAlignment = Alignment.Center) {
        EText(text = s["exam.prep.report_empty"], style = TextStyles.Body, color = t.colors.muted, align = TextAlign.Center)
    }
}

@Composable
private fun trendColor(comparison: LastComparison?): Color {
    val colors = LocalTokens.current.colors
    return when (comparison?.trend) {
        ScoreTrend.Up -> colors.ok
        ScoreTrend.Down -> colors.bad
        else -> colors.muted
    }
}

internal fun reportTitle(state: PaperReportUiState, strings: Strings): String {
    val title = state.title[strings.lang].trim()
    val report = strings["exam.prep.report_title"]
    return if (title.isEmpty()) report else title + strings["exam.prep.separator"] + report
}

internal fun comparisonText(comparison: LastComparison?, strings: Strings): String? {
    if (comparison == null) return null
    val arrow = when (comparison.trend) {
        ScoreTrend.Up -> ARROW_UP
        ScoreTrend.Down -> ARROW_DOWN
        ScoreTrend.Same -> ARROW_SAME
    }
    return strings.format("exam.prep.report_compare", formatScore(comparison.previous), arrow, signedGain(comparison.delta))
}

internal fun takenAtText(result: PaperResult, strings: Strings): String? {
    if (result.atMs <= 0L) return null
    return strings.format("exam.prep.report_taken_at", strings.formatShortDate(result.atMs))
}

private val ReportScoreStyle = TextStyles.PageTitle.copy(
    fontSize = 54.sp,
    lineHeight = 58.sp,
    fontWeight = FontWeight.Black,
)

private val ReportSealSize = 64.dp
private const val ARROW_UP = "↑"
private const val ARROW_DOWN = "↓"
private const val ARROW_SAME = "→"
