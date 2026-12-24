package com.echinese.feature.practice.reviewtab

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerRadiusMd
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlin.math.roundToInt

/**
 * Web Learner `.review-flashcard`：盲测汉字正面 + 翻面读音/释义/补强课次 + 4 档 FSRS 真实间隔评分按钮组。
 */
@Composable
internal fun ReviewFlashcard(
    card: ReviewCardUi,
    revealed: Boolean,
    onReveal: () -> Unit,
    onOpenRemedial: (RemedialLessonUi) -> Unit,
    onRate: (Int) -> Unit,
    onSuspend: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current

    LearnerSurfaceCard(padding = PaddingValues(24.dp), gap = 18.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val srcKey = when (card.sourceKind) {
                "exam" -> "learner.review.source_exam"
                "placement" -> "learner.review.source_placement"
                else -> "learner.review.source_lesson"
            }
            LearnerSoftTag(text = str(srcKey), tone = LearnerTagTone.Brand)
            if (card.wrongCount > 0) {
                LearnerSoftTag(
                    text = s.format("learner.review.wrong_count_badge", card.wrongCount),
                    tone = LearnerTagTone.Gold,
                )
            }
        }

        val stageShape = RoundedCornerShape(LearnerRadiusLg)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(stageShape)
                .background(c.bg, stageShape)
                .padding(horizontal = 16.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EText(
                text = card.hanzi,
                style = TextStyles.HanziM.copy(fontSize = 34.sp, fontWeight = FontWeight.Bold),
                color = c.ink,
                align = TextAlign.Center,
            )
            if (!revealed) {
                EText(
                    text = str("learner.review.blind_prompt_hint"),
                    style = TextStyles.Small,
                    color = c.muted,
                    align = TextAlign.Center,
                )
                LearnerTactileButton(
                    text = str("learner.review.reveal_action"),
                    onClick = onReveal,
                )
            } else {
                if (card.pinyin.isNotBlank()) {
                    EText(
                        text = card.pinyin,
                        style = TextStyles.H2.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                        color = c.brand,
                        align = TextAlign.Center,
                    )
                }
                val meaningShape = RoundedCornerShape(LearnerRadiusLg)
                val meaningText = card.meaning[explainLang]
                    .ifBlank { card.meaning[s.lang] }
                    .ifBlank { str("learner.review.no_meaning") }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(meaningShape)
                        .background(c.card, meaningShape)
                        .border(1.dp, c.line, meaningShape)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EText(
                        text = str("learner.review.meaning_label"),
                        style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = c.muted,
                    )
                    EText(
                        text = meaningText,
                        style = TextStyles.Body.copy(fontSize = 15.sp),
                        color = c.ink,
                    )
                }
            }
        }

        if (revealed) {
            card.remedial?.let { rem ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EText(
                        text = str("learner.review.remedial_label"),
                        style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = c.muted,
                    )
                    val remShape = RoundedCornerShape(LearnerRadiusMd)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(remShape)
                            .background(c.sunken, remShape)
                            .border(1.dp, c.lineSubtle, remShape)
                            .clickable(role = Role.Button) { onOpenRemedial(rem) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            EText(
                                text = rem.lessonTitle[explainLang].ifBlank { rem.lessonTitle[s.lang] }.ifBlank { rem.lessonId },
                                style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink,
                            )
                            EText(
                                text = rem.courseTitle[explainLang].ifBlank { rem.courseTitle[s.lang] }.ifBlank { rem.courseId },
                                style = TextStyles.Small.copy(fontSize = 11.sp),
                                color = c.muted,
                            )
                        }
                        EText(
                            text = str("learner.review.open_lesson"),
                            style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                            color = c.brand,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EText(
                    text = str("learner.review.rate_prompt"),
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyles.Small.copy(fontWeight = FontWeight.Medium),
                    color = c.ink2,
                    align = TextAlign.Center,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RatingButton(
                        label = str("learner.review.rating_again"),
                        interval = formatScheduledDays(card.againDays, s),
                        tone = LearnerTagTone.Danger,
                        modifier = Modifier.weight(1f),
                        onClick = { onRate(1) },
                    )
                    RatingButton(
                        label = str("learner.review.rating_hard"),
                        interval = formatScheduledDays(card.hardDays, s),
                        tone = LearnerTagTone.Gold,
                        modifier = Modifier.weight(1f),
                        onClick = { onRate(2) },
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RatingButton(
                        label = str("learner.review.rating_good"),
                        interval = formatScheduledDays(card.goodDays.toDouble(), s),
                        tone = LearnerTagTone.Brand,
                        modifier = Modifier.weight(1f),
                        onClick = { onRate(3) },
                    )
                    RatingButton(
                        label = str("learner.review.rating_easy"),
                        interval = formatScheduledDays(card.easyDays.toDouble(), s),
                        tone = LearnerTagTone.Green,
                        modifier = Modifier.weight(1f),
                        onClick = { onRate(4) },
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                LearnerPillCta(
                    text = str("learner.review.suspend_action"),
                    style = LearnerPillStyle.Outline,
                    onClick = onSuspend,
                )
            }
        }
    }
}

private fun formatScheduledDays(days: Double, s: Strings): String {
    if (days < 0.8) return s["learner.review.interval_lt_day"]
    val rounded = days.roundToInt().coerceAtLeast(1)
    return if (rounded == 1) s["learner.review.interval_one_day"] else s.format("learner.review.interval_days", rounded)
}

@Composable
private fun RatingButton(
    label: String,
    interval: String,
    tone: LearnerTagTone,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val (bg, borderColor, fg) = when (tone) {
        LearnerTagTone.Danger -> Triple(c.badBg, c.dangerBorder, c.bad)
        LearnerTagTone.Gold -> Triple(c.goldSoft, c.warningBorder, c.goldDark)
        LearnerTagTone.Green -> Triple(c.okBg, c.successBorder, c.okDark)
        else -> Triple(c.brandSoft, c.infoBorder, c.brand)
    }
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .pressable(source)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .defaultMinSize(minHeight = 58.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EText(text = label, style = TextStyles.Small.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1)
        EText(text = interval, style = TextStyles.Small.copy(fontSize = 11.sp), color = c.ink2, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReviewCenteredStateCard(
    showCheckIcon: Boolean,
    title: String,
    description: String,
    actions: @Composable () -> Unit,
) {
    val c = LocalTokens.current.colors
    LearnerSurfaceCard(padding = PaddingValues(horizontal = 24.dp, vertical = 32.dp), gap = 16.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (showCheckIcon) {
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(c.okBg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(EIcons.Check, c.ok, size = 26.dp)
                }
            }
            EText(text = title, style = TextStyles.H2.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), color = c.ink, align = TextAlign.Center)
            EText(text = description, style = TextStyles.Small.copy(fontSize = 13.sp, lineHeight = 20.sp), color = c.ink2, align = TextAlign.Center)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                actions()
            }
        }
    }
}
