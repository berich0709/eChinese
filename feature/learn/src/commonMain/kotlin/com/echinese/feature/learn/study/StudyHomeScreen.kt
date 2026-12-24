package com.echinese.feature.learn.study

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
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
import com.echinese.feature.learn.home.LocalHomeModuleFeedback
import com.echinese.feature.learn.lesson.CourseLoadingReveal
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 学习 Tab 首页（XLG-CS-6）：顶部课程名 + 连续天数、学习目的标签、该目的下的课程横向路线、
 * 按单元分段的之字形课路线 + 当前课气泡；整门课学完时顶部换成总结卡。底部保留 homeModules（问老师）。
 * 整页只读 [StudyHomeUiState]，点击只调 [Navigator] 或 [onSelectCourse]，仓库写入都在别的页面 / 模型。
 */
@Composable
internal fun StudyHomeScreen(
    state: StudyHomeUiState,
    nav: Navigator,
    homeModules: List<HomeModule> = emptyList(),
    config: ConfigRepository? = null,
    onRetry: () -> Unit = {},
    onSelectCourse: (String) -> Unit = {},
    v6Extras: HomeV6Extras = HomeV6Extras(),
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
                // ⑥ 背景：很淡的水墨山，单个 ImageVector，按皮肤主色着色，透明度 0.08（≤ 0.1），不加动画。
                InkMountainBackground(Modifier.fillMaxWidth().align(Alignment.BottomCenter))
                // 数据没回来时先画本地框架；超过 400ms 才在骨架中央叠加写字（PF-1 / PF-3 ⑤）。
                CourseLoadingReveal(
                    loaded = state.loaded,
                    skeleton = { StudyHomeSkeleton() },
                ) {
                    when {
                        goal == null -> GoalGuide(Modifier.align(Alignment.Center), nav)
                        state.loadFailed -> CourseLoadFailed(Modifier.align(Alignment.Center), onRetry)
                        else -> StudyHomeContent(state, goal, nav, modules, appConfig.homeModules, onSelectCourse, v6Extras)
                    }
                }
            }
        }
        Toast(message = toast.orEmpty(), visible = toast != null, onDismiss = { toast = null })
    }
}

/** 水墨山背景：透明度固定 0.08（规范 ≤ 0.1），颜色随皮肤主色；不循环、不动画。 */
@Composable
private fun InkMountainBackground(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Image(
        painter = rememberVectorPainter(EIcons.InkMountain),
        contentDescription = null,
        modifier = modifier.aspectRatio(InkMountainAspect),
        colorFilter = ColorFilter.tint(t.colors.brand.copy(alpha = InkMountainAlpha)),
    )
}

@Composable
private fun StudyHomeContent(
    state: StudyHomeUiState,
    goal: Goal,
    nav: Navigator,
    modules: Registry<HomeModule>,
    moduleConfigs: List<HomeModuleConfig>,
    onSelectCourse: (String) -> Unit,
    v6Extras: HomeV6Extras,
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
        item(key = "v6-topbar") { HomeV6TopBar(state, v6Extras, nav) }
        item(key = "v6-hero") { HomeV6HeroSection(state, v6Extras, nav) }
        item(key = "v6-micro") { MicroReviewBannerCard(v6Extras.dueReviewCount, nav) }
        item(key = "path-header") { PathSectionHeader(state, nav) }
        if (state.purposeFallback) {
            item(key = "purpose-fallback") { PurposeFallbackHint(state.primaryPurpose, nav) }
        }
        if (state.route.isNotEmpty()) {
            item(key = "course-route") { CourseRouteRow(state.route, onSelectCourse) }
        }
        when {
            state.courseMissing || state.courseId.isEmpty() ->
                item(key = "no-course") { NoCourse(goal.level, Modifier.fillMaxWidth().padding(vertical = t.spacing.xxl)) }
            state.complete != null -> {
                item(key = "complete") {
                    CourseCompleteCard(state.complete, state.courseTitle, state.courseId, nav, onSelectCourse)
                }
                routeUnits(state, nav)
            }
            else -> routeUnits(state, nav)
        }
        if (v6Extras.vocabItems.isNotEmpty()) {
            item(key = "v6-vocab") {
                VocabQuickListenSection(
                    items = v6Extras.vocabItems,
                    workMode = state.primaryPurpose == com.echinese.core.model.study.Purpose.WORK,
                    nav = nav,
                )
            }
        }
        item(key = "v6-support") { HomeV6SupportDeck(state, v6Extras, nav) }
        // homeModules（问老师等）按 AppConfig.homeModules 的顺序排在最后；未注册的类型已丢掉。
        if (pageModules.isNotEmpty()) {
            item(key = "home-modules") {
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
                    pageModules.forEach { (module, cfg) -> module.Content(cfg.config, nav) }
                }
            }
        }
    }
}

/** 按单元画横幅（没有单元 / 合成单元不画）和之字形课路线；当前课的气泡紧跟在它的圆钮下面。 */
private fun LazyListScope.routeUnits(state: StudyHomeUiState, nav: Navigator) {
    val bubble = state.bubble
    state.units.forEach { unit ->
        if (unit.showBanner) {
            item(key = "banner-${unit.unitId}") { UnitBanner(unit, state.courseId, nav) }
        }
        unit.lessons.forEach { node ->
            item(key = "node-${node.lessonId}") {
                LessonRouteNode(node = node, onClick = {
                    nav.go(Route.CourseLessonRoute(state.courseId, node.lessonId))
                })
            }
            if (bubble != null && bubble.lessonId == node.lessonId) {
                item(key = "bubble-${node.lessonId}") {
                    LessonBubbleCard(bubble, state.courseId, nav)
                }
            }
        }
    }
}

/** 学习路径区段头：左侧「学习路径」+ 当前学习目的胶囊，右侧直达选课广场。 */
@Composable
private fun PathSectionHeader(state: StudyHomeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val pillShape = RoundedCornerShape(t.radii.pill)
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EText(
            text = s["learn.v6.path.title"],
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
        Box(
            Modifier
                .clip(pillShape)
                .background(t.colors.brandSoft, pillShape)
                .clickable(role = Role.Button) { nav.go(Route.PurposeRoute) }
                .padding(horizontal = 9.dp, vertical = 3.dp),
        ) {
            EText(
                text = purposeLabel(state.primaryPurpose, s),
                style = TextStyles.Micro,
                color = t.colors.brandInk,
                maxLines = 1,
            )
        }
        Box(Modifier.weight(1f))
        EText(
            text = s["learn.v6.path.catalog"],
            style = TextStyles.Micro,
            color = t.colors.brandInk,
            modifier = Modifier
                .clip(pillShape)
                .clickable(role = Role.Button) { nav.go(Route.CoursesSquareRoute) }
                .padding(horizontal = 6.dp, vertical = 4.dp),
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

/** 取课失败（配了服务器、没网且没缓存）：一句提示 + 重试按钮，不显示假课程表。 */
@Composable
private fun CourseLoadFailed(modifier: Modifier, onRetry: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EText(
            text = s["learn.study.load_failed"],
            modifier = Modifier.fillMaxWidth(),
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
        PrimaryButton(
            text = s["learn.study.retry"],
            onClick = onRetry,
            modifier = Modifier.padding(top = t.spacing.lg),
        )
    }
}

/** 该级还没有课程：居中的一句提示，不显示假卡片。 */
@Composable
private fun NoCourse(level: Int, modifier: Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    EText(
        text = s.format("learn.study.no_course", s.format("learn.study.goal.level", level)),
        modifier = modifier.padding(horizontal = t.spacing.page),
        style = TextStyles.H2,
        color = t.colors.muted,
        align = TextAlign.Center,
    )
}

private val GuideIconSize = 72.dp
private const val InkMountainAspect = 312f / 520f
private const val InkMountainAlpha = 0.08f
