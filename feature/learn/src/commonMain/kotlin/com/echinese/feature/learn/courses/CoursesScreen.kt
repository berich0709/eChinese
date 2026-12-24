package com.echinese.feature.learn.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.CourseCatalogDiscovery
import com.echinese.core.data.cms.CmsApi
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.CoverHeroCard
import com.echinese.core.designsystem.components.basic.CoverHeroTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StyleACoverCard
import com.echinese.core.designsystem.components.basic.StyleACoverTone
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Purpose

/**
 * Figma v6 课程 Tab 页面（M-B4 / R-14 / REQ-021）：
 * 上方紧凑「我的在学课程」书架（无在学记录自动折叠）+ CMS/主推运营 Banner + CMS/内置频道筛选 + Style A 封面课程广场。
 */
@Composable
internal fun CoursesScreen(
    state: CoursesUiState,
    nav: Navigator,
    onSelectCourse: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    catalog: CourseCatalogDiscovery? = null,
    cmsApi: CmsApi? = null,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    var showSearch by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CourseFilter.All) }
    var versionTarget by remember { mutableStateOf<CourseCardItem?>(null) }
    var cmsPageSlug by remember { mutableStateOf<String?>(null) }

    val cmsChannels = remember(state.cmsChannels, state.items) {
        visibleCmsChannels(state.cmsChannels, state.items)
    }
    var selectedChannelSlug by remember(cmsChannels) {
        mutableStateOf(cmsChannels.firstOrNull()?.slug)
    }
    val activeChannel = cmsChannels.firstOrNull { it.slug == selectedChannelSlug } ?: cmsChannels.firstOrNull()

    val enrolled = remember(state.items) { state.items.filter { it.enrolled } }
    val filtered = remember(state.items, activeChannel, filter, query, s.lang) {
        if (activeChannel != null) {
            filterCoursesByCmsChannel(state.items, activeChannel, query, s.lang)
        } else {
            filterCourses(state.items, filter, query, s.lang)
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(t.colors.bg)
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.sm,
                bottom = t.spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onBack != null) {
                        IconButton(
                            icon = EIcons.ChevL,
                            contentDescription = s["learn.courses.back"],
                            onClick = onBack,
                        )
                    }
                    EText(
                        text = s["learn.courses.title"],
                        modifier = Modifier.weight(1f),
                        style = TextStyles.PageTitle,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    IconButton(
                        icon = EIcons.Search,
                        contentDescription = s["learn.courses.search"],
                        onClick = { showSearch = !showSearch },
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
                }
            }

            if (showSearch) {
                item(key = "search-field") {
                    ETextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = s["learn.courses.search_hint"],
                    )
                }
            }

            // 上方：我的在学课程（无记录自动折叠）
            if (enrolled.isNotEmpty()) {
                item(key = "enrolled-header") {
                    EText(
                        text = s.format("learn.courses.my_courses", enrolled.size),
                        style = TextStyles.Title,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                }
                items(enrolled.take(2), key = { "enrolled-${it.id}" }) { item ->
                    EnrolledCourseCard(
                        item = item,
                        onOpen = {
                            onSelectCourse(item.id)
                            nav.go(Route.CourseRoute(item.id))
                        },
                        onOpenVersions = if (catalog != null && item.versionLabel != null) {
                            { versionTarget = item }
                        } else null,
                    )
                }
            }

            // 主推运营 Banner（优先展示 CMS courses_hero 展位；404/空/离线保持现有视图零退化）
            item(key = "promo-banner") {
                val hero = state.cmsHero
                if (hero != null) {
                    CoursesCmsHeroBanner(
                        placement = hero,
                        onAction = {
                            dispatchCmsHeroAction(
                                hero = hero,
                                items = state.items,
                                cmsChannels = cmsChannels,
                                nav = nav,
                                onSelectCourse = onSelectCourse,
                                onSelectChannel = { selectedChannelSlug = it },
                                onOpenPage = { cmsPageSlug = it },
                            )
                        },
                    )
                } else {
                    val firstStarter = state.items.firstOrNull { it.level <= 1 } ?: state.items.firstOrNull()
                    CoverHeroCard(
                        badge = s["learn.courses.promo.badge"],
                        title = s["learn.courses.promo.title"],
                        subtitle = s["learn.courses.promo.sub"],
                        actionLabel = s["learn.courses.promo.action"],
                        onAction = {
                            if (firstStarter != null) {
                                onSelectCourse(firstStarter.id)
                                nav.go(Route.CourseRoute(firstStarter.id))
                            } else {
                                nav.go(Route.QuickCheckRoute())
                            }
                        },
                        tone = CoverHeroTone.Warm,
                    )
                }
            }

            // 分频道筛选胶囊（后端返回 CMS 频道时优先展示，否则回退内置频道）
            item(key = "filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cmsChannels.isNotEmpty()) {
                        items(cmsChannels, key = { "cms-${it.slug}" }) { ch ->
                            Chip(
                                text = ch.label,
                                tone = if (ch.slug == activeChannel?.slug) ChipTone.Brand else ChipTone.Grey,
                                onClick = { selectedChannelSlug = ch.slug },
                            )
                        }
                    } else {
                        items(CourseFilter.entries, key = { it.name }) { chip ->
                            Chip(
                                text = s[chip.labelKey],
                                tone = if (chip == filter) ChipTone.Brand else ChipTone.Grey,
                                onClick = { filter = chip },
                            )
                        }
                    }
                }
            }

            // Style A 封面课程卡片列表
            if (state.loaded && filtered.isEmpty()) {
                item(key = "empty") {
                    EText(
                        text = s["learn.courses.empty"],
                        style = TextStyles.Body,
                        color = t.colors.muted,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                }
            } else {
                items(filtered, key = { "card-${it.id}" }) { item ->
                    val tone = when {
                        item.track == Purpose.WORK -> StyleACoverTone.Warm
                        item.track == Purpose.DAILY -> StyleACoverTone.Ok
                        item.level >= 2 -> StyleACoverTone.Exam
                        else -> StyleACoverTone.Brand
                    }
                    val statusKey = when {
                        item.enrolled -> "learn.courses.status.active"
                        item.level >= 2 -> "learn.courses.status.next"
                        else -> "learn.courses.status.trial"
                    }
                    val descKey = when (item.track) {
                        Purpose.WORK -> "learn.courses.desc.work"
                        Purpose.DAILY -> "learn.courses.desc.daily"
                        else -> "learn.courses.desc.exam"
                    }
                    val coverTag = if (item.level > 0) "H${item.level}" else s["learn.courses.tag_general"]
                    val version = item.versionLabel
                    val badgeText = when {
                        item.enrolled -> s["learn.courses.status.active"]
                        version != null -> version
                        else -> s[statusKey]
                    }
                    val badgeTone = when {
                        item.enrolled -> BadgeTone.Brand
                        version != null -> BadgeTone.Exam
                        else -> BadgeTone.Gold
                    }
                    StyleACoverCard(
                        coverTag = coverTag,
                        title = item.title[s.lang].ifBlank {
                            if (item.level > 0) s.format("learn.study.goal.level", item.level) else item.id
                        },
                        subtitle = item.summary[s.lang].ifBlank { s[descKey] },
                        coverTone = tone,
                        statusLabel = badgeText,
                        statusTone = badgeTone,
                        onStatusClick = if (catalog != null && version != null && !item.enrolled) {
                            { versionTarget = item }
                        } else null,
                        meta = formatCourseCardMeta(item, s),
                        actionLabel = s[if (item.enrolled) "learn.courses.action.continue" else "learn.courses.action.preview"],
                        onClick = {
                            onSelectCourse(item.id)
                            nav.go(Route.CourseRoute(item.id))
                        },
                    )
                }
            }

            // 底部离线演示入口
            item(key = "offline-demo") {
                ECard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val demo = state.items.firstOrNull()
                        if (demo != null) nav.go(Route.CourseRoute(demo.id)) else nav.go(Route.QuickCheckRoute())
                    },
                    padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EText(
                            text = s["learn.courses.demo"],
                            modifier = Modifier.weight(1f),
                            style = TextStyles.Small,
                            color = t.colors.ink2,
                            maxLines = 1,
                        )
                        EText(
                            text = s["learn.courses.demo_open"],
                            style = TextStyles.Label,
                            color = t.colors.brandInk,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        versionTarget?.let { target ->
            CourseVersionsSheet(
                title = target.title[s.lang].ifBlank { target.id },
                courseId = target.id,
                packId = target.packId,
                catalog = catalog,
                onDismiss = { versionTarget = null },
            )
        }
        cmsPageSlug?.let { slug ->
            CoursesCmsPageSheet(slug = slug, cmsApi = cmsApi, onDismiss = { cmsPageSlug = null })
        }
    }
}
