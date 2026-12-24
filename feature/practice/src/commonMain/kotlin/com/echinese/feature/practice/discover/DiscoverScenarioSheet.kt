package com.echinese.feature.practice.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiScenario

/** 情景对话面板：按 6 大类分组，点一条交给壳层打开 AI 对话页。 */
@Composable
internal fun ScenarioSheet(
    state: DiscoverUiState,
    onClose: () -> Unit,
    onScenario: (AiScenario) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    BottomSheet(onDismiss = onClose) {
        EText(text = s["discover.scenario.title"], style = TextStyles.H2, color = t.colors.ink, maxLines = 1)
        EText(
            text = s["discover.scenario.sub"],
            modifier = Modifier.padding(top = t.spacing.xs, bottom = t.spacing.md),
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 2,
        )
        when {
            !state.scenariosLoaded -> Unit
            state.scenarios.isEmpty() -> EText(
                text = s["discover.scenario.empty"],
                modifier = Modifier.fillMaxWidth().padding(t.spacing.xl),
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            else -> {
                val groups = remember(state.scenarios, state.purpose) {
                    scenarioGroups(state.scenarios, state.purpose)
                }
                groups.forEach { group ->
                    EText(
                        text = s["discover.scenario.group.${group.category}"],
                        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm, bottom = t.spacing.xs),
                        style = TextStyles.Label,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                    group.scenarios.forEach { scenario ->
                        ScenarioRow(scenario = scenario, onScenario = onScenario)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenarioRow(scenario: AiScenario, onScenario: (AiScenario) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    ECard(
        modifier = Modifier.fillMaxWidth().padding(bottom = t.spacing.sm),
        onClick = { onScenario(scenario) },
        radius = t.radii.xl,
        padding = PaddingValues(t.spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(
                    text = scenario.title[lang],
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 2,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                    EText(
                        text = s.format("discover.scenario.roles", scenario.aiRole[lang], scenario.userRole[lang]),
                        modifier = Modifier.weight(1f),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                    EText(
                        text = s.format("discover.scenario.goal_count", scenario.goals.size),
                        style = TextStyles.Micro,
                        color = t.colors.ai,
                        maxLines = 1,
                    )
                }
            }
            EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
        }
    }
}
