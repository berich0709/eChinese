package com.echinese.feature.learn.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.cms.CmsPlacementAction
import com.echinese.core.designsystem.components.learner.FigmaCompactFeedCard
import com.echinese.core.designsystem.components.learner.FigmaDiscoveryCard
import com.echinese.core.designsystem.components.learner.LearnerBarTone
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerRadiusMd
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.learner.LearnerThinBar
import com.echinese.core.designsystem.components.learner.coverArtForCourse
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActiveCourseCard(
    item: ActiveCourseCardUi,
    index: Int,
    onContinue: () -> Unit,
    onOpenCourse: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val emerald = index % 2 == 1
    val monogramBg = if (emerald) c.ok else c.exam
    val monogramShape = RoundedCornerShape(LearnerRadiusLg)
    val progress = (item.completedLessons.toFloat() / item.totalLessons.coerceAtLeast(1).toFloat()).coerceAtLeast(0.08f)

    LearnerSurfaceCard(onClick = onOpenCourse) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(monogramShape)
                    .background(monogramBg, monogramShape),
                contentAlignment = Alignment.Center,
            ) {
                EText(
                    text = item.monogram,
                    style = TextStyles.Body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                    color = c.onBrand,
                    maxLines = 1,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EText(
                        text = item.course.title[s.lang].ifBlank { item.course.title[explainLang] }.ifBlank { item.course.id },
                        style = TextStyles.Title.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = c.ink,
                    )
                    if (item.pinned) {
                        LearnerSoftTag(text = str("learner.courses.pinned_badge"), tone = LearnerTagTone.Gold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LearnerThinBar(
                        progress = progress,
                        modifier = Modifier.weight(1f),
                        tone = if (emerald) LearnerBarTone.Green else LearnerBarTone.Brand,
                    )
                    EText(
                        text = s.format("learner.courses.progress_summary", item.completedLessons, item.totalLessons),
                        style = TextStyles.Small.copy(fontSize = 11.sp),
                        color = c.muted,
                        maxLines = 1,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            LearnerPillCta(
                text = if (item.completedLessons > 0) str("learner.courses.continue_course") else str("learner.courses.start_course"),
                style = LearnerPillStyle.Solid,
                trailingIcon = LearnerIcons.ArrowRight,
                onClick = onContinue,
            )
        }
    }
}

@Composable
internal fun DiscoverCourseCard(
    course: CourseSummary,
    tone: CourseCoverTone,
    inProgress: Boolean,
    onOpen: () -> Unit,
    rich: CourseCardItem? = null,
) {
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val lessonCount = course.lessonCount.coerceAtLeast(1)
    val title = course.title[s.lang].ifBlank { course.title[explainLang] }.ifBlank { course.id }
    val signal = if (inProgress) str("learner.courses.in_progress_badge") else str("learner.courses.signal_featured")
    val meta = buildString {
        append(s.format("learner.courses.lessons_count", lessonCount))
        rich?.versionLabel?.let { ver -> append(" · ").append(ver) }
    }
    val subtitle = rich?.summary?.let { it[s.lang].ifBlank { it[explainLang] } }?.takeIf { it.isNotBlank() }
        ?: str(summaryKeyForTrack(course.track))

    FigmaDiscoveryCard(
        title = title,
        signalLabel = signal,
        metaLabel = meta,
        subtitle = subtitle,
        ctaLabel = str("learner.courses.open_course"),
        showCtaArrow = true,
        coverUrl = rich?.coverUrl ?: course.coverUrl,
        levelBadge = rich?.levelLabel ?: course.levelLabel ?: course.level.takeIf { it > 0 }?.let { "HSK $it" },
        coverArt = coverArtForCourse(course.id, course.level, course.track),
        onClick = onOpen,
    )
}

@Composable
internal fun CompactDiscoverGridCard(
    course: CourseSummary,
    inProgress: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    rich: CourseCardItem? = null,
) {
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val lessonCount = course.lessonCount.coerceAtLeast(1)
    val title = course.title[s.lang].ifBlank { course.title[explainLang] }.ifBlank { course.id }
    val lvlBadge = rich?.levelLabel ?: course.levelLabel ?: course.level.takeIf { it > 0 }?.let { "HSK $it" }
    val signal = when {
        inProgress -> str("learner.courses.in_progress_badge")
        lvlBadge.equals("L0", ignoreCase = true) -> str("learn.courses.filter.starter")
        course.track == com.echinese.core.model.study.Purpose.WORK -> str("learn.courses.filter.work")
        course.track == com.echinese.core.model.study.Purpose.EXAM -> str("learn.courses.filter.exam")
        else -> str("learner.courses.signal_featured")
    }
    val tail = rich?.versionLabel ?: str("learner.courses.signal_new")
    val footer = s.format("learner.courses.lessons_count", lessonCount) + " · " + tail

    FigmaCompactFeedCard(
        title = title,
        signalLabel = signal,
        footerMeta = footer,
        coverUrl = rich?.coverUrl ?: course.coverUrl,
        badgeLabel = lvlBadge,
        coverArt = coverArtForCourse(course.id, course.level, course.track),
        onClick = onOpen,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DemoCourseStrip(onOpenDemo: () -> Unit) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(source)
            .clip(shape)
            .background(c.sunken, shape)
            .border(1.dp, c.line, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onOpenDemo)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LearnerSoftTag(text = str("learner.courses.demo_badge"), tone = LearnerTagTone.Brand)
            EText(
                text = str("learner.courses.demo_title"),
                style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                color = c.ink,
            )
        }
        EText(
            text = str("learner.courses.demo_message"),
            style = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 18.sp),
            color = c.muted,
        )
        EText(
            text = str("learner.courses.open_demo"),
            style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
            color = c.brand,
        )
    }
}

@Composable
internal fun CmsCoursesHeroCard(
    hero: CmsPlacement,
    fallbackCourseId: String?,
    channels: List<CourseChannelUi>,
    nav: Navigator,
    onSelectChannel: (String) -> Unit,
) {
    val action = hero.action
    FigmaDiscoveryCard(
        title = hero.title,
        signalLabel = hero.badge?.takeIf { it.isNotBlank() } ?: str("learner.courses.signal_featured"),
        metaLabel = "",
        subtitle = hero.subtitle.orEmpty(),
        ctaLabel = hero.ctaLabel?.takeIf { it.isNotBlank() } ?: str("learner.courses.open_course"),
        showCtaArrow = true,
        coverUrl = hero.imageUrl,
        coverArt = coverArtForCourse(action?.courseId ?: hero.id, 1, ""),
        onClick = {
            when (action?.type) {
                CmsPlacementAction.TYPE_COURSE -> action.courseId?.takeIf { it.isNotBlank() }?.let { cid ->
                    nav.go(Route.CourseRoute(cid))
                    return@FigmaDiscoveryCard
                }
                CmsPlacementAction.TYPE_CHANNEL -> action.channelSlug?.takeIf { it.isNotBlank() }?.let { slug ->
                    if (channels.any { it.slug == slug }) onSelectChannel(slug)
                    return@FigmaDiscoveryCard
                }
                CmsPlacementAction.TYPE_EXAM -> action.examId?.takeIf { it.isNotBlank() }?.let { eid ->
                    nav.go(Route.ExamDetailRoute(eid))
                    return@FigmaDiscoveryCard
                }
                CmsPlacementAction.TYPE_PAGE -> action.slug?.takeIf { it.isNotBlank() }?.let { slug ->
                    nav.go(Route.StaticPageRoute(slug))
                    return@FigmaDiscoveryCard
                }
            }
            if (!fallbackCourseId.isNullOrBlank()) {
                nav.go(Route.CourseRoute(fallbackCourseId))
            }
        },
    )
}

@Composable
internal fun CoursesSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    focusRequester: FocusRequester,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusMd)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 42.dp)
            .clip(shape)
            .background(c.card, shape)
            .border(1.dp, c.line, shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EIcon(EIcons.Search, c.muted, size = 18.dp)
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                EText(
                    text = str("learner.courses.search_placeholder"),
                    style = TextStyles.Body,
                    color = c.muted,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyles.Body.copy(color = c.ink),
                cursorBrush = SolidColor(c.brand),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onClear)
                    .padding(4.dp),
            ) {
                EIcon(EIcons.X, c.muted, size = 16.dp)
            }
        }
    }
}
