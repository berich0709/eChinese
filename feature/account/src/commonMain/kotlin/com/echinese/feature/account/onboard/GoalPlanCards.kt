package com.echinese.feature.account.onboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.calendarDaysBetween
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.i18n.formatDaysLeft
import com.echinese.core.designsystem.i18n.formatShortDate
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

/*
 * P02 目标页的卡片：等级网格、该级考纲描述、考试日期行与两个快捷日期、每日分钟数。
 * 只读 GoalPlanUiState；颜色 / 圆角 / 间距全部来自 LocalTokens，日期显示走 i18n/Dates.kt。
 */

/** 等级网格每行 5 个：1–5 一行，6–9 一行。 */
private const val LEVELS_PER_ROW = 5

/** 每日分钟每行 4 个：七个快捷项排成 4 + 3 两行，390dp 宽度下不截断。 */
private const val MINUTES_PER_ROW = 4

@Composable
internal fun SectionTitle(text: String) {
    val t = LocalTokens.current
    EText(
        text = text,
        modifier = Modifier.padding(top = t.spacing.xl, bottom = t.spacing.sm),
        style = TextStyles.Title,
        color = t.colors.ink,
        maxLines = 1,
    )
}

/** 等级卡片（1–9）：选中时品牌浅底 + 品牌描边，和原型 P02 的等级格一致。 */
@Composable
internal fun LevelGrid(selected: Int, onLevel: (Int) -> Unit) {
    val t = LocalTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        LEVEL_OPTIONS.chunked(LEVELS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                row.forEach { level ->
                    LevelCell(
                        level = level,
                        selected = level == selected,
                        modifier = Modifier.weight(1f),
                        onClick = { onLevel(level) },
                    )
                }
                // 最后一行不满 5 个时空出等宽的格子，保证两行卡片宽度一致。
                repeat(LEVELS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LevelCell(level: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        onClick = onClick,
        raised = true,
        borderColor = if (selected) t.colors.brand else t.colors.line,
        background = if (selected) t.colors.brandSoft else t.colors.card,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.xs, vertical = 10.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            EText(
                text = level.toString(),
                style = TextStyles.Title,
                color = if (selected) t.colors.brandInk else t.colors.ink,
                maxLines = 1,
            )
        }
    }
}

/**
 * 选中等级的考纲描述（原型 P02 的金色卡）：词数、语法数、canDo 与考纲版本说明。
 * 考纲还没加载 / 没有这一级时显示占位文案，不编造数字。
 */
@Composable
internal fun LevelDescriptionCard(state: GoalPlanUiState) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val level = state.selectedLevel
    ECard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = t.colors.goldSoft,
        background = t.colors.goldSoft,
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            if (level == null) {
                EText(
                    text = strings["account.onboard.level_missing"],
                    style = TextStyles.Body,
                    color = t.colors.ink2,
                )
            } else {
                EText(
                    text = strings.format("account.onboard.level_need", level.level),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                )
                EText(
                    text = strings.format("account.onboard.level_words", level.wordCount, level.grammarCount),
                    style = TextStyles.Small,
                    color = t.colors.ink2,
                )
                val canDo = level.canDo[strings.lang].trim()
                if (canDo.isNotEmpty()) {
                    EText(text = canDo, style = TextStyles.Small, color = t.colors.ink2)
                }
                EText(
                    text = strings["account.onboard.level_tip"],
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                )
            }
        }
    }
}

/** 考试日期行：未选时显示占位，已选显示日期和「还有 N 天」；点整行打开年 / 月 / 日面板。 */
@Composable
internal fun ExamDateCard(state: GoalPlanUiState, onOpen: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val zone = remember { TimeZone.currentSystemDefault() }
    val dateText = remember(state.examDateMs, strings) {
        state.examDateMs?.let { strings.formatDate(it, zone) }
    }
    val daysText = remember(state.examDateMs, state.nowMs, strings) {
        state.examDateMs?.let { strings.formatDaysLeft(calendarDaysBetween(state.nowMs, it, zone)) }
    }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen,
        raised = true,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = 14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            EIcon(EIcons.Clock, t.colors.ink, size = 22.dp)
            EText(
                text = dateText ?: strings["account.onboard.date_placeholder"],
                modifier = Modifier.weight(1f),
                style = TextStyles.Title,
                color = if (dateText != null) t.colors.ink else t.colors.muted,
                maxLines = 1,
            )
            if (daysText != null) {
                EText(text = daysText, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
            }
        }
    }
}

/** 快捷日期：最近两场考试 + 「还不确定」；选中的用品牌色胶囊。 */
@Composable
internal fun ExamDateQuickRow(state: GoalPlanUiState, onPick: (LocalDate) -> Unit, onClear: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val zone = remember { TimeZone.currentSystemDefault() }
    val dates = remember(state.nowMs, zone) { upcomingExamDates(localDate(state.nowMs, zone)) }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dates.forEach { date ->
            val dateMs = remember(date, zone) { date.atStartOfDayIn(zone).toEpochMilliseconds() }
            Chip(
                text = strings.formatShortDate(dateMs, zone),
                tone = if (state.examDateMs == dateMs) ChipTone.Brand else ChipTone.Grey,
                onClick = { onPick(date) },
            )
        }
        Chip(
            text = strings["account.onboard.date_unsure"],
            tone = if (state.examDateMs == null) ChipTone.Brand else ChipTone.Grey,
            onClick = onClear,
        )
    }
}

/**
 * 每日分钟数（原型 P02 的 5′ / 10′ / 15′ / 20′，扩展为 5–60 七档）：每行 4 个，排成 4 + 3 两行。
 * [options] 由 [GoalPlanUiState.minuteOptions] 给出，已保存但不在快捷项里的值也是其中一项。
 */
@Composable
internal fun DailyMinutesRow(options: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        options.chunked(MINUTES_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                row.forEach { minutes ->
                    val isSelected = minutes == selected
                    ECard(
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(minutes) },
                        raised = true,
                        borderColor = if (isSelected) t.colors.brand else t.colors.line,
                        background = if (isSelected) t.colors.brandSoft else t.colors.card,
                        radius = t.radii.md,
                        padding = PaddingValues(horizontal = t.spacing.xs, vertical = 12.dp),
                    ) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            EText(
                                text = strings.format("account.onboard.minutes", minutes),
                                style = TextStyles.Title,
                                color = if (isSelected) t.colors.brandInk else t.colors.ink,
                                maxLines = 1,
                            )
                        }
                    }
                }
                // 最后一行不满 4 个时空出等宽的格子，保证两行卡片宽度一致。
                repeat(MINUTES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
