package com.echinese.feature.account.onboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 问卷步骤的入口：问卷内容（[PurposeScreen]）+ 底部「继续」，随内容一起滚动。
 *
 * 它是目标页两步流程的第一步，不注册独立 Route；由 [GoalPlanScreen] 在 step = Purpose 时渲染。
 * 颜色 / 间距只从 LocalTokens 取，「继续」用设计系统的通用文案 ds.continue。
 */
@Composable
internal fun PurposeEntry(
    state: PurposeUiState,
    enabled: Boolean,
    onToggle: (String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.page)
            .padding(bottom = t.spacing.md),
    ) {
        Spacer(Modifier.height(t.spacing.sm))
        PurposeScreen(state = state, onToggle = onToggle)
        Spacer(Modifier.height(t.spacing.xl))
        PrimaryButton(
            text = strings["ds.continue"],
            onClick = onContinue,
            enabled = enabled && state.canContinue,
        )
    }
}

/** 两步进度条（原型顶部多段进度）：当前步及之前填品牌色，后面是浅色轨道。 */
@Composable
internal fun OnboardProgress(step: OnboardStep) {
    val t = LocalTokens.current
    val current = if (step == OnboardStep.Purpose) 0 else 1
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        repeat(ONBOARD_STEP_COUNT) { index ->
            MiniBar(
                progress = if (index <= current) 1f else 0f,
                modifier = Modifier.weight(1f),
                height = 6.dp,
                trackColor = t.colors.line,
            )
        }
    }
}

private const val ONBOARD_STEP_COUNT = 2
