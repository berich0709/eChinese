package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * P04 快速测试结果与计划（原型 #P04）：预计分数、及格线与差距、分项分数、起点课与本周计划。
 *
 * 整页只读 [PlanResultUiState]；主按钮「开始第一课」由调用方决定去哪（学习 Tab + 起点课）。
 * 计划到不了及格线时，计划卡里显示「每天 Y 分钟可到及格线」并把改动交给 [onChangeDailyMinutes]。
 * 没有结果时显示空状态，不编造分数。
 */
@Composable
internal fun PlanResultScreen(
    state: PlanResultUiState,
    onStart: () -> Unit,
    onChangeDailyMinutes: (Int) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.page)
            .padding(top = t.spacing.xl, bottom = t.spacing.xxl),
    ) {
        EText(
            text = strings["account.onboard.result_done"],
            modifier = Modifier.fillMaxWidth(),
            style = TextStyles.Small,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
        EText(
            text = strings["account.onboard.result_title"],
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
            style = TextStyles.H1,
            color = t.colors.ink,
            align = TextAlign.Center,
        )
        Spacer(Modifier.height(t.spacing.lg))
        when {
            !state.loaded -> Unit
            !state.hasResult -> EmptyResult(onStart)
            else -> {
                ScoreOverviewCard(state)
                Spacer(Modifier.height(t.spacing.md))
                StatGrid(state)
                Spacer(Modifier.height(t.spacing.md))
                PlanCard(state, onChangeMinutes = onChangeDailyMinutes)
                Spacer(Modifier.height(t.spacing.xl))
                PrimaryButton(
                    text = if (state.hasStartLesson) {
                        strings["account.onboard.start_first"]
                    } else {
                        strings["account.onboard.start_learning"]
                    },
                    onClick = onStart,
                )
            }
        }
    }
}

/** 没有定级结果（例如直接打开结果页）：说明文案 + 回学习页的按钮。 */
@Composable
private fun EmptyResult(onStart: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column {
            EText(
                text = strings["account.onboard.result_empty"],
                style = TextStyles.Title,
                color = t.colors.ink,
            )
            EText(
                text = strings["account.onboard.result_empty_hint"],
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Body,
                color = t.colors.muted,
            )
        }
    }
    Spacer(Modifier.height(t.spacing.xl))
    PrimaryButton(strings["account.onboard.start_learning"], onStart)
}
