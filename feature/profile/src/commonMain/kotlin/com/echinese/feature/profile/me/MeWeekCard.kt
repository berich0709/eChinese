package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 「本周记录」卡：7 天分钟柱状（今天高亮）+ 连续天数 + 本周总分钟。
 * 柱状是静态布局（不做动画），空数据时给一句说明。
 */
@Composable
internal fun WeekCard(state: MeUiState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EText(
                    text = s["profile.me.week.title"],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                StreakBadge(state.streakDays)
            }
            WeekBars(state.weekBars)
            if (state.weekMinutes > 0) {
                EText(
                    text = s.format("profile.me.week.total", state.weekMinutes),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            } else {
                EText(
                    text = s["profile.me.week.empty"],
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 7 天分钟柱状：有记录的天用品牌色，没学的天是一条浅色底线。
 * [highlightToday] 为 true 时今天用实心品牌色、其他有记录的天半透明；周报是历史回顾，全部实心。
 */
@Composable
internal fun WeekBars(bars: List<DayBarUi>, modifier: Modifier = Modifier, highlightToday: Boolean = true) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val max = bars.maxOfOrNull { it.minutes } ?: 0
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEachIndexed { index, bar ->
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                Box(
                    Modifier.fillMaxWidth().height(BarArea),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    BarColumn(bar = bar, maxMinutes = max, highlightToday = highlightToday)
                }
                EText(
                    text = s["ds.weekday.${index + 1}"],
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyles.Micro,
                    color = if (bar.today) t.colors.brandInk else t.colors.muted,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 一根柱：高度按本周最大分钟数等比；0 分钟画 3dp 底线，今天至少有一个可见的高亮。 */
@Composable
private fun BarColumn(bar: DayBarUi, maxMinutes: Int, highlightToday: Boolean) {
    val t = LocalTokens.current
    val height = barHeight(bar.minutes, maxMinutes)
    val color: Color = when {
        bar.today && highlightToday -> t.colors.brand
        bar.minutes > 0 && highlightToday -> t.colors.brand.copy(alpha = BarAlpha)
        bar.minutes > 0 -> t.colors.brand
        else -> t.colors.line
    }
    Box(
        Modifier
            .fillMaxWidth(if (bar.today) TodayBarWidth else BarWidth)
            .height(height)
            .clip(RoundedCornerShape(t.radii.xs))
            .background(color),
    )
}

/** 柱高：按最大值等比缩放到 [BarArea]；有记录至少 6dp，没记录 3dp。 */
internal fun barHeight(minutes: Int, maxMinutes: Int): Dp {
    if (minutes <= 0) return ZeroBarHeight
    if (maxMinutes <= 0) return MinBarHeight
    val fraction = minutes.toFloat() / maxMinutes
    return (BarArea * fraction).coerceAtLeast(MinBarHeight)
}

/** 连续天数：金色底 + 火焰图标（与学习首页的目标条一致）。 */
@Composable
private fun StreakBadge(days: Int) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .clip(RoundedCornerShape(t.radii.sm))
            .background(t.colors.goldSoft)
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EIcon(EIcons.Flame, t.colors.flame, size = 14.dp)
        EText(
            text = s.format("profile.me.week.streak", days.coerceAtLeast(0)),
            style = TextStyles.Micro,
            color = t.colors.goldDark,
            maxLines = 1,
        )
    }
}

private val BarArea = 52.dp
private val MinBarHeight = 6.dp
private val ZeroBarHeight = 3.dp
/** 今天放宽柱子（0–1 的宽度比例），其他天窄一些，和原型一样留缝。 */
private const val TodayBarWidth = 0.82f
private const val BarWidth = 0.62f
private const val BarAlpha = 0.45f
