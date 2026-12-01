package com.echinese.feature.practice.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiText

/** 没有课文：联网提示 + 内置精选课文入口。 */
@Composable
internal fun EmptyBody(state: AiTextUiState, onUseFeatured: () -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(modifier.fillMaxSize().padding(t.spacing.page), contentAlignment = Alignment.Center) {
        ECard(
            modifier = Modifier.fillMaxWidth(),
            radius = t.radii.lg,
            borderColor = t.colors.aiSoft,
            background = t.colors.aiSoft,
            padding = PaddingValues(t.spacing.xxl),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                AiTag(text = s["discover.text.ai_tag"])
                EText(
                    text = s["discover.text.offline.title"],
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    align = TextAlign.Center,
                )
                EText(
                    text = s["discover.text.offline.body"],
                    style = TextStyles.Body,
                    color = t.colors.muted,
                    align = TextAlign.Center,
                )
                if (state.featured != null) {
                    PrimaryButton(
                        text = s["discover.text.offline.action"],
                        onClick = onUseFeatured,
                        modifier = Modifier.padding(top = t.spacing.sm),
                    )
                }
            }
        }
    }
}

@Composable
internal fun LoadingBody(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        EText(text = s["discover.text.loading"], style = TextStyles.Body, color = t.colors.muted)
    }
}

/** 结果页：答对题数 + 换一篇 / 返回课文。 */
@Composable
internal fun ResultBody(
    state: AiTextUiState,
    text: AiText,
    onSwap: () -> Unit,
    onBackToReading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val correct = state.quiz?.correctCount ?: 0
    val total = text.questions.size
    Column(
        modifier
            .fillMaxSize()
            .padding(t.spacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Spacer(Modifier.weight(1f))
        ECard(
            modifier = Modifier.fillMaxWidth(),
            radius = t.radii.lg,
            borderColor = t.colors.aiSoft,
            background = t.colors.aiSoft,
            padding = PaddingValues(t.spacing.xxl),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                EText(
                    text = s["discover.text.quiz.done"],
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    align = TextAlign.Center,
                )
                EText(
                    text = s.format("discover.text.quiz.score", correct, total),
                    style = TextStyles.SerifTitle,
                    color = t.colors.ink,
                    align = TextAlign.Center,
                )
                EText(
                    text = text.title,
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    align = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton(text = s["discover.text.swap"], onClick = onSwap)
        GhostButton(text = s["discover.text.quiz.back"], onClick = onBackToReading)
    }
}
