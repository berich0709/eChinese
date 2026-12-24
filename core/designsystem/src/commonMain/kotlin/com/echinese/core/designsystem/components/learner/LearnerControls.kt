package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
 * Web `.learner-tactile-btn`：3dp 立体底边（lip / brandDark）主行动按钮，14dp 圆角，最小高 46dp。
 */
@Composable
fun LearnerTactileButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fullWidth: Boolean = false,
    trailingIcon: ImageVector? = null,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }
    val bg = if (enabled) c.brand else c.lock
    val lip = if (enabled) c.lip else c.lockDark
    val fg = if (enabled) c.onBrand else c.lockInk
    val widthMod = if (fullWidth) modifier.fillMaxWidth() else modifier
    Box(
        modifier = widthMod
            .pressable(source, enabled = enabled)
            .clip(shape)
            .background(lip, shape)
            .padding(bottom = 3.dp)
            .background(bg, shape)
            .defaultMinSize(minHeight = 46.dp)
            .then(
                if (enabled) {
                    Modifier.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EText(
                text = text,
                style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = fg,
                maxLines = 1,
            )
            if (trailingIcon != null) {
                EIcon(trailingIcon, fg, size = 16.dp)
            }
        }
    }
}

/**
 * Web `.learner-inverse-btn`：深色 Hero 舞台上的反白实心主按钮（白底 + #1B2A41 字，14dp 圆角，44dp 高）。
 */
@Composable
fun LearnerInverseButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fullWidth: Boolean = false,
    trailingIcon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }
    val widthMod = if (fullWidth) modifier.fillMaxWidth() else modifier
    val fg = Color(0xFF1B2A41)
    Box(
        modifier = widthMod
            .pressable(source)
            .clip(shape)
            .background(Color.White, shape)
            .defaultMinSize(minHeight = 44.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EText(
                text = text,
                style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = fg,
                maxLines = 1,
            )
            if (trailingIcon != null) {
                EIcon(trailingIcon, fg, size = 16.dp)
            }
        }
    }
}

/**
 * Web `.learner-ghost-dark-btn`：深色舞台上的半透描边次要按钮。
 */
@Composable
fun LearnerGhostDarkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fullWidth: Boolean = false,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }
    val widthMod = if (fullWidth) modifier.fillMaxWidth() else modifier
    Box(
        modifier = widthMod
            .pressable(source)
            .clip(shape)
            .background(c.onBrand.copy(alpha = 0.12f), shape)
            .border(1.dp, c.onBrand.copy(alpha = 0.28f), shape)
            .defaultMinSize(minHeight = 44.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = text,
            style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
            color = c.onBrand,
            maxLines = 1,
        )
    }
}

enum class LearnerPillStyle { Solid, Soft, Outline, DangerOutline }

/**
 * Web `.learner-pill-cta` & `--soft` & 描边胶囊按钮（圆角 999dp，最小高 36dp）。
 */
@Composable
fun LearnerPillCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: LearnerPillStyle = LearnerPillStyle.Solid,
    enabled: Boolean = true,
    fullWidth: Boolean = false,
    trailingIcon: ImageVector? = null,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.pill)
    val source = remember { MutableInteractionSource() }
    val (bg, borderColor, fg) = when {
        !enabled -> Triple(c.sunken, c.line, c.lockInk)
        style == LearnerPillStyle.Solid -> Triple(c.brand, Color.Transparent, c.onBrand)
        style == LearnerPillStyle.Soft -> Triple(c.brandSoft, c.infoBorder, c.brand)
        style == LearnerPillStyle.DangerOutline -> Triple(c.badBg, c.dangerBorder, c.bad)
        else -> Triple(c.card, c.line, c.ink2)
    }
    val widthMod = if (fullWidth) modifier.fillMaxWidth() else modifier
    Box(
        modifier = widthMod
            .pressable(source, enabled = enabled)
            .clip(shape)
            .background(bg, shape)
            .then(if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .defaultMinSize(minHeight = 36.dp)
            .then(
                if (enabled) {
                    Modifier.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EText(
                text = text,
                style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
            )
            if (trailingIcon != null) {
                EIcon(trailingIcon, fg, size = 14.dp)
            }
        }
    }
}

/**
 * Web `.learner-filter-pill` & `--sm`：频道/语言/目标筛选胶囊。
 */
@Composable
fun LearnerFilterPill(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    small: Boolean = false,
    softActive: Boolean = false,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.pill)
    val source = remember { MutableInteractionSource() }
    val bg = when {
        active && softActive -> c.brandSoft
        active -> c.brand
        else -> c.card
    }
    val border = if (active) c.brand else c.line
    val fg = when {
        active && softActive -> c.brand
        active -> c.onBrand
        else -> c.ink2
    }
    val minH = if (small) 30.dp else 36.dp
    val pad = if (small) PaddingValues(horizontal = 12.dp, vertical = 4.dp) else PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    Box(
        modifier = modifier
            .pressable(source)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, border, shape)
            .defaultMinSize(minHeight = minH)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(pad),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = text,
            style = if (small) {
                TextStyles.Small.copy(fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
            } else {
                TextStyles.Small.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
            },
            color = fg,
            maxLines = 1,
        )
    }
}

/**
 * Web `.learner-back-link`：顶部「← 返回…」青花主色文字按钮。
 */
@Composable
fun LearnerBackLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalTokens.current.colors
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .pressable(source)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EIcon(LearnerIcons.ArrowLeft, c.brand, size = 16.dp)
        EText(
            text = text,
            style = TextStyles.Small.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = c.brand,
        )
    }
}
