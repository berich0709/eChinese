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
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 问卷步骤的入口：宋体问题标题 + 问卷内容（[PurposeScreen]）+ 底部「继续」。
 *
 * 它是目标页三步流程的第一步，不注册独立 Route；由 [GoalPlanScreen] 在 step = Purpose 时渲染。
 * 选项随内容滚动，主按钮固定在底部（原型 .btn wide 在页尾）；老用户补问目的时可以跳过（[onSkip] 非空），
 * 新用户必须至少选一项才能继续。颜色 / 间距只从 LocalTokens 取，「继续」用设计系统的通用文案 ds.continue。
 */
@Composable
internal fun PurposeEntry(
    state: PurposeUiState,
    enabled: Boolean,
    onToggle: (String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    onSkip: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = t.spacing.page),
        ) {
            Spacer(Modifier.height(t.spacing.sm))
            EText(
                text = strings["account.onboard.purpose.title"],
                style = TextStyles.SerifDisplay,
                color = t.colors.ink,
            )
            Spacer(Modifier.height(t.spacing.sm))
            PurposeScreen(state = state, onToggle = onToggle)
            Spacer(Modifier.height(t.spacing.md))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = t.spacing.page)
                .padding(bottom = t.spacing.md),
        ) {
            PrimaryButton(
                text = strings["ds.continue"],
                onClick = onContinue,
                enabled = enabled && state.canContinue,
            )
            if (onSkip != null) {
                GhostButton(
                    text = strings["account.onboard.purpose.skip"],
                    onClick = onSkip,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** 三步进度条（原型顶部多段进度）：当前步及之前填品牌色，后面是浅色轨道。 */
@Composable
internal fun OnboardProgress(step: OnboardStep) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        repeat(OnboardStep.entries.size) { index ->
            MiniBar(
                progress = if (index <= step.ordinal) 1f else 0f,
                modifier = Modifier.weight(1f),
                height = 4.dp,
                trackColor = t.colors.line,
            )
        }
    }
}
