package com.echinese.feature.learn.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.learning.ProgressSnapshot

/** 卡片里的进度条用 6dp（原型 .lcard .mb），与 D-05 LinearBar 同一组件。 */
private val QuestBarHeight = 6.dp

private val CardIconSize = 38.dp
private val CardIconGlyph = 22.dp

/**
 * 今日任务卡（原型 .lcard 左）：目标图标 + 标题 + 今日分钟数 / 每日目标 + 金色进度条。
 * 只读卡片，整卡不可点；[progress] 为 null 时数值按 0 显示。
 */
@Composable
internal fun DailyQuestCard(progress: ProgressSnapshot?, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val minutes = progress?.minutesToday ?: 0
    val goal = progress?.dailyGoalMinutes ?: 0
    HomeCard(
        icon = EIcons.Target,
        iconTint = t.colors.goldDark,
        iconBackground = t.colors.goldSoft,
        title = strings["learn.home.daily.title"],
        modifier = modifier,
    ) {
        EText(
            strings.format("learn.home.daily.minutes", minutes, goal),
            style = TextStyles.Micro,
            color = t.colors.muted,
            maxLines = 1,
        )
        LinearBar(
            progress = questFraction(minutes, goal),
            height = QuestBarHeight,
            color = t.colors.gold,
            trackColor = t.colors.line,
        )
    }
}

/**
 * 复习卡（原型 .lcard 右）：复习图标 + 标题 + 到期数量；整卡可点，由调用方决定去哪。
 * [dueCount] 为负数时按 0 显示。
 */
@Composable
internal fun ReviewDueCard(dueCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    HomeCard(
        icon = EIcons.Practice,
        iconTint = t.colors.brand,
        iconBackground = t.colors.brandSoft,
        title = strings["learn.home.review.title"],
        onClick = onClick,
        modifier = modifier,
    ) {
        EText(
            strings.format("learn.home.review.due", dueCount.coerceAtLeast(0)),
            style = TextStyles.Micro,
            color = t.colors.muted,
            maxLines = 1,
        )
        // 原型里两张卡由 grid 等高；右卡没有进度条，用等高的尾部空白保持两卡底边对齐。
        Spacer(Modifier.height(QuestBarHeight))
    }
}

/** 两张卡共用的外壳：图标块 + 标题 + 自定义内容；样式对齐原型 .lcard（描边 + 底部厚度 + 16dp 圆角）。 */
@Composable
private fun HomeCard(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        onClick = onClick,
        raised = true,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.sm),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            Box(
                Modifier
                    .size(CardIconSize)
                    .clip(RoundedCornerShape(t.radii.sm))
                    .background(iconBackground),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(icon, iconTint, size = CardIconGlyph)
            }
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    title,
                    style = TextStyles.Small.copy(fontWeight = FontWeight.ExtraBold),
                    color = t.colors.ink,
                    maxLines = 1,
                )
                content()
            }
        }
    }
}

/**
 * 今日任务比例：目标为 0 或负数时返回 0（避免除以 0），超过目标按 100% 显示，
 * 负的已完成分钟数按 0 处理。抽成纯函数便于单测覆盖边界数据。
 */
internal fun questFraction(minutesToday: Int, dailyGoalMinutes: Int): Float {
    if (dailyGoalMinutes <= 0) return 0f
    return (minutesToday.coerceAtLeast(0).toFloat() / dailyGoalMinutes).coerceIn(0f, 1f)
}
