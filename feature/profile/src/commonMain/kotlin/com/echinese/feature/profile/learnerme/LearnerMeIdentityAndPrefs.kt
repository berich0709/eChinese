package com.echinese.feature.profile.learnerme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.AvatarImage
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerSoftCard
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LocalTokens

internal val LEVEL_KEYS = listOf(
    "zero" to "learner.me.level_zero",
    "beginner" to "learner.me.level_beginner",
    "intermediate" to "learner.me.level_intermediate",
    "unsure" to "learner.me.level_unsure",
)

@Composable
internal fun LearnerMeIdentityCard(
    state: LearnerMeUiState,
    onSignIn: () -> Unit,
    onPickAvatar: (() -> Unit)? = null,
    onOpenAccountSecurity: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current

    LearnerSurfaceCard(padding = PaddingValues(24.dp), gap = 16.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (state.signedIn) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = if (onPickAvatar != null) {
                            Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onPickAvatar)
                        } else {
                            Modifier
                        },
                    ) {
                        AvatarImage(
                            url = state.avatarUrl,
                            initial = state.avatarInitial.ifBlank { state.displayName },
                            size = 68.dp,
                            initialStyle = TextStyles.H1.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                    if (onPickAvatar != null) {
                        EText(
                            text = s["learner.me.change_avatar"],
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button, onClick = onPickAvatar)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = c.brand,
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.size(68.dp).clip(CircleShape).background(c.brand, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(EIcons.Me, c.onBrand, size = 30.dp)
                }
            }

            if (state.signedIn) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EText(
                        text = state.displayName,
                        style = TextStyles.H2.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = c.ink,
                        align = TextAlign.Center,
                    )
                    if (state.email.isNotBlank() && state.email != state.displayName) {
                        EText(
                            text = state.email,
                            style = TextStyles.Small,
                            color = c.muted,
                            align = TextAlign.Center,
                        )
                    }
                }

                if (state.email.isNotBlank() && !state.emailVerified) {
                    LearnerCalloutBar(
                        text = s["learner.me.verify_email_hint"],
                        tone = LearnerCalloutTone.Warning,
                        trailing = {
                            LearnerPillCta(
                                text = s["learner.me.verify_email_cta"],
                                style = LearnerPillStyle.Solid,
                                onClick = onOpenAccountSecurity,
                            )
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MeStatBox(
                        value = s.format("learner.me.lessons_unit", state.completedLessons),
                        label = s["learner.me.completed_lessons"],
                        modifier = Modifier.weight(1f),
                    )
                    MeStatBox(
                        value = s.format("learner.me.days_unit", state.activeDays7d),
                        label = s["learner.me.active_days_7d"],
                        modifier = Modifier.weight(1f),
                    )
                    MeStatBox(
                        value = s.format("learner.me.minutes_unit", state.todayMinutes),
                        label = s["learner.me.today_minutes"],
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LearnerPillCta(
                        text = s["learner.me.edit_account"],
                        style = LearnerPillStyle.Soft,
                        fullWidth = true,
                        onClick = onOpenAccountSecurity,
                    )
                    LearnerPillCta(
                        text = s["learner.me.more_settings"],
                        style = LearnerPillStyle.Outline,
                        fullWidth = true,
                        onClick = onOpenSettings,
                    )
                    LearnerPillCta(
                        text = s["learner.me.sign_out"],
                        style = LearnerPillStyle.Outline,
                        fullWidth = true,
                        onClick = onSignOut,
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EText(
                        text = s["learner.me.guest_title"],
                        style = TextStyles.H2.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = c.ink,
                        align = TextAlign.Center,
                    )
                    EText(
                        text = s["learner.me.guest_subtitle"],
                        style = TextStyles.Small,
                        color = c.ink2,
                        align = TextAlign.Center,
                    )
                }
                LearnerTactileButton(
                    text = s["learner.me.signin_register"],
                    onClick = onSignIn,
                )
                LearnerPillCta(
                    text = s["learner.me.more_settings"],
                    style = LearnerPillStyle.Outline,
                    onClick = onOpenSettings,
                )
            }
        }
    }
}

@Composable
private fun MeStatBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    Column(
        modifier = modifier
            .clip(shape)
            .background(c.sunken, shape)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EText(
            text = value,
            style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
            color = c.ink,
            maxLines = 1,
            align = TextAlign.Center,
        )
        EText(
            text = label,
            style = TextStyles.Small.copy(fontSize = 11.sp),
            color = c.muted,
            maxLines = 1,
            align = TextAlign.Center,
        )
    }
}

@Composable
internal fun LearnerMeProfileSummaryCard(
    selfAssessedLevel: String?,
    onRerunOnboarding: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val levelText = LEVEL_KEYS.firstOrNull { it.first == selfAssessedLevel }
        ?.let { s[it.second] }
        ?: s["learner.me.no_activity_yet"]

    LearnerSoftCard(gap = 10.dp) {
        EText(
            text = s["learner.me.learning_profile"],
            style = TextStyles.H2.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = c.ink,
        )
        EText(
            text = levelText,
            style = TextStyles.Small,
            color = c.ink2,
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onRerunOnboarding)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EText(
                text = s["learner.me.rerun_onboarding"],
                style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                color = c.brand,
            )
            EIcon(LearnerIcons.ArrowRight, c.brand, size = 14.dp)
        }
    }
}
