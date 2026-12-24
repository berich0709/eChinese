package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.ai.pickCloudLocalizedText
import com.echinese.core.data.placement.CloudPlacementBackgrounds
import com.echinese.core.data.placement.CloudPlacementConstants
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LocalTokens

private data class BackgroundSpec(
    val id: String,
    val titleKey: String,
    val descKey: String,
)

private val BACKGROUND_SPECS = listOf(
    BackgroundSpec(CloudPlacementBackgrounds.NON_HERITAGE_ZERO, "learner.placement.bg_zero_title", "learner.placement.bg_zero_desc"),
    BackgroundSpec(CloudPlacementBackgrounds.SOME_STUDY, "learner.placement.bg_study_title", "learner.placement.bg_study_desc"),
    BackgroundSpec(CloudPlacementBackgrounds.HERITAGE_ORAL, "learner.placement.bg_heritage_title", "learner.placement.bg_heritage_desc"),
)

@Composable
internal fun CloudPlacementTopHeader(badgeText: String, progressFraction: Float, onBack: () -> Unit) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val barShape = RoundedCornerShape(999.dp)
    Column(
        modifier = Modifier.fillMaxWidth().background(c.card).statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            LearnerBackLink(text = s["learner.placement.back"], onClick = onBack)
            LearnerSoftTag(text = badgeText, tone = LearnerTagTone.Brand)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(barShape).background(c.sunken, barShape)) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(progressFraction.coerceIn(0.06f, 1f)).clip(barShape).background(c.brand, barShape),
            )
        }
    }
}

@Composable
internal fun CloudPlacementBackgroundStep(
    selectedBackground: String,
    onSelectBackground: (String) -> Unit,
    onStart: () -> Unit,
    onSkipHome: () -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(c.bg)) {
        CloudPlacementTopHeader(
            badgeText = s["learner.placement.bg_badge"],
            progressFraction = 0.08f,
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EText(
                text = s["learner.placement.bg_title"],
                style = TextStyles.H1.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp),
                color = c.ink,
            )
            EText(
                text = s["learner.placement.bg_sub"],
                style = TextStyles.Small.copy(lineHeight = 18.sp),
                color = c.ink2,
            )
            BACKGROUND_SPECS.forEach { spec ->
                val selected = selectedBackground == spec.id
                LearnerSurfaceCard(
                    selected = selected,
                    padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    onClick = { onSelectBackground(spec.id) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            EText(
                                text = s[spec.titleKey],
                                style = TextStyles.Body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                                color = c.ink,
                            )
                            EText(
                                text = s[spec.descKey],
                                style = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                color = c.ink2,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (selected) c.brand else c.sunken, CircleShape)
                                .border(1.dp, if (selected) c.brand else c.line, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                EIcon(EIcons.Check, c.onBrand, size = 13.dp)
                            }
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.card)
                .drawBehind {
                    drawLine(c.line, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                }
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LearnerTactileButton(
                text = s["learner.placement.start_cta"],
                trailingIcon = LearnerIcons.ArrowRight,
                fullWidth = true,
                onClick = onStart,
            )
            EText(
                text = s["learner.placement.skip_home"],
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onSkipHome)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                style = TextStyles.Small,
                color = c.muted,
            )
        }
    }
}

@Composable
internal fun CloudPlacementQuestionStep(
    item: FlattenedCloudQuestion,
    badgeText: String,
    progressFraction: Float,
    selectedOptionId: String?,
    isFinalQuestion: Boolean,
    audioPlaying: Boolean,
    submitError: Boolean,
    onToggleAudio: () -> Unit,
    onSelectOption: (String) -> Unit,
    onSkipQuestion: () -> Unit,
    onNextQuestion: () -> Unit,
    onRetrySubmit: () -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val isOral = item.section.dimension == CloudPlacementConstants.DIM_ORAL
    val sectionTitle = item.section.title?.let { pickCloudLocalizedText(it, explainLang).ifBlank { pickCloudLocalizedText(it, s.lang) } }.orEmpty()
    val prompt = resolveQuestionPrompt(item.question, explainLang, s.lang)
    val options = extractChoiceOptions(item.question, explainLang, s.lang)

    Column(Modifier.fillMaxSize().background(c.bg)) {
        CloudPlacementTopHeader(
            badgeText = badgeText,
            progressFraction = progressFraction,
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (submitError) {
                LearnerCalloutBar(
                    text = s["learner.placement.submit_err"],
                    tone = LearnerCalloutTone.Warning,
                    trailing = {
                        LearnerPillCta(
                            text = s["learner.placement.retry"],
                            style = LearnerPillStyle.Solid,
                            onClick = onRetrySubmit,
                        )
                    },
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LearnerSoftTag(
                    text = s[if (isOral) "learner.placement.dim_oral" else "learner.placement.dim_literacy"],
                    tone = if (isOral) LearnerTagTone.Gold else LearnerTagTone.Brand,
                )
                if (sectionTitle.isNotBlank()) {
                    EText(
                        text = sectionTitle,
                        style = TextStyles.Small.copy(fontSize = 12.sp),
                        color = c.muted,
                        maxLines = 1,
                    )
                }
            }

            if (item.audioUrl != null) {
                val audioShape = RoundedCornerShape(LearnerRadiusLg)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(audioShape)
                        .background(c.brandSoft, audioShape)
                        .border(1.dp, c.infoBorder, audioShape)
                        .clickable(role = Role.Button, onClick = onToggleAudio)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(c.brand, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        EIcon(if (audioPlaying) EIcons.Pause else EIcons.Play, c.onBrand, size = 16.dp)
                    }
                    EText(
                        text = s[if (audioPlaying) "learner.placement.audio_stop" else "learner.placement.audio_play"],
                        style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                        color = c.brandInk,
                    )
                }
            }

            EText(
                text = prompt,
                style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 25.sp),
                color = c.ink,
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEach { opt ->
                    val selected = opt.id == selectedOptionId
                    val optShape = RoundedCornerShape(LearnerRadiusLg)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(optShape)
                            .background(if (selected) c.brandSoft else c.card, optShape)
                            .border(if (selected) 2.dp else 1.dp, if (selected) c.brand else c.line, optShape)
                            .clickable(role = Role.RadioButton) { onSelectOption(opt.id) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (selected) c.brand else c.sunken, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            EText(
                                text = opt.letter,
                                style = TextStyles.Small.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                color = if (selected) c.onBrand else c.ink2,
                            )
                        }
                        EText(
                            text = opt.label,
                            modifier = Modifier.weight(1f),
                            style = TextStyles.Body.copy(
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) c.brandInk else c.ink,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.card)
                .drawBehind {
                    drawLine(c.line, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                }
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LearnerPillCta(
                text = s["learner.placement.skip_q"],
                style = LearnerPillStyle.Outline,
                onClick = onSkipQuestion,
            )
            Box(Modifier.weight(1f)) {
                LearnerTactileButton(
                    text = s[if (isFinalQuestion) "learner.placement.submit_q" else "learner.placement.next_q"],
                    trailingIcon = LearnerIcons.ArrowRight,
                    fullWidth = true,
                    enabled = !selectedOptionId.isNullOrBlank(),
                    onClick = onNextQuestion,
                )
            }
        }
    }
}
