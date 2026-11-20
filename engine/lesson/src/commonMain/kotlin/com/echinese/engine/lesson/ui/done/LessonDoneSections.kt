package com.echinese.engine.lesson.ui.done

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.CountingText
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.components.text.formatThousands
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.popIn
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.lesson.LessonState

/** 三项统计依次滚动的错开间隔（任务卡 M-25）。 */
private const val STAT_STAGGER_MILLIS = 120

/**
 * 统计项在行内的下标 → 数字滚动启动延迟：XP、正确率、用时依次错开 [STAT_STAGGER_MILLIS]。
 * 抽成纯函数便于单测固定「依次滚动」的节奏。
 */
internal fun statCountDelay(index: Int): Int = (index * STAT_STAGGER_MILLIS).coerceAtLeast(0)

/** 三格数据：总 XP、正确率、用时；没作答时（正确率未知）只显示两格。三项从 0 依次滚到终值。 */
@Composable
internal fun StatsRow(state: LessonState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val accuracy = accuracyPercent(state.correct, state.answered)
    val seconds = durationSeconds(state.finishedAtMs - state.startedAtMs)
    Row(
        Modifier.fillMaxWidth().padding(top = t.spacing.xxl),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        StatTile(
            label = s["lesson.done.xp"],
            tone = t.colors.gold,
            valueColor = t.colors.goldDark,
            modifier = Modifier.weight(1f),
            icon = EIcons.Bolt,
        ) {
            CountingText(
                value = state.xp,
                style = TextStyles.Question,
                color = t.colors.goldDark,
                maxLines = 1,
                startDelayMillis = statCountDelay(0),
                formatter = { formatThousands(it) },
            )
        }
        if (accuracy != null) {
            StatTile(
                label = s["lesson.done.accuracy"],
                tone = t.colors.ok,
                valueColor = t.colors.okDark,
                modifier = Modifier.weight(1f),
            ) {
                CountingText(
                    value = accuracy,
                    style = TextStyles.Question,
                    color = t.colors.okDark,
                    maxLines = 1,
                    startDelayMillis = statCountDelay(1),
                    formatter = { s.format("lesson.done.accuracy_value", it) },
                )
            }
        }
        StatTile(
            label = s["lesson.done.time"],
            tone = t.colors.blue,
            valueColor = t.colors.blueDark,
            modifier = Modifier.weight(1f),
        ) {
            CountingText(
                value = seconds,
                style = TextStyles.Question,
                color = t.colors.blueDark,
                maxLines = 1,
                startDelayMillis = statCountDelay(2),
                formatter = { formatSeconds(it) },
            )
        }
    }
}

/** 单格数据（原型 .tile）：顶部彩色标题条 + 白底大数字，2dp 同色描边。 */
@Composable
private fun StatTile(
    label: String,
    tone: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    value: @Composable () -> Unit,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.lg)
    Column(modifier.clip(shape).border(2.dp, tone, shape)) {
        Box(
            Modifier.fillMaxWidth().background(tone).padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            EText(
                text = label,
                style = TextStyles.Micro,
                color = t.colors.onBrand,
                align = TextAlign.Center,
                maxLines = 1,
            )
        }
        Row(
            Modifier.fillMaxWidth().background(t.colors.card).padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Image(
                    painter = rememberVectorPainter(icon),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    colorFilter = ColorFilter.tint(valueColor),
                )
            }
            value()
        }
    }
}

/** 连续学习（原型 .streak）：火焰图标 + 连续天数 + 最近 7 天圆点。 */
@Composable
internal fun StreakCard(streakDays: Int) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth(), padding = PaddingValues(t.spacing.lg)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .background(t.colors.flame.copy(alpha = 0.12f), RoundedCornerShape(t.radii.lg)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = rememberVectorPainter(EIcons.Flame),
                    contentDescription = null,
                    // 完成这一课通常让今天的连续天数 +1：火焰按 pop 规格跳一次。
                    // 完成页只拿得到终值，无法区分今天是否已经学过；因此进入完成页时播放一次。
                    modifier = Modifier.size(30.dp).popIn(visible = true, index = 0),
                    colorFilter = ColorFilter.tint(t.colors.flame),
                )
            }
            Column(Modifier.weight(1f)) {
                EText(
                    text = s.format("lesson.done.streak", streakDays),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                )
                EText(
                    text = s["lesson.done.streak_sub"],
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
                WeekDots(streakDays, Modifier.padding(top = 6.dp))
            }
        }
    }
}

/** 最近 7 天：点亮的圆点是 flame，最后一天（今天）额外描一圈浅橙。 */
@Composable
private fun WeekDots(streakDays: Int, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val week = streakWeek(streakDays)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        week.forEachIndexed { index, filled ->
            val today = index == week.lastIndex
            Box(
                Modifier
                    .size(16.dp)
                    .background(if (filled) t.colors.flame else t.colors.line, CircleShape)
                    .then(
                        if (today) {
                            Modifier.border(3.dp, t.colors.flame.copy(alpha = 0.3f), CircleShape)
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}

/** 错题再练入口（原型 .redo）；入口是否出现由宿主传入的 [onClick] 和错题数共同决定。 */
@Composable
internal fun RetryCard(wrongCount: Int, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth(), onClick = onClick, padding = PaddingValues(t.spacing.lg)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(46.dp)
                    .background(t.colors.badBg, RoundedCornerShape(t.radii.md)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = rememberVectorPainter(EIcons.Sync),
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    colorFilter = ColorFilter.tint(t.colors.bad),
                )
            }
            Column(Modifier.weight(1f)) {
                EText(
                    text = s.format("lesson.done.retry", wrongCount),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                )
                EText(
                    text = s["lesson.done.retry_sub"],
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
            }
            Image(
                painter = rememberVectorPainter(EIcons.ChevR),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                colorFilter = ColorFilter.tint(t.colors.muted),
            )
        }
    }
}
