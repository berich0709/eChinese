package com.echinese.feature.ai.scenario

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.popIn
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 全部目标完成后的「完成」卡：用时 / 说了几句 / 纠正几处，
 * 以及「再来一次」（清空线程重开）和「回到 AI 老师」。
 * 老师的总结就是列表里最后一条回复（[ScenarioUiState.lastTeacherText]），卡片不再重复一遍长文本。
 */
@Composable
internal fun ScenarioDoneCard(state: ScenarioUiState, onRestart: () -> Unit, onBack: () -> Unit) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = t.spacing.page)
            .padding(top = t.spacing.xs, bottom = t.spacing.sm)
            .navigationBarsPadding(),
        borderColor = t.colors.ok,
        radius = t.radii.card,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(DONE_SEAL_SIZE).clip(CircleShape).background(t.colors.ok),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(
                        icon = EIcons.Check,
                        tint = t.colors.onBrand,
                        modifier = Modifier.popIn(visible = true),
                        size = 24.dp,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    EText(
                        scenarioString("scenario.done.title"),
                        style = TextStyles.H2,
                        color = t.colors.okDark,
                        maxLines = 1,
                    )
                    EText(
                        scenarioString("scenario.done.sub"),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                ScenarioStat(
                    value = formatScenarioDuration(state.elapsedMs),
                    label = scenarioString("scenario.done.time"),
                    modifier = Modifier.weight(1f),
                )
                ScenarioStat(
                    value = state.userTurns.toString(),
                    label = scenarioString("scenario.done.turns"),
                    modifier = Modifier.weight(1f),
                )
                ScenarioStat(
                    value = state.correctionCount.toString(),
                    label = scenarioString("scenario.done.corrections"),
                    modifier = Modifier.weight(1f),
                )
            }
            PrimaryButton(
                text = scenarioString("scenario.done.again"),
                onClick = onRestart,
            )
            GhostButton(
                text = scenarioString("scenario.done.back"),
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 完成卡上的一个数字：值在上、说明在下。 */
@Composable
private fun ScenarioStat(value: String, label: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(t.radii.md))
            .background(t.colors.bg)
            .padding(vertical = t.spacing.sm, horizontal = t.spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        EText(value, style = TextStyles.H2, color = t.colors.okDark, maxLines = 1)
        EText(label, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
    }
}

private val DONE_SEAL_SIZE = 40.dp
