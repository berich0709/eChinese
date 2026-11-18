package com.echinese.feature.account.goal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.calendarDaysBetween
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.i18n.formatDaysLeft
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 目标设置页（原型 #s-goal）。只读 [GoalUiState]，所有事件通过回调往上送。
 *
 * 备考模式显示 HSK 目标等级和考试日期；日常学习只显示每日目标。
 * 底部「继续」固定，正文超出时可滚动，低端机也只组合这些固定数量的卡片。
 */
@Composable
internal fun GoalScreen(
    state: GoalUiState,
    onBack: () -> Unit,
    onPurpose: (String) -> Unit,
    onLevel: (String) -> Unit,
    onDailyMinutes: (Int) -> Unit,
    onPlacement: () -> Unit,
    onOpenDateSheet: () -> Unit,
    onCloseDateSheet: () -> Unit,
    onStepDate: (DateField, Int) -> Unit,
    onConfirmDate: () -> Unit,
    onClearDate: () -> Unit,
    onContinue: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(EIcons.ChevL, strings["account.goal.back"], onBack)
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page)
                    .padding(top = t.spacing.xs, bottom = t.spacing.xxl),
            ) {
                EText(
                    text = strings["account.goal.title"],
                    style = TextStyles.H1,
                    color = t.colors.ink,
                )
                Spacer(Modifier.height(t.spacing.md))
                PurposeCard(
                    icon = EIcons.Target,
                    title = strings["account.goal.purpose.exam"],
                    description = strings["account.goal.purpose.exam_desc"],
                    selected = state.purpose == PURPOSE_EXAM,
                    onClick = { onPurpose(PURPOSE_EXAM) },
                )
                Spacer(Modifier.height(t.spacing.sm))
                PurposeCard(
                    icon = EIcons.Cards,
                    title = strings["account.goal.purpose.daily"],
                    description = strings["account.goal.purpose.daily_desc"],
                    selected = state.purpose == PURPOSE_DAILY,
                    onClick = { onPurpose(PURPOSE_DAILY) },
                )
                if (state.showsExamOptions) {
                    SectionLabel(strings["account.goal.level_label"])
                    LevelGrid(selected = state.targetLevel, onLevel = onLevel)
                    PlacementLink(onClick = onPlacement)
                    SectionLabel(strings["account.goal.date_label"])
                    ExamDateRow(
                        examDateMs = state.examDateMs,
                        nowMs = state.nowMs,
                        onClick = onOpenDateSheet,
                    )
                }
                SectionLabel(strings["account.goal.daily_label"])
                DailyGoalGrid(selected = state.dailyMinutes, onSelect = onDailyMinutes)
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = t.spacing.page)
                    .padding(top = t.spacing.sm, bottom = t.spacing.xxl),
            ) {
                PrimaryButton(strings["account.goal.continue"], onContinue)
            }
        }
        if (state.showsExamOptions && state.dateDraft != null) {
            GoalDateSheet(
                date = state.dateDraft,
                onDismiss = onCloseDateSheet,
                onStep = onStepDate,
                onConfirm = onConfirmDate,
                onClear = onClearDate,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val t = LocalTokens.current
    EText(
        text = text.uppercase(),
        modifier = Modifier.padding(top = t.spacing.xl, bottom = t.spacing.sm),
        style = TextStyles.Label,
        color = t.colors.muted,
        maxLines = 1,
    )
}

/** 目的卡（原型 .ocard）：选中时品牌浅底 + 品牌描边 + 3dp 厚度，未选中是白底灰描边。 */
@Composable
private fun PurposeCard(
    icon: ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        raised = true,
        borderColor = if (selected) t.colors.brand else t.colors.line,
        background = if (selected) t.colors.brandSoft else t.colors.card,
        radius = t.radii.xl,
        padding = PaddingValues(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(t.radii.md))
                    .background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(icon, t.colors.brand, size = 24.dp)
            }
            Column(Modifier.weight(1f)) {
                EText(title, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                EText(description, style = TextStyles.Small, color = t.colors.muted, maxLines = 2)
            }
        }
    }
}

/** 等级网格：第一行 1–4，第二行 5、6、7–9；7–9 通过权重占两格。 */
@Composable
private fun LevelGrid(selected: String, onLevel: (String) -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            LEVELS_1_TO_4.forEach { level ->
                LevelCell(
                    text = levelLabel(strings, level),
                    selected = level == selected,
                    modifier = Modifier.weight(1f),
                    onClick = { onLevel(level) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            LEVELS_5_TO_6.forEach { level ->
                LevelCell(
                    text = levelLabel(strings, level),
                    selected = level == selected,
                    modifier = Modifier.weight(1f),
                    onClick = { onLevel(level) },
                )
            }
            LevelCell(
                text = levelLabel(strings, LEVEL_RANGE),
                selected = selected == LEVEL_RANGE,
                modifier = Modifier.weight(2f),
                onClick = { onLevel(LEVEL_RANGE) },
            )
        }
    }
}

@Composable
private fun LevelCell(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        onClick = onClick,
        raised = true,
        borderColor = if (selected) t.colors.brand else t.colors.line,
        background = if (selected) t.colors.brandSoft else t.colors.card,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.xs, vertical = 11.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            EText(
                text = text,
                style = TextStyles.Title,
                color = if (selected) t.colors.brandInk else t.colors.ink,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlacementLink(onClick: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.sm))
            .clickable(onClick = onClick)
            .padding(vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EIcon(EIcons.Exam, t.colors.brandInk, size = 20.dp)
        EText(
            text = strings["account.goal.placement"],
            modifier = Modifier.weight(1f),
            style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
            color = t.colors.brandInk,
        )
    }
}

/** 考试日期行：未选时显示占位，已选显示日期和「还有 N 天」；点整行打开日期面板。 */
@Composable
private fun ExamDateRow(examDateMs: Long?, nowMs: Long, onClick: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val dateText = remember(examDateMs, strings) { examDateMs?.let { strings.formatDate(it) } }
    val daysText = remember(examDateMs, nowMs, strings) {
        examDateMs?.let { strings.formatDaysLeft(calendarDaysBetween(nowMs, it)) }
    }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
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
                text = dateText ?: strings["account.goal.date_placeholder"],
                modifier = Modifier.weight(1f),
                style = TextStyles.Title,
                color = if (dateText != null) t.colors.ink else t.colors.muted,
                maxLines = 1,
            )
            if (daysText != null) {
                EText(daysText, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
            }
        }
    }
}

/** 每日目标四格（原型 .lvgrid）：分钟数 + 强度说明。 */
@Composable
private fun DailyGoalGrid(selected: Int, onSelect: (Int) -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        DAILY_MINUTES_OPTIONS.forEach { minutes ->
            val isSelected = minutes == selected
            ECard(
                modifier = Modifier.weight(1f),
                onClick = { onSelect(minutes) },
                raised = true,
                borderColor = if (isSelected) t.colors.brand else t.colors.line,
                background = if (isSelected) t.colors.brandSoft else t.colors.card,
                radius = t.radii.md,
                padding = PaddingValues(horizontal = t.spacing.xs, vertical = 11.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    EText(
                        text = strings.format("account.goal.minutes", minutes),
                        style = TextStyles.Title,
                        color = if (isSelected) t.colors.brandInk else t.colors.ink,
                        maxLines = 1,
                    )
                    EText(
                        text = strings[dailyLabelKey(minutes)],
                        style = TextStyles.Micro,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 等级显示文案：1–6 走带参数的键，7–9 单独一条。 */
private fun levelLabel(strings: Strings, level: String): String =
    if (level == LEVEL_RANGE) strings["account.goal.level_range"] else strings.format("account.goal.level", level.removePrefix("HSK "))

/** 5 / 10 / 15 / 20 分钟对应的强度文案键。 */
private fun dailyLabelKey(minutes: Int): String = when (minutes) {
    5 -> "account.goal.daily.relaxed"
    15 -> "account.goal.daily.serious"
    20 -> "account.goal.daily.intense"
    else -> "account.goal.daily.normal"
}
