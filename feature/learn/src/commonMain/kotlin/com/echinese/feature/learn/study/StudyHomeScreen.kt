package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatDaysLeft
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.PlayIds

/** P05 首页：整页只读 [StudyHomeUiState]；点击只调 [Navigator]，仓库写入都在别的页面。 */
@Composable
internal fun StudyHomeScreen(state: StudyHomeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val goal = state.goal
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        when {
            !state.loaded -> Unit
            goal == null -> GoalGuide(Modifier.align(Alignment.Center), nav)
            state.courseMissing || state.courseId.isEmpty() -> NoCourse(goal.level, Modifier.align(Alignment.Center))
            else -> StudyHomeList(state, goal, nav)
        }
    }
}

@Composable
private fun StudyHomeList(state: StudyHomeUiState, goal: Goal, nav: Navigator) {
    val t = LocalTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.sm,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        item { GoalBar(goal, state.examDaysLeft, state.streakDays, nav) }
        item {
            ScoreCard(estimate = state.score, weekGain = state.weekGain, onClick = { nav.go(Route.ScoreRoute) })
        }
        item {
            TodayCard(today = state.today, onStart = {
                if (state.today.date.isNotEmpty()) {
                    nav.go(Route.LessonRoute(state.courseId, PlayIds.NODE, PlayIds.today(state.today.date)))
                }
            })
        }
        state.currentLesson?.let { lesson ->
            item {
                ContinueCard(lesson = lesson, onClick = {
                    nav.go(Route.CourseLessonRoute(state.courseId, lesson.lessonId))
                })
            }
        }
        state.unit?.let { unit ->
            item { UnitCard(courseId = state.courseId, unit = unit, nav = nav) }
        }
    }
}

/** 目标条：HSK 等级标签 + 考试倒计时（没日期时去设置）+ 右侧连续天数。 */
@Composable
private fun GoalBar(goal: Goal, examDaysLeft: Int?, streakDays: Int, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        Chip(text = s.format("learn.study.goal.level", goal.level), tone = ChipTone.Brand)
        if (examDaysLeft == null) {
            EText(
                text = s["learn.study.goal.set_exam_date"],
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(t.radii.sm))
                    .clickable(role = Role.Button) { nav.go(Route.GoalRoute()) }
                    .padding(vertical = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.brandInk,
                maxLines = 1,
            )
        } else {
            EText(
                text = examText(examDaysLeft, s),
                modifier = Modifier.weight(1f),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
        StreakBadge(streakDays)
    }
}

/** 连续天数：金色底 + 火焰图标（原型「🔥 6 天」）；没有连续天数时也显示 0。 */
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
            text = s.format("learn.study.goal.streak", days.coerceAtLeast(0)),
            style = TextStyles.Micro,
            color = t.colors.goldDark,
            maxLines = 1,
        )
    }
}

/** 没有目标：整页一张引导卡，去 GoalRoute(onboarding = true)。 */
@Composable
private fun GoalGuide(modifier: Modifier, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val goGoal = { nav.go(Route.GoalRoute(onboarding = true)) }
    ECard(
        modifier = modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        onClick = goGoal,
        radius = t.radii.card,
        padding = PaddingValues(t.spacing.xxl),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(GuideIconSize).clip(CircleShape).background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Target, t.colors.brand, size = GuideIconSize / 2)
            }
            EText(
                text = s["learn.study.no_goal.title"],
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
                style = TextStyles.H1,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            EText(
                text = s["learn.study.no_goal.subtitle"],
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            PrimaryButton(
                text = s["learn.study.no_goal.action"],
                onClick = goGoal,
                modifier = Modifier.padding(top = t.spacing.xl),
            )
        }
    }
}

/** 该级还没有课程：居中的一句提示，不显示假卡片。 */
@Composable
private fun NoCourse(level: Int, modifier: Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    EText(
        text = s.format("learn.study.no_course", s.format("learn.study.goal.level", level)),
        modifier = modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        style = TextStyles.H2,
        color = t.colors.muted,
        align = TextAlign.Center,
    )
}

/** 考试倒计时文案：「Ujian 111 hari lagi」；当天或已过显示「考试日期已到」。 */
internal fun examText(days: Int, strings: Strings): String =
    if (days > 0) strings.format("learn.study.goal.exam", strings.formatDaysLeft(days)) else strings["learn.study.goal.exam_today"]

private val GuideIconSize = 72.dp
