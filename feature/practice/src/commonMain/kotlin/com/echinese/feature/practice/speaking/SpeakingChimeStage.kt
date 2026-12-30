package com.echinese.feature.practice.speaking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.data.learning.FinishSpeakingSessionResponseDto
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.mascot.ChimeMascot
import com.echinese.core.designsystem.components.mascot.ChimeMood
import com.echinese.core.designsystem.components.mascot.ChimePose
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

@Composable
internal fun SpeakingHubTopBar(
    showPinyin: Boolean,
    showTrans: Boolean,
    canFinish: Boolean,
    onBack: () -> Unit,
    onTogglePinyin: () -> Unit,
    onToggleTrans: () -> Unit,
    onFinish: () -> Unit,
) {
    val c = LocalTokens.current.colors
    Row(
        modifier = Modifier.fillMaxWidth().background(c.card).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        LearnerBackLink(text = str("learner.speaking.back"), onClick = onBack)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LearnerFilterPill(
                text = str(if (showPinyin) "learner.speaking.pinyin_on" else "learner.speaking.pinyin_off"),
                active = showPinyin,
                small = true,
                softActive = true,
                onClick = onTogglePinyin,
            )
            LearnerFilterPill(
                text = str("learner.speaking.trans_toggle"),
                active = showTrans,
                small = true,
                softActive = true,
                onClick = onToggleTrans,
            )
            if (canFinish) {
                LearnerPillCta(
                    text = str("learner.speaking.finish_btn"),
                    style = LearnerPillStyle.Soft,
                    onClick = onFinish,
                )
            }
        }
    }
}

/**
 * 口语情景实战页的 Chime 小绿芽数字语伴舞台卡 + 验证/登录解锁引导条：
 * 根据当前对话态（思考 / 朗读中 / 聆听跟读 / 通关庆祝 / 待机）自动切换神态与嘴型脉冲。
 */
@Composable
internal fun SpeakingChimeStageCard(
    roleName: String,
    isFinished: Boolean,
    submitting: Boolean,
    recording: Boolean,
    speakingActive: Boolean,
    liveSessionActive: Boolean,
    pulseKey: Int,
    onPlayLatest: (() -> Unit)? = null,
) {
    val c = LocalTokens.current.colors
    val mood = when {
        isFinished -> ChimeMood.Celebrate
        submitting -> ChimeMood.Thinking
        speakingActive -> ChimeMood.Speaking
        recording -> ChimeMood.Happy
        else -> ChimeMood.Idle
    }
    val statusKey = when {
        isFinished -> "learner.speaking.chime_celebrate"
        submitting -> "learner.speaking.chime_thinking"
        speakingActive -> "learner.speaking.chime_speaking"
        recording -> "learner.speaking.chime_listening"
        else -> "learner.speaking.chime_idle"
    }

    LearnerSurfaceCard(gap = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChimeMascot(
                mood = mood,
                pose = ChimePose.Full,
                size = 76.dp,
                pulseKey = pulseKey,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EText(
                        text = roleName.ifBlank { str("learner.speaking.chime_name") },
                        style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = c.ink,
                        maxLines = 1,
                    )
                    if (liveSessionActive) {
                        LearnerSoftTag(text = str("learner.speaking.live_ai_badge"), tone = LearnerTagTone.Green)
                    }
                }
                EText(
                    text = str(statusKey),
                    style = TextStyles.Small,
                    color = c.ink2,
                    maxLines = 2,
                )
                if (onPlayLatest != null && !isFinished) {
                    LearnerPillCta(
                        text = str("learner.speaking.play_tts"),
                        style = LearnerPillStyle.Soft,
                        onClick = onPlayLatest,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SpeakingSessionGateBar(
    signedIn: Boolean,
    needsVerification: Boolean,
    onVerify: () -> Unit,
    onSignIn: () -> Unit,
) {
    if (signedIn && needsVerification) {
        LearnerCalloutBar(
            text = str("learner.speaking.verify_hint"),
            tone = LearnerCalloutTone.Warning,
            trailing = {
                LearnerPillCta(
                    text = str("learner.speaking.verify_cta"),
                    style = LearnerPillStyle.Solid,
                    onClick = onVerify,
                )
            },
        )
    } else if (!signedIn) {
        LearnerCalloutBar(
            text = str("learner.speaking.guided_hint"),
            tone = LearnerCalloutTone.Info,
            trailing = {
                LearnerPillCta(
                    text = str("learner.speaking.signin_cta"),
                    style = LearnerPillStyle.Soft,
                    onClick = onSignIn,
                )
            },
        )
    } else {
        LearnerCalloutBar(text = str("learner.speaking.guided_hint"), tone = LearnerCalloutTone.Info)
    }
}

@Composable
internal fun SpeakingDoneSummaryCard(
    hitCount: Int,
    targetCount: Int,
    finishReport: FinishSpeakingSessionResponseDto?,
    onRestart: () -> Unit,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    LearnerSurfaceCard(gap = 10.dp) {
        EText(text = str("learner.speaking.done_banner"), style = TextStyles.Body, color = c.okDark)
        EText(
            text = s.format("learner.speaking.hit_summary", hitCount, targetCount.coerceAtLeast(1)),
            style = TextStyles.Small,
            color = c.ink2,
        )
        val remedial = finishReport?.remedialLessons?.firstOrNull()
        if (remedial != null && remedial.courseId.isNotBlank() && remedial.lessonId.isNotBlank()) {
            val lTitle = normalizedLocalizedText(remedial.lessonTitle)[explainLang].ifBlank { remedial.lessonId }
            LearnerPillCta(
                text = s.format("learner.speaking.remedial_cta", lTitle),
                style = LearnerPillStyle.Solid,
                onClick = {
                    nav.go(Route.LessonRoute(remedial.courseId, PlayIds.NODE, PlayIds.lesson(remedial.lessonId)))
                },
            )
        }
        LearnerPillCta(
            text = str("learner.speaking.restart"),
            style = LearnerPillStyle.Soft,
            onClick = onRestart,
        )
    }
}
