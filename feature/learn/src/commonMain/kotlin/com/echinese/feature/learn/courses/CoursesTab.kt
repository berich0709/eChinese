package com.echinese.feature.learn.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.designsystem.components.basic.SkeletonBlock
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.feature.learn.paths.LearningPathsRail
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.icons.LocalCourseSearchTrigger
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * Web Learner 课程广场 Tab（`type = "courses"`，接入真实目录动态发现与 CMS 频道 / Hero）。
 */
class CoursesTab(
    private val repos: Repositories,
) : TabEntry {
    override val type: String = "courses"
    override val labelKey: String = "nav.courses"

    private val model = LearnerCoursesModel(repos)

    @Composable
    override fun Icon(selected: Boolean) {
        val c = LocalTokens.current.colors
        EIcon(LearnerIcons.BookOpen, if (selected) c.brand else c.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val state by model.state.collectAsState(initial = model.last)
        CoursesCatalogScreen(
            state = state,
            nav = nav,
            onRetry = model::retry,
        )
    }
}

@Composable
internal fun CoursesCatalogScreen(
    state: CoursesCatalogUiState,
    nav: Navigator,
    onRetry: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    var query by rememberSaveable { mutableStateOf("") }
    var selectedChannel by rememberSaveable { mutableStateOf("all") }
    val focusRequester = remember { FocusRequester() }
    val searchTrigger = LocalCourseSearchTrigger.current
    var handledTrigger by rememberSaveable { mutableStateOf(searchTrigger) }

    LaunchedEffect(searchTrigger) {
        if (searchTrigger > handledTrigger) {
            handledTrigger = searchTrigger
            runCatching { focusRequester.requestFocus() }
        }
    }

    val effectiveChannel = remember(state.channels, selectedChannel) {
        if (state.channels.any { it.slug == selectedChannel }) {
            selectedChannel
        } else {
            state.channels.firstOrNull()?.slug ?: "all"
        }
    }

    val trimmedQuery = query.trim()
    val displayedCourses = remember(state, trimmedQuery, effectiveChannel, explainLang) {
        if (trimmedQuery.isNotEmpty()) {
            val needle = trimmedQuery.lowercase()
            state.allCourses.filter { course ->
                course.title[explainLang].lowercase().contains(needle) ||
                    course.title[s.lang].lowercase().contains(needle) ||
                    state.richById[course.id]?.summary?.get(explainLang)?.lowercase()?.contains(needle) == true ||
                    state.richById[course.id]?.tags?.any { it.lowercase().contains(needle) } == true ||
                    course.id.lowercase().contains(needle) ||
                    course.track.lowercase().contains(needle) ||
                    "hsk ${course.level}".contains(needle)
            }
        } else {
            state.channels.firstOrNull { it.slug == effectiveChannel }?.courses
                ?: state.channels.firstOrNull()?.courses
                ?: state.allCourses
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "search_bar") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CoursesSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    onClear = { query = "" },
                    focusRequester = focusRequester,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    LearnerPillCta(
                        text = str("learner.courses.open_dict_search"),
                        style = LearnerPillStyle.Soft,
                        onClick = { nav.go(Route.GlobalSearchRoute(query)) },
                    )
                }
            }
        }

        if (!state.loaded) {
            item(key = "loading") {
                LearnerSurfaceCard {
                    SkeletonBlock(Modifier.fillMaxWidth(0.45f).height(20.dp))
                    SkeletonBlock(Modifier.fillMaxWidth(0.9f).height(16.dp))
                    SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(16.dp))
                }
            }
            return@LazyColumn
        }

        if (state.loadFailed) {
            item(key = "error") {
                LearnerSurfaceCard {
                    EText(text = str("learner.courses.error_title"), style = TextStyles.H2, color = c.ink)
                    EText(text = str("learner.courses.error_message"), style = TextStyles.Small, color = c.ink2)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LearnerPillCta(text = str("learner.courses.retry"), onClick = onRetry)
                        LearnerPillCta(
                            text = str("learner.courses.open_demo"),
                            style = LearnerPillStyle.Outline,
                            onClick = { nav.go(Route.DemoLessonRoute) },
                        )
                    }
                }
            }
            return@LazyColumn
        }

        if (state.cmsHero != null && trimmedQuery.isEmpty()) {
            val hero = state.cmsHero
            item(key = "cms_hero:${hero.id}") {
                CmsCoursesHeroCard(
                    hero = hero,
                    fallbackCourseId = state.allCourses.firstOrNull()?.id,
                    channels = state.channels,
                    nav = nav,
                    onSelectChannel = { slug -> selectedChannel = slug },
                )
            }
        }

        if (state.learningPaths.isNotEmpty() && trimmedQuery.isEmpty()) {
            item(key = "paths_rail") {
                LearningPathsRail(
                    paths = state.learningPaths,
                    activePathSlug = state.activePathSlug,
                    nav = nav,
                )
            }
        }

        if (state.activeCourses.isNotEmpty() && trimmedQuery.isEmpty()) {
            item(key = "active_head") {
                LearnerSectionHead(
                    title = s.format("learner.courses.my_active_title", state.activeCourses.size),
                )
            }
            itemsIndexed(state.activeCourses, key = { _, it -> "active:${it.course.id}" }) { idx, item ->
                ActiveCourseCard(
                    item = item,
                    index = idx,
                    onContinue = {
                        val target = item.targetLessonId
                        if (!target.isNullOrBlank()) {
                            nav.go(Route.LessonRoute(item.course.id, PlayIds.NODE, PlayIds.lesson(target)))
                        } else {
                            nav.go(Route.CourseRoute(item.course.id))
                        }
                    },
                    onOpenCourse = { nav.go(Route.CourseRoute(item.course.id)) },
                )
            }
        }

        item(key = "discover_head") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LearnerSectionHead(
                    title = if (trimmedQuery.isNotEmpty()) {
                        s.format("learner.courses.search_result", trimmedQuery, displayedCourses.size)
                    } else {
                        str("learner.courses.discover_title")
                    },
                    trailing = if (trimmedQuery.isNotEmpty()) {
                        {
                            LearnerPillCta(
                                text = str("learner.courses.clear_filter"),
                                style = LearnerPillStyle.Outline,
                                onClick = { query = "" },
                            )
                        }
                    } else {
                        null
                    },
                )
                if (trimmedQuery.isEmpty() && state.channels.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.channels.forEach { ch ->
                            LearnerFilterPill(
                                text = ch.customLabel?.takeIf { it.isNotBlank() } ?: str(ch.labelKey),
                                active = ch.slug == effectiveChannel,
                                onClick = { selectedChannel = ch.slug },
                            )
                        }
                    }
                }
            }
        }

        if (state.allCourses.isEmpty()) {
            item(key = "empty_all") {
                LearnerSurfaceCard {
                    EText(text = str("learner.courses.empty_title"), style = TextStyles.H2, color = c.ink)
                    EText(text = str("learner.courses.empty_message"), style = TextStyles.Small, color = c.muted)
                }
            }
        } else if (displayedCourses.isEmpty()) {
            item(key = "empty_filter") {
                LearnerSurfaceCard {
                    EText(
                        text = if (trimmedQuery.isNotEmpty()) {
                            s.format("learner.courses.search_empty", trimmedQuery)
                        } else {
                            str("learner.courses.channel_empty")
                        },
                        style = TextStyles.Small,
                        color = c.muted,
                    )
                    LearnerPillCta(
                        text = str("learner.courses.clear_filter"),
                        style = LearnerPillStyle.Soft,
                        onClick = {
                            query = ""
                            selectedChannel = state.channels.firstOrNull()?.slug ?: "all"
                        },
                    )
                }
            }
        } else {
            val showLead = state.cmsHero == null || trimmedQuery.isNotEmpty()
            val leadCourse = if (showLead) displayedCourses.first() else null
            if (leadCourse != null) {
                item(key = "discover_lead:${leadCourse.id}") {
                    DiscoverCourseCard(
                        course = leadCourse,
                        tone = coverToneForIndex(0),
                        inProgress = leadCourse.id in state.activeCourseIds,
                        onOpen = { nav.go(Route.CourseRoute(leadCourse.id)) },
                        rich = state.richById[leadCourse.id],
                    )
                }
            }
            val gridCourses = if (showLead) displayedCourses.drop(1) else displayedCourses
            if (gridCourses.isNotEmpty()) {
                itemsIndexed(gridCourses.chunked(2), key = { idx, _ -> "discover_row:$idx" }) { _, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { course ->
                            CompactDiscoverGridCard(
                                course = course,
                                inProgress = course.id in state.activeCourseIds,
                                onOpen = { nav.go(Route.CourseRoute(course.id)) },
                                modifier = Modifier.weight(1f),
                                rich = state.richById[course.id],
                            )
                        }
                        if (pair.size == 1) {
                            Box(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item(key = "demo_strip") {
            DemoCourseStrip(onOpenDemo = { nav.go(Route.DemoLessonRoute) })
        }

        item(key = "bottom_space") {
            Spacer(Modifier.height(12.dp))
        }
    }
}
