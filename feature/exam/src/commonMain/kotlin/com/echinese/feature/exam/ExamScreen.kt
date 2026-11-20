package com.echinese.feature.exam

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.SectionTitle
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * 考试 Tab 页面：深蓝头部 + 整卷模考列表 + 分部练三格 + 定级测试 + 最近成绩。
 * 整页只用一个 LazyColumn，头部作为第一项；所有列表项只渲染可见部分。
 */
@Composable
internal fun ExamScreen(state: ExamUiState, nav: Navigator) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(t.colors.bg),
        contentPadding = PaddingValues(bottom = t.spacing.xxl),
    ) {
        item(key = "header") {
            ExamHeader(state, onGoal = { nav.go(Route.TabRoute(TAB_ME)) })
        }
        item(key = "mock_title") {
            Box(Modifier.padding(horizontal = t.spacing.page)) {
                SectionTitle(strings["exam.section_mock"])
            }
        }
        if (state.mockPapers.isEmpty()) {
            item(key = "mock_empty") {
                Box(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.md)) {
                    EText(strings["exam.empty"], style = TextStyles.Body, color = t.colors.muted)
                }
            }
        } else {
            items(state.mockPapers, key = { "mock-${it.summary.id}" }) { paper ->
                ExamPaperRow(
                    paper = paper,
                    totalMax = state.totalMax,
                    lang = strings.lang,
                    modifier = Modifier
                        .padding(horizontal = t.spacing.page)
                        .padding(bottom = t.spacing.md),
                    onClick = { nav.go(paper.route()) },
                )
            }
        }
        item(key = "section_title") {
            Box(Modifier.padding(horizontal = t.spacing.page)) {
                SectionTitle(strings["exam.section_practice"])
            }
        }
        item(key = "section_tiles") {
            SectionTiles(state.sectionPapers, strings.lang, nav)
        }
        item(key = "wrongbook") {
            WrongBookRow(
                count = state.wrongCount,
                modifier = Modifier
                    .padding(horizontal = t.spacing.page)
                    .padding(top = t.spacing.md),
                onClick = { nav.go(Route.ReviewRoute(REVIEW_SOURCE_WRONG)) },
            )
        }
        item(key = "placement") {
            PlacementCard(
                modifier = Modifier
                    .padding(horizontal = t.spacing.page)
                    .padding(top = t.spacing.md),
                onClick = { nav.go(Route.PlacementRoute) },
            )
        }
        if (state.recent.isNotEmpty()) {
            item(key = "recent_title") {
                Box(Modifier.padding(horizontal = t.spacing.page)) {
                    SectionTitle(strings["exam.section_recent"])
                }
            }
            items(state.recent, key = { "recent-${it.summary.id}" }) { paper ->
                RecentResultRow(
                    paper = paper,
                    nowMs = state.nowMs,
                    lang = strings.lang,
                    modifier = Modifier
                        .padding(horizontal = t.spacing.page)
                        .padding(bottom = t.spacing.md),
                )
            }
        }
    }
}

/** 深蓝头部：页标题 + 目标卡（有目标）或设定目标入口（无目标）。 */
@Composable
private fun ExamHeader(state: ExamUiState, onGoal: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(t.colors.exam, t.colors.exam2)))
            .statusBarsPadding()
            .padding(start = t.spacing.page, end = t.spacing.page, bottom = t.spacing.xxl),
    ) {
        EText(
            text = strings["exam.title"],
            modifier = Modifier.padding(top = t.spacing.xs, bottom = t.spacing.lg),
            style = TextStyles.PageTitle,
            color = t.colors.onBrand,
        )
        val goal = state.goal
        if (goal == null) SetGoalCard(onGoal) else TargetCard(state)
    }
}

/** 目标卡：等级、考试日期与天数、预估分、及格线与带刻度的进度条。 */
@Composable
private fun TargetCard(state: ExamUiState) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val goal = state.goal ?: return
    val shape = RoundedCornerShape(t.radii.lg)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.colors.onBrand.copy(alpha = CARD_BACKGROUND_ALPHA))
            .border(1.dp, t.colors.onBrand.copy(alpha = CARD_BORDER_ALPHA), shape)
            .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EText(
                text = strings.format("exam.target_level", goal.targetLevel),
                style = TextStyles.Title,
                color = t.colors.onBrand,
                maxLines = 1,
            )
            val date = goal.examDateMs?.let { formatExamDate(it, strings) }
            val days = state.daysLeft
            if (date != null && days != null) {
                EText(
                    text = "$date · ${formatDaysLeft(days, strings)}",
                    style = TextStyles.Small,
                    color = t.colors.onBrand.copy(alpha = CARD_TEXT_ALPHA),
                    maxLines = 1,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = t.spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val predicted = state.predictedScore
            EText(
                text = predicted?.let { strings.format("exam.predicted_score", it, state.totalMax) }
                    ?: strings["exam.predicted_none"],
                style = TextStyles.Small,
                color = t.colors.onBrand.copy(alpha = CARD_TEXT_ALPHA),
                maxLines = 1,
            )
            EText(
                text = strings.format("exam.pass", state.passLine),
                style = TextStyles.Small,
                color = t.colors.onBrand.copy(alpha = CARD_TEXT_ALPHA),
                maxLines = 1,
            )
        }
        ScoreBar(
            progress = scoreFraction(state.predictedScore, state.totalMax),
            pass = scoreFraction(state.passLine, state.totalMax),
            modifier = Modifier.padding(top = t.spacing.sm),
        )
    }
}

/** 没有目标时的入口卡：整块可点，暂代跳到「我的」Tab。 */
@Composable
private fun SetGoalCard(onClick: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        background = t.colors.onBrand.copy(alpha = CARD_BACKGROUND_ALPHA),
        borderColor = t.colors.onBrand.copy(alpha = CARD_BORDER_ALPHA),
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(strings["exam.set_goal"], style = TextStyles.Title, color = t.colors.onBrand)
                EText(
                    strings["exam.set_goal_hint"],
                    style = TextStyles.Small,
                    color = t.colors.onBrand.copy(alpha = CARD_TEXT_ALPHA),
                )
            }
            EIcon(EIcons.ChevR, t.colors.onBrand)
        }
    }
}

/**
 * 目标卡里的进度条（原型 .pbar）：8dp 深色轨道 + 绿色预估分进度 + 白色及格线刻度。
 * 刻度画在轨道上下各伸出 4dp，和原型一致。
 */
@Composable
private fun ScoreBar(progress: Float, pass: Float, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val track = t.colors.onBrand.copy(alpha = CARD_BAR_TRACK_ALPHA)
    val fill = t.colors.ok
    val tick = t.colors.onBrand
    Canvas(modifier.fillMaxWidth().height(BAR_HEIGHT)) {
        val barHeight = 8.dp.toPx()
        val top = (size.height - barHeight) / 2f
        val radius = CornerRadius(barHeight / 2f)
        drawRoundRect(track, topLeft = Offset(0f, top), size = Size(size.width, barHeight), cornerRadius = radius)
        val fraction = progress.coerceIn(0f, 1f)
        if (fraction > 0f) {
            drawRoundRect(
                color = fill,
                topLeft = Offset(0f, top),
                size = Size(size.width * fraction, barHeight),
                cornerRadius = radius,
            )
        }
        val x = size.width * pass.coerceIn(0f, 1f)
        drawLine(tick, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
    }
}

/** 预估分 / 满分；满分非法时按 0 处理，避免除零。 */
internal fun scoreFraction(score: Int?, totalMax: Int): Float {
    if (score == null || totalMax <= 0) return 0f
    return (score.toFloat() / totalMax).coerceIn(0f, 1f)
}

private const val TAB_ME = "me"

/** 复习来源：错题本（feature:practice 的复习页按 source 取题）。 */
private const val REVIEW_SOURCE_WRONG = "wrong"
private const val CARD_BACKGROUND_ALPHA = 0.08f
private const val CARD_BORDER_ALPHA = 0.14f
private const val CARD_TEXT_ALPHA = 0.8f
private const val CARD_BAR_TRACK_ALPHA = 0.15f
private val BAR_HEIGHT = 16.dp
