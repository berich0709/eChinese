package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatDaysLeft
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Registry
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.HomeModuleConfig
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.course.PlayIds
import com.echinese.feature.learn.home.LocalHomeModuleFeedback
import kotlinx.coroutines.flow.MutableStateFlow

/** P05 首页：整页只读 [StudyHomeUiState]；点击只调 [Navigator]，仓库写入都在别的页面。 */
@Composable
internal fun StudyHomeScreen(
    state: StudyHomeUiState,
    nav: Navigator,
    homeModules: List<HomeModule> = emptyList(),
    config: ConfigRepository? = null,
) {
    val t = LocalTokens.current
    val goal = state.goal
    val modules = remember(homeModules) { Registry(homeModules) }
    // 没有 config（预览 / 单测直接渲染）时用内置默认配置，保证 collectAsState 无条件执行。
    val fallbackConfig = remember { MutableStateFlow(AppConfig()) }
    val appConfig by (config?.config ?: fallbackConfig).collectAsState()
    var toast by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(
            LocalHomeModuleFeedback provides { message -> toast = message },
        ) {
            Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
                when {
                    !state.loaded -> Unit
                    goal == null -> GoalGuide(Modifier.align(Alignment.Center), nav)
                    state.courseMissing || state.courseId.isEmpty() -> NoCourse(goal.level, Modifier.align(Alignment.Center))
                    else -> StudyHomeList(state, goal, nav, modules, appConfig.homeModules)
                }
            }
        }
        Toast(message = toast.orEmpty(), visible = toast != null, onDismiss = { toast = null })
    }
}

@Composable
private fun StudyHomeList(
    state: StudyHomeUiState,
    goal: Goal,
    nav: Navigator,
    modules: Registry<HomeModule>,
    moduleConfigs: List<HomeModuleConfig>,
) {
    val t = LocalTokens.current
    val pageModules = moduleConfigs.mapNotNull { cfg -> modules[cfg.type]?.let { it to cfg } }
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
        // 老用户（目标里还没有学习目的）的一次性提示：点进同一个问卷；选过目的后整条不再出现。
        if (goal.purposes.isEmpty()) {
            item(key = "purpose-prompt") { PurposePrompt(nav) }
        }
        item(key = "header") { StudyHomeHeader(goal, state, nav) }
        state.currentLesson?.let { lesson ->
            item {
                ContinueCard(lesson = lesson, onClick = {
                    nav.go(Route.CourseLessonRoute(state.courseId, lesson.lessonId))
                })
            }
        }
        item {
            TodayCard(today = state.today, onStart = {
                if (state.today.date.isNotEmpty()) {
                    nav.go(Route.LessonRoute(state.courseId, PlayIds.NODE, PlayIds.today(state.today.date)))
                }
            })
        }
        state.unit?.let { unit ->
            item { UnitCard(courseId = state.courseId, unit = unit, nav = nav) }
        }
        // 首页模块按 AppConfig.homeModules 的顺序排在列表末尾；配置里没注册的类型已在 pageModules 里丢掉。
        if (pageModules.isNotEmpty()) {
            item(key = "home-modules") {
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
                    pageModules.forEach { (module, cfg) -> module.Content(cfg.config, nav) }
                }
            }
        }
    }
}

/** 老用户的一次性目的提示：点整条打开 GoalRoute（目的步骤），选过目的后由调用方隐藏。 */
@Composable
private fun PurposePrompt(nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = { nav.go(Route.GoalRoute()) },
        raised = true,
        borderColor = t.colors.gold,
        background = t.colors.goldSoft,
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            EIcon(EIcons.Target, t.colors.goldDark, size = 20.dp)
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = s["learn.study.purpose.prompt"],
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 2,
                )
                EText(
                    text = s["learn.study.purpose.action"],
                    style = TextStyles.Micro,
                    color = t.colors.brandInk,
                    maxLines = 1,
                )
            }
            EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
        }
    }
}

/**
 * 顶部「HSK 3 · 第 2 单元 · 吃饭 ⇄」头（同 Chinesia）：级别 + 当前单元 + 切换课程、
 * 连续天数，下面是考试倒计时与分数小入口。⇄ 进课程目录（P06），分数入口进考试 Tab 的分数页。
 */
@Composable
private fun StudyHomeHeader(goal: Goal, state: StudyHomeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            Chip(text = s.format("learn.study.goal.level", goal.level), tone = ChipTone.Brand)
            val unit = state.unit
            if (unit != null) {
                EText(
                    text = s.format("learn.study.unit.title", unit.unitOrder, unit.title[s.lang]),
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            IconButton(
                icon = EIcons.Sync,
                contentDescription = s["learn.study.header.switch"],
                onClick = { nav.go(Route.CourseRoute(state.courseId)) },
            )
            StreakBadge(state.streakDays)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ExamCountdown(state.examDaysLeft, nav, Modifier.weight(1f))
            ScoreEntry(estimate = state.score, onClick = { nav.go(Route.ScoreRoute) })
        }
    }
}

/** 考试倒计时；没设日期时是一行可点文字，去目标页设置。 */
@Composable
private fun ExamCountdown(examDaysLeft: Int?, nav: Navigator, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    if (examDaysLeft == null) {
        EText(
            text = s["learn.study.goal.set_exam_date"],
            modifier = modifier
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
            modifier = modifier,
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 1,
        )
    }
}

/** 分数小入口「预计 145 分 ›」：学习首页只留这一处分数，点开去考试 Tab 的分数页。 */
@Composable
private fun ScoreEntry(estimate: ScoreEstimate?, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val text = if (estimate == null) {
        s["learn.study.score.entry_empty"]
    } else {
        s.format("learn.study.score.entry", formatScore(estimate.total))
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(t.radii.sm))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = t.spacing.xs, horizontal = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(text = text, style = TextStyles.Small, color = t.colors.brandInk, maxLines = 1)
        EIcon(EIcons.ChevR, t.colors.muted, size = 14.dp)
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
