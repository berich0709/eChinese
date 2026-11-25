package com.echinese.feature.practice.today

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.course.PlayIds

/**
 * P15 练习首页：整页只读 [PracticeHomeUiState]，点击只调 [Navigator]。
 *
 * 今天卡 → PlayIds.today；到期 / 错题两张卡 → PlayIds.items("due" / "wrong", 题 id)；
 * 知识库三格 → PointsRoute(级别, kind)；收藏 → PointsRoute(级别, "favorite")。
 * 0 题时入口卡置灰（不响应点击）；没有目标时整页一张引导卡（知识库要知道目标级别）。
 */
@Composable
internal fun PracticeHomeScreen(state: PracticeHomeUiState, nav: Navigator) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        when {
            !state.loaded -> Unit
            state.goalMissing -> GoalGuide(Modifier.align(Alignment.Center), nav)
            else -> PracticeHomeList(state, nav)
        }
    }
}

@Composable
private fun PracticeHomeList(state: PracticeHomeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val play: (String) -> Unit = { playId ->
        if (state.courseId.isNotEmpty()) nav.go(Route.LessonRoute(state.courseId, PlayIds.NODE, playId))
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.xs,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        item(key = "title") {
            EText(text = s["practice.home.title"], style = TextStyles.PageTitle)
        }
        item(key = "today") {
            TodayCard(
                today = state.today,
                onStart = {
                    if (!state.today.done && state.date.isNotEmpty()) play(PlayIds.today(state.date))
                },
            )
        }
        item(key = "entries") {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                EntryCard(
                    title = s["practice.home.due.title"],
                    entry = state.due,
                    numberColor = t.colors.ink,
                    onClick = { play(PlayIds.items(DUE_KEY, state.due.itemIds)) },
                    modifier = Modifier.weight(1f),
                )
                EntryCard(
                    title = s["practice.home.wrong.title"],
                    entry = state.wrong,
                    numberColor = t.colors.bad,
                    onClick = { play(PlayIds.items(WRONG_KEY, state.wrong.itemIds)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item(key = "knowledge") {
            KnowledgeCard(rows = state.knowledge) { kind ->
                nav.go(Route.PointsRoute(state.level, kind))
            }
        }
        item(key = "favorites") {
            FavoritesCard(count = state.favorites) {
                nav.go(Route.PointsRoute(state.level, FAVORITE_KIND))
            }
        }
    }
}

/** 今天卡的简版：标题（分钟数）、预计提分、各段题数、开始按钮；今天做完时显示完成态。 */
@Composable
private fun TodayCard(today: TodaySummaryUi, onStart: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val summary = remember(today, s.lang) { todaySummaryText(today, s) }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = t.colors.brand,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(
                text = if (today.done) {
                    s["practice.home.today.done"]
                } else {
                    s.format("practice.home.today.title", today.minutes)
                },
                style = TextStyles.Title,
                color = t.colors.ink,
                maxLines = 1,
            )
            if (today.done) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    EIcon(EIcons.Check, t.colors.ok, size = 18.dp)
                    EText(
                        text = s["practice.home.today.done_sub"],
                        style = TextStyles.Body,
                        color = t.colors.okDark,
                    )
                }
            } else {
                EText(text = summary, style = TextStyles.Body, color = t.colors.ink2)
                PrimaryButton(
                    text = s["practice.home.today.start"],
                    onClick = onStart,
                    modifier = Modifier.padding(top = t.spacing.xs),
                )
            }
        }
    }
}

/** 没有目标：一张引导卡去设定目标（与首页的目标引导同样的入口）。 */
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
                text = s["practice.home.no_goal.title"],
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
                style = TextStyles.H1,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            EText(
                text = s["practice.home.no_goal.sub"],
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            PrimaryButton(
                text = s["practice.home.no_goal.action"],
                onClick = goGoal,
                modifier = Modifier.padding(top = t.spacing.xl),
            )
        }
    }
}

/**
 * 今天卡的各段文案：复习 N · 新内容 M 段 · 提分练习 K。
 * 只显示有内容的段（服务端可能只安排其中一段）；全空返回空串（调用方显示完成态）。
 */
internal fun todaySummaryText(today: TodaySummaryUi, strings: Strings): String {
    val separator = strings["practice.home.separator"]
    val parts = buildList {
        if (today.reviewCount > 0) add(strings.format("practice.home.today.review", today.reviewCount))
        if (today.lessonSections > 0) add(strings.format("practice.home.today.lesson", today.lessonSections))
        if (today.drillCount > 0) add(strings.format("practice.home.today.drill", today.drillCount))
    }
    return parts.joinToString(separator)
}

/** 播放 id 里的来源说明（PlayIds.items 的 key）。 */
internal const val DUE_KEY = "due"
internal const val WRONG_KEY = "wrong"

/** 知识库里的收藏筛选（PointsRoute 的 kind）。 */
internal const val FAVORITE_KIND = "favorite"

/** 引导卡图标外圈直径。 */
private val GuideIconSize = 72.dp
