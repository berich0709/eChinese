package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * P04 结果页的卡片：大号预计分数与及格线、分项 / 词汇覆盖、你的计划。
 * 图形只用静态布局（不做持续动画）；颜色全部来自 LocalTokens，分数格式在 OnboardLogic.kt。
 */

/** 大号预计分数卡（原型 P04 的品牌色 hero）：a / 满分、及格线、进度条与差距。 */
@Composable
internal fun ScoreOverviewCard(state: PlanResultUiState) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = t.colors.brand,
        background = t.colors.brand,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                EText(
                    text = scoreText(state.total),
                    style = HeroScoreStyle,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
                EText(
                    text = strings.format("account.onboard.result_max", scoreText(state.totalMax)),
                    modifier = Modifier.padding(start = t.spacing.xs, bottom = t.spacing.xs),
                    style = TextStyles.Body,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                passLineLine(state, strings)?.let { pass ->
                    EText(
                        text = pass,
                        modifier = Modifier.padding(bottom = t.spacing.xs),
                        style = TextStyles.Small,
                        color = t.colors.onBrand,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(t.spacing.sm))
            ScoreGauge(state)
            Spacer(Modifier.height(t.spacing.sm))
            gapLine(state, strings)?.let { gap ->
                EText(text = gap, style = TextStyles.Small, color = t.colors.onBrand)
            }
        }
    }
}

/** 分数条 + 及格线刻度（原型里的金色竖线）：白色进度、半透明白轨道。 */
@Composable
private fun ScoreGauge(state: PlanResultUiState) {
    val t = LocalTokens.current
    val fraction = if (state.totalMax <= 0.0) 0f else (state.total / state.totalMax).toFloat().coerceIn(0f, 1f)
    val passFraction = state.passLine?.let { pass ->
        if (state.totalMax <= 0.0) null else (pass / state.totalMax).toFloat().coerceIn(0f, 1f)
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(GaugeHeight)) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth()) {
            MiniBar(
                progress = fraction,
                modifier = Modifier.fillMaxWidth(),
                height = GaugeBarHeight,
                color = t.colors.onBrand,
                trackColor = t.colors.onBrand.copy(alpha = 0.3f),
            )
        }
        if (passFraction != null) {
            // 刻度线以及格位置为中心；靠边时夹在轨道内，避免画出卡片。
            val start = (maxWidth * passFraction - GaugeMarkerWidth / 2).coerceAtLeast(0.dp)
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = start)
                    .width(GaugeMarkerWidth)
                    .height(GaugeHeight)
                    .clip(RoundedCornerShape(GaugeMarkerWidth / 2))
                    .background(t.colors.gold),
            )
        }
    }
}

/** 分项与词汇覆盖（原型 P04 的 2×2 统计格）：听力 / 阅读 / 书写各 0–100 分，词汇覆盖 x / y。 */
@Composable
internal fun StatGrid(state: PlanResultUiState) {
    val t = LocalTokens.current
    val cells = buildList {
        state.parts.forEach { add(StatCell.Part(it)) }
        if (state.coverTotal > 0) add(StatCell.Coverage)
    }
    if (cells.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        cells.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                row.forEach { cell ->
                    StatCard(cell, state, Modifier.weight(1f).fillMaxHeight())
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** 一格：名称、数值、进度条（分项）或「/ 总数」（词汇覆盖）。 */
@Composable
private fun StatCard(cell: StatCell, state: PlanResultUiState, modifier: Modifier) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = modifier,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Column {
            when (cell) {
                is StatCell.Part -> {
                    EText(
                        text = partLabel(cell.part.part, strings),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                    EText(
                        text = scoreText(cell.part.score),
                        style = TextStyles.H2,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    MiniBar(
                        progress = (cell.part.score / FULL_PART_SCORE).toFloat(),
                        modifier = Modifier.padding(top = t.spacing.xs),
                        height = 8.dp,
                        color = t.colors.blue,
                    )
                }

                StatCell.Coverage -> {
                    EText(
                        text = strings["account.onboard.coverage_title"],
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        EText(
                            text = state.coverMastered.toString(),
                            style = TextStyles.H2,
                            color = t.colors.ink,
                            maxLines = 1,
                        )
                        EText(
                            text = strings.format("account.onboard.result_max", state.coverTotal),
                            modifier = Modifier.padding(start = t.spacing.xs, bottom = 2.dp),
                            style = TextStyles.Small,
                            color = t.colors.muted,
                            maxLines = 1,
                        )
                    }
                    // 和分项卡的进度条占位对齐，2×2 统计格高度一致。
                    Spacer(Modifier.height(StatBarSlot))
                }
            }
        }
    }
}

/** 你的计划卡（原型 P04）：起点课、每周 n 课（+ 分项练习）、按计划考前预计分数。 */
@Composable
internal fun PlanCard(state: PlanResultUiState, onChangeMinutes: (Int) -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val hint = state.minutesHint()
    val behindLine = planBehindLine(state, strings)
    val changeLabel = planChangeMinutesLabel(state, strings)
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(
                text = strings["account.onboard.plan_title"],
                style = TextStyles.Title,
                color = t.colors.ink,
            )
            planStartLine(state, strings)?.let { line ->
                EText(text = line, style = TextStyles.Body, color = t.colors.ink2)
            }
            EText(
                text = weekLine(state.plan, strings),
                style = TextStyles.Body,
                color = t.colors.ink2,
            )
            state.plan.projectedScore?.let { projected ->
                EText(
                    text = strings.format("account.onboard.plan_projected", projected),
                    style = TextStyles.Body,
                    color = t.colors.ink2,
                )
            }
            // 计划到不了及格线：在计划卡里直接说清「现在多少、每天要多少」，并给出可点的改法。
            if (hint != null && behindLine != null && changeLabel != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = t.spacing.xs)
                        .clip(RoundedCornerShape(t.radii.md))
                        .background(t.colors.goldSoft)
                        .padding(t.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    EText(text = behindLine, style = TextStyles.Small, color = t.colors.ink)
                    SmallButton(
                        text = changeLabel,
                        onClick = { onChangeMinutes(hint.requiredDailyMinutes) },
                        primary = true,
                    )
                }
            }
        }
    }
}

/** 统计格的两种内容。 */
private sealed interface StatCell {
    data class Part(val part: PartScoreUi) : StatCell
    data object Coverage : StatCell
}

/** 分项满分（契约 ScoreEstimate.parts 为每部分 0–100）。 */
private const val FULL_PART_SCORE = 100.0

private val HeroScoreStyle = TextStyles.PageTitle.copy(
    fontSize = 40.sp,
    lineHeight = 42.sp,
    fontWeight = FontWeight.Black,
)

private val GaugeHeight = 20.dp
private val GaugeBarHeight = 12.dp
private val GaugeMarkerWidth = 3.dp

/** 分项卡进度条（8dp）+ 上间距（4dp）：词汇覆盖卡用同高的留白对齐。 */
private val StatBarSlot = 12.dp
