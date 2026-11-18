package com.echinese.engine.lesson.ui.done

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.popIn
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.lesson.LessonState

/**
 * 课时完成页（原型 #s-l-done）：奖杯、星级、XP / 正确率 / 用时、连续天数、错题再练入口。
 * 纯界面：连续天数、游客状态、错题再练回调都由宿主传入，本页不读仓库。
 * [motion] 决定星星是否播放弹出动画；Off 时直接显示终态。
 */
@Composable
fun LessonDoneScreen(
    state: LessonState,
    streakDays: Int,
    isGuest: Boolean,
    motion: MotionLevel,
    onRetryWrong: (() -> Unit)?,
    onContinue: () -> Unit,
    onSignUp: () -> Unit,
    /** 课时副标题（原型「在饭馆 · 点菜」），由宿主按单元与课时标题拼好传入。 */
    subtitle: String? = null,
) {
    val t = LocalTokens.current
    // 页面拿到的档位优先于外层主题：Off 时星星不播放动画，直接显示。
    CompositionLocalProvider(LocalMotion provides motion) {
        Column(
            Modifier
                .fillMaxSize()
                .background(t.colors.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page),
            ) {
                DoneHero(stars = state.stars, subtitle = subtitle)
                StatsRow(state)
                Spacer(Modifier.height(t.spacing.lg))
                StreakCard(streakDays)
                val wrongCount = state.wrongStepIds.distinct().size
                if (onRetryWrong != null && wrongCount > 0) {
                    Spacer(Modifier.height(t.spacing.md))
                    RetryCard(wrongCount, onRetryWrong)
                }
                Spacer(Modifier.height(t.spacing.xxl))
            }
            DoneBottom(isGuest, onContinue, onSignUp)
        }
    }
}

/** 奖杯 + 星级 + 标题；原型里奖杯外还有一圈浅金色光晕和 7dp 的底部厚度。 */
@Composable
private fun DoneHero(stars: Int, subtitle: String?) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier.fillMaxWidth().padding(top = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(158.dp).background(t.colors.goldSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(130.dp)
                    .drawBehind {
                        drawCircle(
                            color = t.colors.goldDark,
                            radius = size.minDimension / 2f,
                            center = Offset(center.x, center.y + 7.dp.toPx()),
                        )
                    }
                    .background(t.colors.gold, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = rememberVectorPainter(EIcons.Trophy),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    colorFilter = ColorFilter.tint(t.colors.onBrand),
                )
            }
        }
        Row(
            Modifier.padding(top = 30.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                Image(
                    painter = rememberVectorPainter(EIcons.Star),
                    contentDescription = null,
                    modifier = Modifier
                        .size(42.dp)
                        .popIn(visible = true, index = index),
                    colorFilter = ColorFilter.tint(if (index < stars) t.colors.gold else t.colors.line),
                )
            }
        }
        Spacer(Modifier.height(t.spacing.sm))
        EText(
            text = s["lesson.done.title"],
            style = TextStyles.H1,
            color = t.colors.ink,
            align = TextAlign.Center,
        )
        if (subtitle != null) EText(subtitle, style = TextStyles.Body, color = t.colors.muted, align = TextAlign.Center)
    }
}

/** 三格数据：总 XP、正确率、用时；没作答时（正确率未知）只显示两格。 */
@Composable
private fun StatsRow(state: LessonState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val accuracy = accuracyPercent(state.correct, state.answered)
    Row(
        Modifier.fillMaxWidth().padding(top = t.spacing.xxl),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        StatTile(
            label = s["lesson.done.xp"],
            value = state.xp.toString(),
            tone = t.colors.gold,
            valueColor = t.colors.goldDark,
            modifier = Modifier.weight(1f),
            icon = EIcons.Bolt,
        )
        if (accuracy != null) {
            StatTile(
                label = s["lesson.done.accuracy"],
                value = s.format("lesson.done.accuracy_value", accuracy),
                tone = t.colors.ok,
                valueColor = t.colors.okDark,
                modifier = Modifier.weight(1f),
            )
        }
        StatTile(
            label = s["lesson.done.time"],
            value = formatDuration(state.finishedAtMs - state.startedAtMs),
            tone = t.colors.blue,
            valueColor = t.colors.blueDark,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 单格数据（原型 .tile）：顶部彩色标题条 + 白底大数字，2dp 同色描边。 */
@Composable
private fun StatTile(
    label: String,
    value: String,
    tone: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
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
            EText(value, style = TextStyles.Question, color = valueColor, maxLines = 1)
        }
    }
}

/** 连续学习（原型 .streak）：火焰图标 + 连续天数 + 最近 7 天圆点。 */
@Composable
private fun StreakCard(streakDays: Int) {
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
                    modifier = Modifier.size(30.dp),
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
private fun RetryCard(wrongCount: Int, onClick: () -> Unit) {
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

/** 底部：继续 + 游客的注册引导。 */
@Composable
private fun DoneBottom(isGuest: Boolean, onContinue: () -> Unit, onSignUp: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.md)
            .padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PrimaryButton(s["ds.continue"], onClick = onContinue)
        if (isGuest) {
            GhostButton(s["lesson.done.signup"], onClick = onSignUp)
        }
    }
}
