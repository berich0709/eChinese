package com.echinese.feature.exam.prep

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * P20 备考首页：预计分数与分项、题型练习入口、模拟考试与报告。
 *
 * 整页只读 [PrepHomeUiState]；点击只调 [Navigator]：分数卡 → ScoreRoute，分项 → DrillsRoute(级别)，
 * 模考 → PaperRoute(卷 id) / PaperReportRoute(卷 id)。
 * 没有目标时整页一张引导卡（预计分数要知道目标级别）。
 */
@Composable
internal fun PrepHomeScreen(state: PrepHomeUiState, nav: Navigator) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        when {
            !state.loaded -> Unit
            state.goalMissing -> PrepGoalGuide(Modifier.align(Alignment.Center), nav)
            else -> PrepHomeList(state, nav)
        }
    }
}

@Composable
private fun PrepHomeList(state: PrepHomeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.xs,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        item(key = "title") {
            TitleRow(state, s)
        }
        item(key = "score") {
            ScoreHeroCard(state, onClick = { nav.go(Route.ScoreRoute) })
        }
        if (state.parts.isNotEmpty()) {
            item(key = "drills_title") { SectionTitle(s["exam.prep.drills_title"]) }
            item(key = "drills") {
                DrillCards(state.parts, onOpen = { nav.go(Route.DrillsRoute(state.level)) })
            }
        }
        item(key = "mock_title") { MockHeader(state.mocks, s) }
        item(key = "mock") {
            MockListCard(
                mocks = state.mocks,
                onOpen = { paperId -> nav.go(Route.PaperRoute(paperId)) },
                onReport = { paperId -> nav.go(Route.PaperReportRoute(paperId)) },
            )
        }
        if (state.showMockTip) {
            item(key = "mock_tip") { MockTip(s["exam.prep.mock_tip"]) }
        }
    }
}

/** 标题行：备考 + 目标等级 / 考试倒计时（原型右上角 chip）。 */
@Composable
private fun TitleRow(state: PrepHomeUiState, strings: Strings) {
    val t = LocalTokens.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        EText(
            text = strings["exam.prep.title"],
            modifier = Modifier.weight(1f),
            style = TextStyles.PageTitle,
            color = t.colors.ink,
            maxLines = 1,
        )
        if (state.level > 0) {
            val text = state.examDaysLeft?.let { days ->
                strings.format("exam.prep.level_days", state.level, days.coerceAtLeast(0))
            } ?: strings.format("exam.prep.level", state.level)
            Chip(text = text, tone = ChipTone.Brand)
        }
    }
}

