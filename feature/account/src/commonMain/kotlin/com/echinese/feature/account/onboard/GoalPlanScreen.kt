package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/**
 * P02 目标页（原型 #P02）：等级 1–9 + 该级考纲描述、考试日期（可选）、每天 5–60 分钟（每行 4 格）。
 *
 * 只读 [GoalPlanUiState]，所有事件通过回调往上送；日期面板的内容见 GoalDatePicker.kt。
 * 正文可滚动、底部「继续」固定，低端机也只组合这些固定数量的卡片。
 */
@Composable
internal fun GoalPlanScreen(
    state: GoalPlanUiState,
    onboarding: Boolean,
    enabled: Boolean = true,
    onBack: () -> Unit,
    onLevel: (Int) -> Unit,
    onDailyMinutes: (Int) -> Unit,
    onPickExamDate: (LocalDate) -> Unit,
    onOpenDateSheet: () -> Unit,
    onCloseDateSheet: () -> Unit,
    onStepDate: (DateField, Int) -> Unit,
    onConfirmDate: () -> Unit,
    onClearDate: () -> Unit,
    onContinue: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    // 日期显示与「还有 N 天」都按设备时区算日历日（i18n/Dates.kt）。
    val zone = remember { TimeZone.currentSystemDefault() }
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(EIcons.ChevL, strings["account.onboard.back"], onBack)
                EText(
                    text = strings["account.onboard.goal_title"],
                    modifier = Modifier.weight(1f).padding(start = t.spacing.xs),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page)
                    .padding(top = t.spacing.xs, bottom = t.spacing.md),
            ) {
                EText(
                    text = strings["account.onboard.level_title"],
                    style = TextStyles.H2,
                    color = t.colors.ink,
                )
                Spacer(Modifier.height(t.spacing.sm))
                LevelGrid(selected = state.level, onLevel = onLevel)
                Spacer(Modifier.height(t.spacing.md))
                LevelDescriptionCard(state)
                SectionTitle(strings["account.onboard.date_title"])
                ExamDateCard(state, onOpen = onOpenDateSheet)
                Spacer(Modifier.height(t.spacing.sm))
                ExamDateQuickRow(state, onPick = onPickExamDate, onClear = onClearDate)
                SectionTitle(strings["account.onboard.minutes_title"])
                DailyMinutesRow(
                    options = state.minuteOptions,
                    selected = state.dailyMinutes,
                    onSelect = onDailyMinutes,
                )
                Spacer(Modifier.height(t.spacing.xl))
                // 与原型 P02 一致：主按钮跟在内容后面，随正文一起滚动。
                PrimaryButton(
                    text = if (onboarding) {
                        strings["account.onboard.continue_test"]
                    } else {
                        strings["account.onboard.continue_save"]
                    },
                    onClick = onContinue,
                    enabled = enabled,
                )
            }
        }
        val draft = state.dateDraft
        if (state.dateSheetOpen && draft != null) {
            GoalDatePickerSheet(
                date = draft,
                onDismiss = onCloseDateSheet,
                onStep = onStepDate,
                onConfirm = onConfirmDate,
                onClear = onClearDate,
            )
        }
    }
}
