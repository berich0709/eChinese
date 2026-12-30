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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * Web `DiscoveryCard`（对齐最新 Web 390×844 精选卡与发现流大卡）：
 * - 支持真实远程水彩封面 [coverUrl]（离线/单测平滑回退 [coverArt]）；
 * - 封面左上角可选半透深色级别胶囊 [levelBadge]（如 `HSK 1`），右上角可选供给徽标 [supplyBadge]（如 `✨ 新上线`）；
 * - 底部支持左进度文字 [bottomMeta] + 右侧带矢量箭头的行动链接 [ctaLabel]。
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
    coverUrl: String? = null,
    levelBadge: String? = null,
    supplyBadge: String? = null,
    subtitle: String? = null,
    bottomMeta: String? = null,
    progress: Float? = null,
    isExam: Boolean = false,
    showCtaArrow: Boolean = false,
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
        if (isExam && coverUrl.isNullOrBlank()) {
            Box(Modifier.width(5.dp).height(236.dp).background(c.gold))
        }
        Column(modifier = Modifier.weight(1f)) {
            val inset = b.mediaInset
            Box(Modifier.fillMaxWidth().padding(start = inset, end = inset, top = inset)) {
                LearnerCoverBox(
                    art = coverArt,
                    coverUrl = coverUrl,
                    contentDescription = title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .then(if (inset > 0.dp) Modifier.clip(RoundedCornerShape(LearnerRadiusLg)) else Modifier),
                )
                if (!levelBadge.isNullOrBlank()) {
                    val pillShape = RoundedCornerShape(t.radii.pill)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .clip(pillShape)
                            .background(Color(0xFF1B2434).copy(alpha = 0.76f), pillShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        EText(
                            text = levelBadge,
                            style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
                if (!supplyBadge.isNullOrBlank()) {
                    val pillShape = RoundedCornerShape(t.radii.pill)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(pillShape)
                            .background(c.card.copy(alpha = 0.92f), pillShape)
                            .border(1.dp, c.line, pillShape)
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        EText(
                            text = supplyBadge,
                            style = TextStyles.Small.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = c.brand,
                            maxLines = 1,
                        )
                    }
                }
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
                    EText(text = metaLabel, style = TextStyles.Small.copy(fontSize = 12.sp), color = c.muted, maxLines = 1)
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
                        style = TextStyles.Small.copy(fontSize = 13.sp, lineHeight = 18.sp),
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
                    horizontalArrangement = if (!bottomMeta.isNullOrBlank()) Arrangement.SpaceBetween else Arrangement.End,
                ) {
                    if (!bottomMeta.isNullOrBlank()) {
                        EText(
                            text = bottomMeta,
                            style = TextStyles.Small.copy(fontSize = 12.sp),
                            color = c.muted,
                            maxLines = 1,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        EText(
                            text = ctaLabel,
                            style = TextStyles.Small.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = c.brand,
                            maxLines = 1,
                        )
                        if (showCtaArrow) {
                            EIcon(LearnerIcons.ArrowRight, c.brand, size = 14.dp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Web `CompactFeedCard`：移动端 2 列探索小卡（支持真实远程封面 [coverUrl] + 左上角轻级别胶囊 + 推荐信号徽标）。
 */
@Composable
fun FigmaCompactFeedCard(
    title: String,
    signalLabel: String,
    footerMeta: String,
    coverArt: LearnerCoverArt,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    badgeLabel: String? = null,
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
            LearnerCoverBox(
                art = coverArt,
                coverUrl = coverUrl,
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.42f)
                    .then(if (inset > 0.dp) Modifier.clip(RoundedCornerShape(LearnerRadiusMd)) else Modifier),
            )
            if (!badgeLabel.isNullOrBlank()) {
                val pillShape = RoundedCornerShape(t.radii.pill)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(pillShape)
                        .background(Color(0xFF1B2434).copy(alpha = 0.75f), pillShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    EText(
                        text = badgeLabel,
                        style = TextStyles.Small.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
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
