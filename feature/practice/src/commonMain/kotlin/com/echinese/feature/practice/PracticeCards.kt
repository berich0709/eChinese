package com.echinese.feature.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.tokens.LocalTokens

/** 原型 .hero 的底部厚度；颜色用 brandDark，和主色卡片形成层次。 */
private val HeroDepth = 5.dp

/** 原型 .btn-w 的底部厚度。 */
private val CtaDepth = 4.dp

/** 原型 .hero::after 的「复」字：120px、粗体、10% 不透明度。 */
private val WatermarkStyle = TextStyle(
    fontSize = 120.sp,
    lineHeight = 120.sp,
    fontWeight = FontWeight.Bold,
)

/** 图标块（原型 .stile .si / .lcard .si）：40dp 方块、12dp 圆角、22dp 单色图标。 */
@Composable
private fun IconBlock(icon: ImageVector, tint: Color, background: Color) {
    val t = LocalTokens.current
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(t.radii.md))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(icon, tint, size = 22.dp)
    }
}

/**
 * 今日复习大卡（原型 .hero）：brand 底、右侧「复」字水印、到期数与预计分钟、白色开始按钮。
 * 预计分钟由 [PracticeUiState.reviewMinutes] 计算好，这里只显示。
 */
@Composable
internal fun ReviewHero(state: PracticeUiState, onClick: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.xxl)
    val due = state.dueToday.coerceAtLeast(0)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = HeroDepth)
            .drawBehind {
                drawRoundRect(
                    color = t.colors.brandDark,
                    topLeft = Offset(0f, HeroDepth.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(t.radii.xxl.toPx()),
                )
            }
            .clip(shape)
            .background(t.colors.brand),
    ) {
        // 水印不参与 hero 的尺寸测量，避免大字号把卡片撑高。
        Box(Modifier.matchParentSize()) {
            EText(
                text = strings["practice.review.watermark"],
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-18).dp),
                style = WatermarkStyle,
                color = t.colors.onBrand.copy(alpha = 0.1f),
                maxLines = 1,
            )
        }
        Column(Modifier.padding(t.spacing.xl)) {
            EText(
                text = strings["practice.review.title"],
                style = TextStyles.H2,
                color = t.colors.onBrand,
                maxLines = 1,
            )
            Spacer(Modifier.height(t.spacing.xs))
            EText(
                text = strings.format("practice.review.meta", due, state.reviewMinutes),
                style = TextStyles.Small,
                color = t.colors.onBrand.copy(alpha = 0.9f),
                maxLines = 1,
            )
            Spacer(Modifier.height(t.spacing.lg))
            ReviewCta(text = strings["practice.review.start"], onClick = onClick)
        }
    }
}

/** 白色开始按钮（原型 .btn-w）：白底、brandInk 字、46dp 高、底部 4dp 厚度。 */
@Composable
private fun ReviewCta(text: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.md)
    Box(
        modifier = Modifier
            .padding(bottom = CtaDepth)
            .drawBehind {
                drawRoundRect(
                    color = t.colors.scrim.copy(alpha = 0.15f),
                    topLeft = Offset(0f, CtaDepth.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(t.radii.md.toPx()),
                )
            }
            .clip(shape)
            .background(t.colors.onBrand)
            .clickable(role = Role.Button, onClick = onClick)
            .height(46.dp)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = text.uppercase(),
            style = TextStyles.Button,
            color = t.colors.brandInk,
            maxLines = 1,
        )
    }
}

/** 错题本 / 生词本数字卡（原型 .stile）：图标块、标题、大号数字 + item。 */
@Composable
internal fun CountCard(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        onClick = onClick,
        raised = true,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Column {
            IconBlock(icon, iconTint, iconBackground)
            Spacer(Modifier.height(t.spacing.sm))
            EText(title, style = TextStyles.Title, maxLines = 1)
            Row(
                Modifier.padding(top = t.spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                EText(
                    text = count.coerceAtLeast(0).toString(),
                    modifier = Modifier.alignByBaseline(),
                    style = TextStyles.H1,
                )
                EText(
                    text = LocalStrings.current["practice.items"],
                    modifier = Modifier.alignByBaseline(),
                    style = TextStyles.Small.copy(fontWeight = FontWeight.Bold),
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 专项练习卡（原型 .stile）：彩色图标块、当前语言标题、可选的中文小字。 */
@Composable
internal fun SkillCard(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        onClick = onClick,
        raised = true,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Column {
            IconBlock(icon, iconTint, iconBackground)
            Spacer(Modifier.height(t.spacing.sm))
            EText(title, style = TextStyles.Title, maxLines = 1)
            if (!subtitle.isNullOrBlank()) {
                EText(subtitle, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
            }
        }
    }
}
