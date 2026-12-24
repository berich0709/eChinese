package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * Figma `DiscoveryCard`：插画零悬浮角标（规范红线），考试卡带 5dp 琥珀金书脊。
 */
@Composable
fun FigmaDiscoveryCard(
    title: String,
    signalLabel: String,
    metaLabel: String,
    ctaLabel: String,
    coverArt: LearnerCoverArt,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    progress: Float? = null,
    isExam: Boolean = false,
    signalTone: LearnerTagTone = if (isExam) LearnerTagTone.Gold else LearnerTagTone.Brand,
) {
    val t = LocalTokens.current
    val c = t.colors
    val b = t.bento
    val shape = RoundedCornerShape(LearnerRadiusXl)
    val source = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressable(source)
            .clip(shape)
            .background(c.card, shape)
            .border(b.cardBorderWidth, c.line, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
    ) {
        if (isExam) {
            Box(Modifier.width(5.dp).height(228.dp).background(c.gold))
        }
        Column(modifier = Modifier.weight(1f)) {
            val inset = b.mediaInset
            Box(Modifier.fillMaxWidth().padding(start = inset, end = inset, top = inset)) {
                LearnerCoverArtwork(
                    art = coverArt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .then(if (inset > 0.dp) Modifier.clip(RoundedCornerShape(LearnerRadiusLg)) else Modifier),
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LearnerSoftTag(text = signalLabel, tone = signalTone)
                    EText(text = metaLabel, style = TextStyles.Small.copy(fontSize = 11.sp), color = c.muted, maxLines = 1)
                }
                EText(
                    text = title,
                    style = TextStyles.H2.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp),
                    color = c.ink,
                    maxLines = 2,
                )
                if (!subtitle.isNullOrBlank()) {
                    EText(
                        text = subtitle,
                        style = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = c.ink2,
                        maxLines = 2,
                    )
                }
                if (progress != null) {
                    LearnerThinBar(progress = progress, tone = if (isExam) LearnerBarTone.Gold else LearnerBarTone.Brand)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    EText(
                        text = ctaLabel,
                        style = TextStyles.Small.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = c.brand,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Figma `CompactFeedCard`：移动端 2 列瀑布探索小卡（4:3 干净封面 + 唯一推荐信号 + 热度保护底栏）。
 */
@Composable
fun FigmaCompactFeedCard(
    title: String,
    signalLabel: String,
    footerMeta: String,
    coverArt: LearnerCoverArt,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isExam: Boolean = false,
) {
    val t = LocalTokens.current
    val c = t.colors
    val b = t.bento
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }
    val inset = if (b.mediaInset > 0.dp) 6.dp else 0.dp

    Column(
        modifier = modifier
            .pressable(source)
            .clip(shape)
            .background(c.card, shape)
            .border(b.cardBorderWidth, if (isExam) c.warningBorder else c.line, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().padding(start = inset, end = inset, top = inset)) {
            LearnerCoverArtwork(
                art = coverArt,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.38f)
                    .then(if (inset > 0.dp) Modifier.clip(RoundedCornerShape(LearnerRadiusMd)) else Modifier),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LearnerSoftTag(text = signalLabel, tone = if (isExam) LearnerTagTone.Gold else LearnerTagTone.Brand)
            EText(
                text = title,
                style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 19.sp),
                color = c.ink,
                maxLines = 2,
            )
            EText(text = footerMeta, style = TextStyles.Small.copy(fontSize = 11.sp), color = c.muted, maxLines = 1)
        }
    }
}
