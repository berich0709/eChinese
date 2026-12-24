package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

enum class LearnerTagTone { Brand, Gold, Green, Danger, Neutral }

/**
 * Web `.learner-soft-tag`：柔和语义标签（8dp 圆角）。
 */
@Composable
fun LearnerSoftTag(
    text: String,
    modifier: Modifier = Modifier,
    tone: LearnerTagTone = LearnerTagTone.Brand,
) {
    val c = LocalTokens.current.colors
    val (bg, fg) = when (tone) {
        LearnerTagTone.Brand -> c.brandSoft to c.brand
        LearnerTagTone.Gold -> c.goldSoft to c.goldDark
        LearnerTagTone.Green -> c.okBg to c.okDark
        LearnerTagTone.Danger -> c.badBg to c.badDark
        LearnerTagTone.Neutral -> c.sunken to c.ink2
    }
    val shape = RoundedCornerShape(LearnerRadiusSm)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = text,
            style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp),
            color = fg,
            maxLines = 1,
        )
    }
}

/**
 * Web `.learner-hero-chip` & `--gold`：深色舞台顶部的胶囊徽标。
 */
@Composable
fun LearnerHeroChip(
    text: String,
    modifier: Modifier = Modifier,
    gold: Boolean = false,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.pill)
    val bg = if (gold) c.gold else c.onBrand.copy(alpha = 0.14f)
    val fg = if (gold) Color.White else c.onBrand.copy(alpha = 0.94f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = text,
            style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp),
            color = fg,
            maxLines = 1,
        )
    }
}

enum class LearnerBarTone { Brand, Dark, Gold, Green }

/**
 * Web `.learner-thin-bar`：6dp 纤细圆角进度条。
 */
@Composable
fun LearnerThinBar(
    progress: Float,
    modifier: Modifier = Modifier,
    tone: LearnerBarTone = LearnerBarTone.Brand,
    height: Dp = 6.dp,
    trackColor: Color = LocalTokens.current.colors.sunken,
) {
    val t = LocalTokens.current
    val c = t.colors
    val fill = when (tone) {
        LearnerBarTone.Brand -> c.brand
        LearnerBarTone.Dark -> c.exam
        LearnerBarTone.Gold -> c.gold
        LearnerBarTone.Green -> c.ok
    }
    val clamped = progress.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(t.radii.pill)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor, shape),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(fill, shape),
            )
        }
    }
}

/**
 * Web `.review-segmented`：分段胶囊切换器（用于「微复习 | 错题本」等）。
 */
@Composable
fun LearnerSegmentedSwitch(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val c = t.colors
    val outerShape = RoundedCornerShape(t.radii.pill)
    Row(
        modifier = modifier
            .clip(outerShape)
            .background(c.sunken, outerShape)
            .border(1.dp, c.line, outerShape)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (key, label) ->
            val selected = key == selectedKey
            val itemShape = RoundedCornerShape(t.radii.pill)
            val source = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .pressable(source)
                    .clip(itemShape)
                    .background(if (selected) c.card else Color.Transparent, itemShape)
                    .defaultMinSize(minHeight = 36.dp)
                    .clickable(interactionSource = source, indication = null, role = Role.Button) { onSelect(key) }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                EText(
                    text = label,
                    style = TextStyles.Small.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (selected) c.brand else c.ink2,
                    maxLines = 1,
                )
            }
        }
    }
}
