package com.echinese.feature.exam.prep

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Paper
import com.echinese.core.platform.api.AudioState

/*
 * 考前预检页（REQ-011）的三张卡片：考试结构、真实媒体预下载进度（带失败重试）、设备试音检测。
 */

@Composable
internal fun PrepStructureCard(paper: Paper?) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EText(s["exam.v6prep.structure"], style = TextStyles.Title, color = t.colors.ink)
            paper?.sections?.forEach { sec ->
                val qCount = sec.groups.sumOf { it.items.size }
                val mins = sec.durationSec?.takeIf { it > 0 }?.let { (it + 59) / 60 }
                val meta = if (mins != null) {
                    s.format("exam.v6prep.part_meta", qCount, mins)
                } else {
                    s.format("exam.v6prep.part_q", qCount)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EText(sec.title[s.lang].ifBlank { sec.id }, style = TextStyles.Body, color = t.colors.ink)
                    EText(meta, style = TextStyles.Small, color = t.colors.brandInk)
                }
            }
            EText(s["exam.v6prep.rule_listening"], style = TextStyles.Small, color = t.colors.muted)
            EText(s["exam.v6prep.rule_locked"], style = TextStyles.Micro, color = t.colors.badDark)
        }
    }
}

@Composable
internal fun PrepPreloadCard(
    status: PaperLoadStatus,
    progress: PreloadProgress,
    onRetryPaper: () -> Unit,
    onRetryFailedMedia: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val hasFailedMedia = status == PaperLoadStatus.Ready && progress.finished && progress.failed.isNotEmpty()
    val (label, tone) = when {
        status == PaperLoadStatus.Failed -> s["exam.v6prep.preload.failed"] to BadgeTone.Danger
        status == PaperLoadStatus.Loading -> s["exam.v6prep.preload.loading"] to BadgeTone.Brand
        !progress.finished -> s.format("exam.v6prep.preload.progress", progress.done, progress.total) to BadgeTone.Brand
        hasFailedMedia -> s.format("exam.v6prep.preload.partial", progress.failed.size) to BadgeTone.Gold
        else -> s["exam.v6prep.preload.ready"] to BadgeTone.Ok
    }
    val barFraction = when (status) {
        PaperLoadStatus.Loading, PaperLoadStatus.Failed -> 0f
        PaperLoadStatus.Ready -> progress.fraction
    }
    val barColor = when {
        status == PaperLoadStatus.Failed -> t.colors.bad
        hasFailedMedia -> t.colors.gold
        status == PaperLoadStatus.Ready && progress.allOk -> t.colors.ok
        else -> t.colors.brand
    }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (status == PaperLoadStatus.Failed) onRetryPaper else null,
        padding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(s["exam.v6prep.preload.title"], style = TextStyles.Title, color = t.colors.ink)
                StatusBadge(text = label, tone = tone)
            }
            MiniBar(progress = barFraction, color = barColor)
            if (hasFailedMedia) {
                LineButton(
                    text = s["exam.v6prep.preload.retry_media"],
                    onClick = onRetryFailedMedia,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun PrepAudioCheckCard(
    paperReady: Boolean,
    sampleAudio: MediaRef?,
    audioState: AudioState,
    playedTest: Boolean,
    audioConfirmed: Boolean,
    onPlay: () -> Unit,
    onToggleConfirm: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val hasAudio = sampleAudio != null
    val activeUrl = sampleAudio?.url
    val isPlaying = activeUrl != null &&
        ((audioState is AudioState.Playing && audioState.url == activeUrl) ||
            (audioState is AudioState.Loading && audioState.url == activeUrl))
    val isFailed = activeUrl != null && audioState is AudioState.Failed && audioState.url == activeUrl
    val borderColor = when {
        paperReady && !hasAudio -> t.colors.ok
        audioConfirmed -> t.colors.ok
        else -> t.colors.exam
    }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = borderColor,
        padding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EText(s["exam.v6prep.audio.title"], style = TextStyles.Title, color = t.colors.ink)
            if (paperReady && !hasAudio) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(t.radii.md))
                        .background(t.colors.bg)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EIcon(EIcons.Speaker, t.colors.muted, size = 20.dp)
                    EText(s["exam.v6prep.audio.none"], style = TextStyles.Small, color = t.colors.muted)
                }
            } else {
                val playText = when {
                    isFailed -> s["exam.v6prep.audio.failed"]
                    isPlaying -> s["exam.v6prep.audio.playing"]
                    playedTest -> s["exam.v6prep.audio.played"]
                    else -> s["exam.v6prep.audio.play"]
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(t.radii.md))
                        .background(if (isFailed) t.colors.badBg else t.colors.examSoft)
                        .clickable(enabled = hasAudio, role = Role.Button, onClick = onPlay)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EIcon(EIcons.Speaker, if (isFailed) t.colors.bad else t.colors.exam, size = 20.dp)
                    EText(
                        text = playText,
                        style = TextStyles.Small,
                        color = if (isFailed) t.colors.bad else t.colors.exam,
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(t.radii.sm))
                        .clickable(role = Role.Checkbox, onClick = onToggleConfirm)
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (audioConfirmed) t.colors.brand else t.colors.card)
                            .border(
                                2.dp,
                                if (audioConfirmed) t.colors.brand else t.colors.muted,
                                RoundedCornerShape(6.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (audioConfirmed) EIcon(EIcons.Check, t.colors.onBrand, size = 14.dp)
                    }
                    EText(
                        text = s["exam.v6prep.audio.confirm"],
                        modifier = Modifier.weight(1f),
                        style = TextStyles.Small,
                        color = t.colors.ink,
                    )
                }
            }
        }
    }
}
