package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/** Web Learner 20dp 圆角（--ui-radius-xl = 20px）。 */
val LearnerRadiusXl: Dp = 20.dp

/** Web Learner 14dp 圆角（--ui-radius-lg = 14px）。 */
val LearnerRadiusLg: Dp = 14.dp

/** Web Learner 10dp 圆角（--ui-radius-md = 10px）。 */
val LearnerRadiusMd: Dp = 10.dp

/** Web Learner 8dp 圆角（--ui-radius-sm = 8px）。 */
val LearnerRadiusSm: Dp = 8.dp

/**
 * Web `.learner-surface-card`：瓷白表面 + 1dp 默认描边 + 20dp 圆角 + 20dp 内边距。
 */
@Composable
fun LearnerSurfaceCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(20.dp),
    gap: Dp = 12.dp,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(LearnerRadiusXl)
    val bg = if (selected) c.brandSoft else c.card
    val borderColor = if (selected) c.brand else c.line
    val borderW = if (selected) 2.dp else t.bento.cardBorderWidth
    val base = if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        modifier
            .fillMaxWidth()
            .pressable(source)
            .clip(shape)
            .background(bg, shape)
            .border(borderW, borderColor, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
    } else {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg, shape)
            .border(borderW, borderColor, shape)
    }
    Column(
        modifier = base.padding(padding),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/**
 * Web `.learner-surface-card--soft`：青花浅蓝底（#EEF3F9）+ infoBorder 描边（#C6D6E8）+ 20dp 圆角。
 */
@Composable
fun LearnerSoftCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(20.dp),
    gap: Dp = 12.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusXl)
    val base = if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        modifier
            .fillMaxWidth()
            .pressable(source)
            .clip(shape)
            .background(c.brandSoft, shape)
            .border(1.dp, c.infoBorder, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
    } else {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.brandSoft, shape)
            .border(1.dp, c.infoBorder, shape)
    }
    Column(
        modifier = base.padding(padding),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/**
 * Web `.learner-hero-stage` / `.learner-course-sidebar-card`：深景德青花舞台（#1B2A41）+ 20dp 圆角 + 24dp 内边距。
 */
@Composable
fun LearnerHeroStage(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(24.dp),
    gap: Dp = 18.dp,
    backgroundColor: Color = LocalTokens.current.colors.exam,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(LearnerRadiusXl)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor, shape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/**
 * Web `.learner-frosted-panel`：深色舞台内部的半透明磨砂面板（10% 白色填充 + 14% 描边 + 14dp 圆角）。
 */
@Composable
fun LearnerFrostedPanel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    gap: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.onBrand.copy(alpha = 0.10f), shape)
            .border(1.dp, c.onBrand.copy(alpha = 0.14f), shape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/**
 * Web `.learner-mini-card`：紧凑双列信息卡（14dp 圆角，16dp 内边距，左右分布）。
 */
@Composable
fun LearnerMiniCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val base = if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        modifier
            .fillMaxWidth()
            .pressable(source)
            .clip(shape)
            .background(c.card, shape)
            .border(1.dp, c.line, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
    } else {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card, shape)
            .border(1.dp, c.line, shape)
    }
    Row(
        modifier = base.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        content = content,
    )
}

enum class LearnerCalloutTone { Info, Warning, Success, Danger, Neutral }

/**
 * Web `.learner-callout-bar` / `.learner-notice-bar`：提示横幅条。
 */
@Composable
fun LearnerCalloutBar(
    text: String,
    modifier: Modifier = Modifier,
    tone: LearnerCalloutTone = LearnerCalloutTone.Info,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalTokens.current.colors
    val (bg, border, fg) = when (tone) {
        LearnerCalloutTone.Info -> Triple(c.brandSoft, c.infoBorder, c.ink2)
        LearnerCalloutTone.Warning -> Triple(c.goldSoft, c.warningBorder, c.goldDark)
        LearnerCalloutTone.Success -> Triple(c.okBg, c.successBorder, c.okDark)
        LearnerCalloutTone.Danger -> Triple(c.badBg, c.dangerBorder, c.badDark)
        LearnerCalloutTone.Neutral -> Triple(c.sunken, c.line, c.ink2)
    }
    val shape = RoundedCornerShape(LearnerRadiusLg)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, border, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EText(
            text = text,
            modifier = Modifier.weight(1f),
            style = TextStyles.Small,
            color = fg,
        )
        trailing?.invoke()
    }
}

/**
 * Web `.learner-section-head`：区块标题行 + 右侧可选文字链接（如「查看全部 ›」）。
 */
@Composable
fun LearnerSectionHead(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalTokens.current.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        EText(
            text = title,
            modifier = Modifier.weight(1f, fill = false),
            style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = c.ink,
        )
        when {
            trailing != null -> trailing()
            actionLabel != null && onAction != null -> {
                val source = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .pressable(source)
                        .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onAction)
                        .padding(vertical = 4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        EText(
                            text = actionLabel,
                            style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                            color = c.brand,
                        )
                        EIcon(EIcons.ChevR, c.brand, size = 14.dp)
                    }
                }
            }
        }
    }
}
