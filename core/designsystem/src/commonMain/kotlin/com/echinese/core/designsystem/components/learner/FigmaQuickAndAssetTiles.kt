package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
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
 * Figma `QuickPracticePosterCard`：首页「5 分钟速练 · 微课与 AI 开口」横向海报小卡。
 */
@Composable
fun FigmaQuickPracticePosterCard(
    badge: String,
    title: String,
    subtitle: String,
    ctaLabel: String,
    coverArt: LearnerCoverArt,
    tileIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val c = t.colors
    val b = t.bento
    val (bg, borderColor) = when (tileIndex % 3) {
        0 -> b.tile1Bg to b.tile1Border
        1 -> b.tile2Bg to b.tile2Border
        else -> b.tile3Bg to b.tile3Border
    }
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .width(164.dp)
            .pressable(source)
            .clip(shape)
            .background(bg, shape)
            .border(b.cardBorderWidth, borderColor, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LearnerCoverArtwork(
            art = coverArt,
            modifier = Modifier.fillMaxWidth().height(78.dp).clip(RoundedCornerShape(LearnerRadiusMd)),
        )
        EText(text = badge, style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = c.brandInk, maxLines = 1)
        EText(text = title, style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp), color = c.ink, maxLines = 2)
        EText(text = subtitle, style = TextStyles.Small.copy(fontSize = 11.sp, lineHeight = 15.sp), color = c.ink2, maxLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            EText(text = ctaLabel, style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = c.brand, maxLines = 1)
            EIcon(LearnerIcons.ArrowRight, c.brand, size = 13.dp)
        }
    }
}

/**
 * Figma `M-U1`「我的学习资产」2×2 Bento 磁贴卡。
 */
@Composable
fun FigmaAssetBentoTile(
    icon: ImageVector,
    title: String,
    valueText: String,
    subtitle: String,
    tileIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val c = t.colors
    val b = t.bento
    val (bg, borderColor) = when (tileIndex % 4) {
        0 -> b.tile1Bg to b.tile1Border
        1 -> b.tile3Bg to b.tile3Border
        2 -> b.tile2Bg to b.tile2Border
        else -> b.tile4Bg to b.tile4Border
    }
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .pressable(source)
            .clip(shape)
            .background(bg, shape)
            .border(b.cardBorderWidth, borderColor, shape)
            .defaultMinSize(minHeight = 90.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape).background(c.card.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(icon, c.brand, size = 15.dp)
            }
            EText(text = valueText, style = TextStyles.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = c.brandInk, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EText(text = title, style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.ink, maxLines = 1)
            EText(text = subtitle, style = TextStyles.Small.copy(fontSize = 11.sp), color = c.ink2, maxLines = 1)
        }
    }
}
