package com.echinese.feature.exam.prep

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.course.PlayIds

/**
 * P21 预计分数详情：大号总分与及格线、听 / 读 / 写分项与题型正确率、考纲覆盖、最快提分、
 * 近 4 周曲线、底部估算说明。
 *
 * 整页只读 [ScoreDetailUiState]；点击只调 [Navigator]（返回、建议开始练）。
 */
@Composable
internal fun ScoreScreen(state: ScoreDetailUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        ScoreTopBar(title = s["exam.prep.score_detail_title"], backLabel = s["exam.prep.back"], onBack = nav::back)
        when {
            !state.loaded -> Unit
            state.goalMissing -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                PrepGoalGuide(Modifier, nav)
            }
            else -> ScoreDetailList(state, nav, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ScoreDetailList(state: ScoreDetailUiState, nav: Navigator, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val playId = suggestionPlayId(state.courseId, state.suggestion)
    LazyColumn(
        modifier = modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        contentPadding = PaddingValues(top = t.spacing.xs, bottom = t.spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        item(key = "score") { ScoreOverviewCard(state.score) }
        items(state.parts, key = { it.part }) { part -> PartScoreCard(part) }
        if (state.coverage.isNotEmpty()) {
            item(key = "coverage_title") { SectionTitle(s["exam.prep.coverage_title"]) }
            item(key = "coverage") { CoverageCard(state.coverage) }
        }
        state.suggestion?.let { suggestion ->
            item(key = "suggestion") {
                SuggestionCard(
                    suggestion = suggestion,
                    enabled = playId != null,
                    onClick = { playId?.let { nav.go(Route.LessonRoute(state.courseId, PlayIds.NODE, it)) } },
                )
            }
        }
        if (state.score != null) {
            item(key = "history") { HistoryCard(state.history, passFraction(state.score)) }
        }
        item(key = "note") {
            EText(
                text = s["exam.prep.score_note"],
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.muted,
            )
        }
    }
}

@Composable
private fun ScoreTopBar(title: String, backLabel: String, onBack: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = t.spacing.sm, end = t.spacing.page, top = t.spacing.xs, bottom = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = backLabel, onClick = onBack)
        EText(
            text = title,
            modifier = Modifier.weight(1f).padding(start = t.spacing.xs),
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
    }
}

