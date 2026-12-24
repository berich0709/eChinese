package com.echinese.feature.learn.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.cms.CmsApi
import com.echinese.core.data.cms.CmsChannel
import com.echinese.core.data.cms.CmsPage
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.cms.CmsPlacementAction
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.CoverHeroCard
import com.echinese.core.designsystem.components.basic.CoverHeroTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/** CMS 展位主题色 → 设计系统 CoverHeroTone 映射。 */
internal fun cmsThemeToHeroTone(theme: String): CoverHeroTone = when (theme.trim().lowercase()) {
    "indigo" -> CoverHeroTone.Exam
    "emerald" -> CoverHeroTone.Teal
    "amber" -> CoverHeroTone.Warm
    "rose" -> CoverHeroTone.Ai
    else -> CoverHeroTone.Brand
}

/**
 * 课程卡片元数据摘要（REQ-021）：
 * 后端提供课数 / 预计时长 / 标签时优先展示富摘要，老后端缺省时保持原有文案零退化。
 */
internal fun formatCourseCardMeta(item: CourseCardItem, s: Strings): String {
    val richParts = buildList {
        if (item.fromCatalog && item.totalLessons > 0) {
            add(s.format("learn.courses.meta_lessons", item.totalLessons))
        }
        if (item.estimatedMinutes > 0) {
            add(s.format("learn.courses.meta_minutes", item.estimatedMinutes))
        }
        if (item.tags.isNotEmpty()) {
            addAll(item.tags.take(2))
        }
    }
    if (richParts.isNotEmpty()) {
        val levelPrefix = if (item.level > 0) listOf("HSK ${item.level}") else emptyList()
        return (levelPrefix + richParts).distinct().joinToString(" · ")
    }
    val version = item.versionLabel
    return when {
        version != null && item.level > 0 -> s.format("learn.courses.meta_catalog", item.level, version)
        version != null -> s.format("learn.courses.meta_catalog_plain", version)
        else -> s.format("learn.courses.meta", item.totalLessons, item.level.coerceAtLeast(1))
    }
}

/** 处理 CMS 展位动作（course / channel / exam / page），无匹配动作时走默认推荐课程。 */
internal fun dispatchCmsHeroAction(
    hero: CmsPlacement,
    items: List<CourseCardItem>,
    cmsChannels: List<CmsChannel>,
    nav: Navigator,
    onSelectCourse: (String) -> Unit,
    onSelectChannel: (String) -> Unit,
    onOpenPage: (String) -> Unit,
) {
    val action = hero.action
    when (action?.type) {
        CmsPlacementAction.TYPE_COURSE -> action.courseId?.takeIf { it.isNotBlank() }?.let { cid ->
            onSelectCourse(cid)
            nav.go(Route.CourseRoute(cid))
            return
        }
        CmsPlacementAction.TYPE_CHANNEL -> action.channelSlug?.takeIf { it.isNotBlank() }?.let { slug ->
            if (cmsChannels.any { it.slug == slug }) onSelectChannel(slug)
            return
        }
        CmsPlacementAction.TYPE_EXAM -> action.examId?.takeIf { it.isNotBlank() }?.let { eid ->
            nav.go(Route.OnlineExamRoute(eid))
            return
        }
        CmsPlacementAction.TYPE_PAGE -> action.slug?.takeIf { it.isNotBlank() }?.let { slug ->
            onOpenPage(slug)
            return
        }
    }
    val firstStarter = items.firstOrNull { it.level <= 1 } ?: items.firstOrNull()
    if (firstStarter != null) {
        onSelectCourse(firstStarter.id)
        nav.go(Route.CourseRoute(firstStarter.id))
    } else {
        nav.go(Route.QuickCheckRoute())
    }
}

/** CMS `courses_hero` 轻量运营 Banner 卡（REQ-021）。 */
@Composable
internal fun CoursesCmsHeroBanner(
    placement: CmsPlacement,
    onAction: () -> Unit,
) {
    val s = LocalStrings.current
    CoverHeroCard(
        badge = placement.badge?.takeIf { it.isNotBlank() } ?: s["learn.courses.promo.badge"],
        title = placement.title,
        subtitle = placement.subtitle.orEmpty(),
        actionLabel = placement.ctaLabel?.takeIf { it.isNotBlank() } ?: s["learn.courses.promo.action"],
        onAction = onAction,
        tone = cmsThemeToHeroTone(placement.theme),
    )
}

/** 我的在学课程紧凑卡片（自 CoursesScreen 拆出以保持单文件 ≤ 400 行）。 */
@Composable
internal fun EnrolledCourseCard(
    item: CourseCardItem,
    onOpen: () -> Unit,
    onOpenVersions: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen,
        raised = true,
        padding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(t.radii.md))
                        .background(t.colors.exam),
                    contentAlignment = Alignment.Center,
                ) {
                    val tag = if (item.level > 0) "H${item.level}" else s["learn.courses.tag_general"]
                    EText(tag, style = TextStyles.Label, color = t.colors.onBrand, maxLines = 1)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        EText(
                            text = item.title[s.lang].ifBlank {
                                if (item.level > 0) s.format("learn.study.goal.level", item.level) else item.id
                            },
                            style = TextStyles.Title,
                            color = t.colors.ink,
                            maxLines = 1,
                        )
                        if (item.pinned) {
                            StatusBadge(text = s["learn.courses.pinned"], tone = BadgeTone.Gold)
                        }
                        item.versionLabel?.let { ver ->
                            if (onOpenVersions != null) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(t.radii.pill))
                                        .clickable(role = Role.Button, onClick = onOpenVersions),
                                ) {
                                    StatusBadge(text = ver, tone = BadgeTone.Exam)
                                }
                            } else {
                                StatusBadge(text = ver, tone = BadgeTone.Exam)
                            }
                        }
                    }
                    EText(
                        text = s.format("learn.courses.progress", item.doneLessons, item.totalLessons, item.progressPercent),
                        style = TextStyles.Micro,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
                StatusBadge(text = s["learn.courses.continue"], tone = BadgeTone.Brand)
            }
            MiniBar(progress = item.progressPercent / 100f)
        }
    }
}

/** CMS 展位指向静态页（action.type == "page"）时的轻量只读正文抽屉。 */
@Composable
internal fun CoursesCmsPageSheet(
    slug: String,
    cmsApi: CmsApi?,
    onDismiss: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    var loading by remember(slug, s.lang) { mutableStateOf(true) }
    var page by remember(slug, s.lang) { mutableStateOf<CmsPage?>(null) }

    LaunchedEffect(slug, s.lang, cmsApi) {
        loading = true
        page = cmsApi?.page(slug = slug, locale = s.lang)
        loading = false
    }

    BottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            when {
                loading -> {
                    EText(s["learn.courses.cms.page_loading"], style = TextStyles.Body, color = t.colors.muted)
                }

                page == null -> {
                    EText(s["learn.courses.cms.page_unavailable"], style = TextStyles.Body, color = t.colors.muted)
                }

                else -> {
                    val loaded = page!!
                    EText(loaded.title, style = TextStyles.H2, color = t.colors.ink)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        EText(loaded.bodyMarkdown, style = TextStyles.Body, color = t.colors.ink2)
                    }
                }
            }
            GhostButton(
                text = s["learn.courses.cms.page_close"],
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                color = t.colors.muted,
            )
        }
    }
}
