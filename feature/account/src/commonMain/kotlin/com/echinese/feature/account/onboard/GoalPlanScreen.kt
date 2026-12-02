package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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

/**
 * 首次使用 / 修改目标的引导页（step = 目的 → 零基础 → 目标 → 定级测试）：先问「为什么学中文」，
 * 首次使用再问「完全零基础吗」，然后设目标 —— 只有主目的是考级时才问 HSK 级别和考试日期，
 * 职场 / 日常生活（以及零基础分流）只问每天分钟。
 *
 * 只读 [GoalPlanUiState] / [PurposeUiState]，所有事件通过回调往上送；日期面板的内容见 GoalDatePicker.kt。
 * 顶部是返回 + 四段进度条，页首用宋体大标题，正文可滚动，低端机也只组合这些固定数量的卡片。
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
    step: OnboardStep = OnboardStep.Goal,
    purpose: PurposeUiState = PurposeUiState(),
    onPurpose: (String) -> Unit = {},
    onPurposeContinue: () -> Unit = {},
    /** 老用户补问目的：非空时问卷底部显示「跳过」（新用户必选，不显示）。 */
    onPurposeSkip: (() -> Unit)? = null,
    /** 「完全零基础吗」二选一：零基础跳过定级，学过一些照常做定级测试。 */
    onZeroBasis: () -> Unit = {},
    onSomeBasics: () -> Unit = {},
    /** 零基础分流：目标页只问每天分钟，级别固定 HSK 1，且不写考试日期。 */
    zeroBasis: Boolean = false,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(EIcons.ChevL, strings["account.onboard.back"], onBack)
            }
            OnboardProgress(step)
            when (step) {
                OnboardStep.Purpose -> PurposeEntry(
                    state = purpose,
                    enabled = enabled,
                    onToggle = onPurpose,
                    onContinue = onPurposeContinue,
                    modifier = Modifier.weight(1f),
                    onSkip = onPurposeSkip,
                )

                OnboardStep.Zero -> ZeroBasisEntry(
                    onZeroBasis = onZeroBasis,
                    onSomeBasics = onSomeBasics,
                    modifier = Modifier.weight(1f),
                )

                else -> GoalPlanContent(
                    state = state,
                    onboarding = onboarding,
                    enabled = enabled,
                    needsHskGoal = purpose.needsHskGoal,
                    zeroBasis = zeroBasis,
                    onLevel = onLevel,
                    onDailyMinutes = onDailyMinutes,
                    onPickExamDate = onPickExamDate,
                    onOpenDateSheet = onOpenDateSheet,
                    onClearDate = onClearDate,
                    onContinue = onContinue,
                )
            }
        }
        val draft = state.dateDraft
        if (step == OnboardStep.Goal && state.dateSheetOpen && draft != null) {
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

/** 第二步的正文：考级问级别 / 日期 / 分钟，其他目的只问每天分钟。 */
@Composable
private fun ColumnScope.GoalPlanContent(
    state: GoalPlanUiState,
    onboarding: Boolean,
    enabled: Boolean,
    needsHskGoal: Boolean,
    zeroBasis: Boolean,
    onLevel: (Int) -> Unit,
    onDailyMinutes: (Int) -> Unit,
    onPickExamDate: (LocalDate) -> Unit,
    onOpenDateSheet: () -> Unit,
    onClearDate: () -> Unit,
    onContinue: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.page)
            .padding(top = t.spacing.xs, bottom = t.spacing.md),
    ) {
        if (zeroBasis) {
            // 零基础：级别固定 HSK 1，不做定级测试，也不再问目标级别 / 考试日期。
            EText(
                text = strings["account.onboard.zero.goal_title"],
                style = TextStyles.SerifDisplay,
                color = t.colors.ink,
            )
            Spacer(Modifier.height(t.spacing.sm))
            EText(
                text = strings["account.onboard.zero.goal_body"],
                style = TextStyles.Body,
                color = t.colors.muted,
            )
            Spacer(Modifier.height(t.spacing.lg))
            EText(
                text = strings["account.onboard.minutes_title"],
                style = TextStyles.Title,
                color = t.colors.ink,
            )
        } else if (needsHskGoal) {
            EText(
                text = strings["account.onboard.level_title"],
                style = TextStyles.SerifDisplay,
                color = t.colors.ink,
            )
            Spacer(Modifier.height(t.spacing.md))
            LevelGrid(selected = state.level, onLevel = onLevel)
            Spacer(Modifier.height(t.spacing.md))
            LevelDescriptionCard(state)
            SectionTitle(strings["account.onboard.date_title"])
            ExamDateCard(state, onOpen = onOpenDateSheet)
            Spacer(Modifier.height(t.spacing.sm))
            ExamDateQuickRow(state, onPick = onPickExamDate, onClear = onClearDate)
            SectionTitle(strings["account.onboard.minutes_title"])
        } else {
            // 职场 / 日常生活：级别由定级测试决定，目标页只问每天分钟。
            EText(
                text = strings["account.onboard.minutes_title"],
                style = TextStyles.SerifDisplay,
                color = t.colors.ink,
            )
            Spacer(Modifier.height(t.spacing.sm))
            EText(
                text = strings["account.onboard.level_by_test"],
                style = TextStyles.Body,
                color = t.colors.muted,
            )
            Spacer(Modifier.height(t.spacing.lg))
        }
        DailyMinutesRow(
            options = state.minuteOptions,
            selected = state.dailyMinutes,
            onSelect = onDailyMinutes,
        )
        Spacer(Modifier.height(t.spacing.xl))
        // 与原型 P02 一致：主按钮跟在内容后面，随正文一起滚动。
        PrimaryButton(
            text = when {
                zeroBasis -> strings["account.onboard.zero.continue"]
                onboarding -> strings["account.onboard.continue_placement"]
                else -> strings["account.onboard.continue_save"]
            },
            onClick = onContinue,
            enabled = enabled,
        )
    }
}
