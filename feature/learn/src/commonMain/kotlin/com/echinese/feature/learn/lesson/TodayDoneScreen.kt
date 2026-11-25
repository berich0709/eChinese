package com.echinese.feature.learn.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.done.LearnedPoint

/**
 * 今天完成页（P17）：今天用了多少分钟、学会几个考点、预计分数 a → b（估算）。
 *
 * 只在课时页遇到 [com.echinese.core.model.course.PlayIds.Target.Today] 时显示（[LessonEntry] 判断），
 * 数据复用 V-12 的完成页参数：预计分数前后（scoreFrom / scoreTo）与学会的考点（learnedPoints）。
 * 普通课时的完成页仍是 engine:lesson 的 LessonDoneScreen（标题与按钮不同，这里不做参数化覆盖）。
 */
@Composable
internal fun TodayDoneScreen(
    minutes: Int,
    streakDays: Int,
    learnedPoints: List<LearnedPoint>,
    scoreFrom: Int?,
    scoreTo: Int?,
    onContinue: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = t.spacing.page, end = t.spacing.page, bottom = t.spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            item { DoneHeader(minutes = minutes, learnedCount = learnedPoints.size, streakDays = streakDays) }
            if (scoreFrom != null && scoreTo != null) {
                item { TodayScoreCard(scoreFrom = scoreFrom, scoreTo = scoreTo) }
            }
            if (learnedPoints.isNotEmpty()) {
                item { TodayPointsCard(learnedPoints) }
            }
            item { Spacer(Modifier.height(t.spacing.lg)) }
        }
        PrimaryButton(
            text = s["learn.lesson.today_done.continue"],
            onClick = onContinue,
            modifier = Modifier.padding(horizontal = t.spacing.page, vertical = t.spacing.md),
        )
    }
}

/** 顶部：火焰、标题、今天 m 分钟 · 学会 k 个考点、连续天数。 */
@Composable
private fun DoneHeader(minutes: Int, learnedCount: Int, streakDays: Int) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier.fillMaxWidth().padding(top = t.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(HeaderIconSize).background(t.colors.goldSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(EIcons.Flame, t.colors.flame, size = HeaderIconSize / 2)
        }
        EText(
            text = s["learn.lesson.today_done.title"],
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
            style = TextStyles.H1,
            color = t.colors.ink,
            align = TextAlign.Center,
        )
        EText(
            text = s.format("learn.lesson.today_done.summary", minutes.coerceAtLeast(0), learnedCount.coerceAtLeast(0)),
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
        if (streakDays > 0) {
            Chip(
                text = s.format("learn.lesson.today_done.streak", streakDays),
                modifier = Modifier.padding(top = t.spacing.sm),
                tone = ChipTone.Prem,
                icon = EIcons.Flame,
            )
        }
    }
}

/** 预计分数 a → b（估算）；只有前后两端都有时才显示。 */
@Composable
private fun TodayScoreCard(scoreFrom: Int, scoreTo: Int) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val gain = scoreTo - scoreFrom
    ECard(
        modifier = Modifier.fillMaxWidth(),
        background = t.colors.brand,
        borderColor = t.colors.brand,
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column {
            EText(
                text = s["learn.lesson.today_done.score_label"],
                style = TextStyles.Micro,
                color = t.colors.onBrand.copy(alpha = 0.8f),
                maxLines = 1,
            )
            Row(
                Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                EText(
                    text = s.format("learn.lesson.today_done.score", scoreFrom, scoreTo),
                    style = TextStyles.PageTitle,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                if (gain > 0) {
                    Chip(
                        text = s.format("learn.lesson.today_done.score_gain", gain),
                        tone = ChipTone.Prem,
                    )
                }
            }
        }
    }
}

/** 学会的考点：内容标签，最多两行自然换行。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayPointsCard(points: List<LearnedPoint>) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column {
            EText(
                text = s["learn.lesson.today_done.points"],
                style = TextStyles.H2,
                color = t.colors.ink,
                maxLines = 1,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                points.forEach { point ->
                    Chip(text = point.label(s.lang), tone = ChipTone.Brand)
                }
            }
        }
    }
}

/**
 * 今天用了几分钟（向上取整）：完成页统计用。时间异常（结束早于开始）按 0 处理。
 */
internal fun elapsedMinutes(state: LessonState): Int {
    val ms = (state.finishedAtMs - state.startedAtMs).coerceAtLeast(0L)
    if (ms <= 0L) return 0
    return ((ms + MINUTE_MS - 1) / MINUTE_MS).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

private const val MINUTE_MS = 60_000L
private val HeaderIconSize = 96.dp
