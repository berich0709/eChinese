package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.CoverHeroCard
import com.echinese.core.designsystem.components.basic.CoverHeroTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Purpose

/**
 * Figma v6 首页顶栏（M-B1 / M-B1b / M-B2 / M-B3）：
 * 左侧问候 + 场景副标题；右侧 🔔 通知铃铛 + ID/中 语种胶囊（游客带登录胶囊）。
 */
@Composable
internal fun HomeV6TopBar(
    state: StudyHomeUiState,
    extras: HomeV6Extras,
    nav: Navigator,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val level = state.goal?.level ?: 1
    val greeting = if (extras.guest || extras.displayName.isBlank()) {
        s["learn.v6.greeting.guest"]
    } else {
        s.format("learn.v6.greeting.user", extras.displayName)
    }
    val subtitle = when {
        state.goal == null -> s["learn.v6.subtitle.guest"]
        state.primaryPurpose == Purpose.WORK -> s["learn.v6.subtitle.work"]
        state.primaryPurpose == Purpose.EXAM -> s.format("learn.v6.subtitle.exam", level)
        else -> s.format("learn.v6.subtitle.daily", level, state.streakDays.coerceAtLeast(0))
    }

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .clickable(role = Role.Button) { nav.go(Route.PurposeRoute) },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            EText(greeting, style = TextStyles.H2, color = t.colors.ink, maxLines = 1)
            EText(subtitle, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
        }
        IconButton(
            icon = EIcons.Bell,
            contentDescription = s["learn.v6.notif"],
            onClick = { nav.go(Route.NotificationsRoute) },
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(t.radii.pill))
                .border(1.dp, t.colors.line, RoundedCornerShape(t.radii.pill))
                .background(t.colors.card)
                .clickable(role = Role.Button) { nav.go(Route.SettingsRoute) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            EText(s["learn.v6.lang_pill"], style = TextStyles.Micro, color = t.colors.ink, maxLines = 1)
        }
        if (extras.guest) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(t.radii.pill))
                    .background(t.colors.brand)
                    .clickable(role = Role.Button) { nav.go(Route.LoginRoute("save_progress")) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                EText(s["learn.v6.login"], style = TextStyles.Micro, color = t.colors.onBrand, maxLines = 1)
            }
        }
    }
}

/**
 * Figma v6 四视角方案 1 封面 Hero（M-B1 日常 / M-B1b 职场 / M-B2 备考冲刺 / M-B3 游客冷启动）。
 */
@Composable
internal fun HomeV6HeroSection(
    state: StudyHomeUiState,
    extras: HomeV6Extras,
    nav: Navigator,
) {
    val s = LocalStrings.current
    val t = LocalTokens.current
    val goal = state.goal
    val allLessons = state.units.flatMap { it.lessons }
    val doneCount = allLessons.count { it.state == LessonRouteState.Done }
    val totalCount = allLessons.size.coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val draftId = extras.activePaperDraftId
        if (draftId != null) {
            ECard(
                onClick = { nav.go(Route.PaperRoute(draftId, "exam")) },
                background = t.colors.goldSoft,
                borderColor = t.colors.gold,
                padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EText(
                        text = s["learn.v6.exam_draft.banner"],
                        modifier = Modifier.weight(1f),
                        style = TextStyles.Small,
                        color = t.colors.goldDark,
                        maxLines = 1,
                    )
                    EText(
                        text = s["learn.v6.exam_draft.resume"],
                        style = TextStyles.Label,
                        color = t.colors.goldDark,
                        maxLines = 1,
                    )
                }
            }
        }

        val currentLessonId = state.currentLessonId
        val openCurrent: () -> Unit = {
            when {
                state.courseId.isNotBlank() && currentLessonId != null ->
                    nav.go(Route.CourseLessonRoute(state.courseId, currentLessonId))
                state.courseId.isNotBlank() -> nav.go(Route.CourseRoute(state.courseId))
                else -> nav.go(Route.CoursesSquareRoute)
            }
        }

        when {
            goal == null -> CoverHeroCard(
                badge = s["learn.v6.hero.guest_badge"],
                title = s["learn.v6.hero.guest_title"],
                subtitle = s["learn.v6.hero.guest_sub"],
                actionLabel = s["learn.v6.hero.guest_cta"],
                onAction = { nav.go(Route.QuickCheckRoute()) },
                tone = CoverHeroTone.Teal,
            )

            state.primaryPurpose == Purpose.EXAM -> CoverHeroCard(
                badge = s["learn.v6.hero.exam_badge"],
                badgeAccent = s.format("learn.study.goal.level", goal.level),
                title = extras.recommendedPaperTitle[s.lang].ifBlank {
                    s.format("learn.v6.hero.exam_title", goal.level)
                },
                subtitle = s["learn.v6.hero.exam_sub"],
                actionLabel = s["learn.v6.hero.start_exam"],
                onAction = {
                    val pid = extras.recommendedPaperId
                    if (pid != null) nav.go(Route.ExamPrepRoute(pid, "exam")) else nav.go(Route.BookRoute("papers"))
                },
                tone = CoverHeroTone.Exam,
                trailingLabel = s["learn.v6.hero.all_exams"],
                onTrailingClick = { nav.go(Route.BookRoute("papers")) },
            )

            state.primaryPurpose == Purpose.WORK -> CoverHeroCard(
                badge = s["learn.v6.hero.work_badge"],
                title = state.bubble?.title?.get(s.lang)?.ifBlank { state.courseTitle[s.lang] }
                    ?: state.courseTitle[s.lang].ifBlank { s.format("learn.study.goal.level", goal.level) },
                subtitle = s.format("learn.v6.hero.progress", doneCount, totalCount),
                actionLabel = s["learn.v6.hero.start"],
                onAction = openCurrent,
                tone = CoverHeroTone.Warm,
                trailingLabel = s["learn.v6.hero.switch_scene"],
                onTrailingClick = { nav.go(Route.PurposeRoute) },
            )

            else -> CoverHeroCard(
                badge = state.courseTitle[s.lang].ifBlank { s.format("learn.study.goal.level", goal.level) },
                badgeAccent = s["learn.v6.hero.pinned"],
                title = state.bubble?.let {
                    s.format("learn.study.today.lesson", it.order, it.title[s.lang])
                } ?: state.courseTitle[s.lang].ifBlank { s.format("learn.study.goal.level", goal.level) },
                subtitle = s.format("learn.v6.hero.progress", doneCount, totalCount),
                actionLabel = s["learn.v6.hero.continue"],
                onAction = openCurrent,
                tone = CoverHeroTone.Brand,
                trailingLabel = s["learn.v6.hero.switch_course"],
                onTrailingClick = { nav.go(Route.CoursesSquareRoute) },
                footer = if (allLessons.isNotEmpty()) {
                    { HeroLessonStepDots(allLessons.take(7)) }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun HeroLessonStepDots(lessons: List<LessonNodeUi>) {
    val c = LocalTokens.current.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        lessons.forEach { node ->
            val bg = when (node.state) {
                LessonRouteState.Done -> c.ok
                LessonRouteState.Current -> c.gold
                LessonRouteState.Todo -> c.onBrand.copy(alpha = 0.22f)
            }
            val fg = if (node.state == LessonRouteState.Current) c.exam else c.onBrand
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                EText(node.order.toString(), style = TextStyles.Micro, color = fg, maxLines = 1)
            }
        }
    }
}
