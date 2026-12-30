package com.echinese.feature.learn.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.LocalHasShellBackBar
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs

/**
 * Web Learner 课程详情页（`#/courses/:courseId` — `CoursePage.tsx` 100% 还原）。
 */
@Composable
internal fun CatalogScreen(
    state: CatalogUiState,
    onBack: () -> Unit,
    onLesson: (String) -> Unit,
    onGuide: (String) -> Unit,
    pinned: Boolean = false,
    explainFollowUi: Boolean = false,
    explainLang: LangCode = Langs.ID,
    offlineDownloaded: Boolean = false,
    includeVideos: Boolean = false,
    onTogglePin: () -> Unit = {},
    onSelectExplain: (Boolean, LangCode?) -> Unit = { _, _ -> },
    onToggleOffline: () -> Unit = {},
    onToggleVideos: () -> Unit = {},
    onShowVersions: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        when {
            !state.loaded -> Unit
            state.missing -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                if (!LocalHasShellBackBar.current) {
                    LearnerBackLink(text = s["learn.catalog.back_to_catalog"], onClick = onBack)
                }
                CatalogEmpty(s["learn.catalog.missing"], Modifier.weight(1f))
            }
            else -> CourseDetailContent(
                state = state,
                pinned = pinned,
                explainFollowUi = explainFollowUi,
                explainLang = explainLang,
                offlineDownloaded = offlineDownloaded,
                includeVideos = includeVideos,
                onBack = onBack,
                onLesson = onLesson,
                onGuide = onGuide,
                onTogglePin = onTogglePin,
                onSelectExplain = onSelectExplain,
                onToggleOffline = onToggleOffline,
                onToggleVideos = onToggleVideos,
                onShowVersions = onShowVersions,
            )
        }
    }
}

/** 顶栏标题：课程标题（数据）；没有课程信息时退到「HSK x」或通用「课程」。 */
internal fun catalogTitle(state: CatalogUiState, strings: Strings): String {
    val title = state.title[strings.lang]
    if (title.isNotBlank()) return title
    return if (state.level > 0) strings.format("learn.catalog.level", state.level) else strings["learn.catalog.title"]
}

@Composable
private fun CourseDetailContent(
    state: CatalogUiState,
    pinned: Boolean,
    explainFollowUi: Boolean,
    explainLang: LangCode,
    offlineDownloaded: Boolean,
    includeVideos: Boolean,
    onBack: () -> Unit,
    onLesson: (String) -> Unit,
    onGuide: (String) -> Unit,
    onTogglePin: () -> Unit,
    onSelectExplain: (Boolean, LangCode?) -> Unit,
    onToggleOffline: () -> Unit,
    onToggleVideos: () -> Unit,
    onShowVersions: (() -> Unit)?,
) {
    val s = LocalStrings.current
    var collapsedUnits by remember { mutableStateOf(emptySet<String>()) }
    val allLessons = remember(state.units) { state.units.flatMap { it.lessons } }
    val resumeLessonId = remember(allLessons) {
        allLessons.firstOrNull { it.status == CatalogLessonStatus.InProgress }?.lessonId
            ?: allLessons.firstOrNull { it.status != CatalogLessonStatus.Done }?.lessonId
            ?: allLessons.firstOrNull()?.lessonId
    }
    val hasAnyProgress = remember(allLessons) { allLessons.any { it.status != CatalogLessonStatus.None } }
    val globalIndexById = remember(allLessons) {
        allLessons.mapIndexed { idx, item -> item.lessonId to (idx + 1) }.toMap()
    }

    val hasShellBack = LocalHasShellBackBar.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!hasShellBack) {
            item(key = "back_link") {
                LearnerBackLink(text = s["learn.catalog.back_to_catalog"], onClick = onBack)
            }
        }

        item(key = "header_card") {
            CourseDetailHeaderCard(
                state = state,
                title = catalogTitle(state, s),
                pinned = pinned,
                resumeLessonId = resumeLessonId,
                explainFollowUi = explainFollowUi,
                explainLang = explainLang,
                offlineDownloaded = offlineDownloaded,
                includeVideos = includeVideos,
                onTogglePin = onTogglePin,
                onResumeLesson = onLesson,
                onSelectExplain = onSelectExplain,
                onToggleOffline = onToggleOffline,
                onToggleVideos = onToggleVideos,
                onShowVersions = onShowVersions,
            )
        }

        state.units.forEach { unit ->
            item(key = "unit:${unit.unitId}") {
                val collapsed = unit.unitId in collapsedUnits
                CollapsibleUnitCard(
                    unit = unit,
                    collapsed = collapsed,
                    resumeLessonId = resumeLessonId,
                    hasAnyProgress = hasAnyProgress,
                    offlineDownloaded = offlineDownloaded,
                    globalIndexById = globalIndexById,
                    onToggleCollapse = {
                        collapsedUnits = if (collapsed) collapsedUnits - unit.unitId else collapsedUnits + unit.unitId
                    },
                    onLesson = onLesson,
                    onGuide = { onGuide(unit.unitId) },
                )
            }
        }
    }
}

@Composable
private fun CollapsibleUnitCard(
    unit: CatalogUnitUi,
    collapsed: Boolean,
    resumeLessonId: String?,
    hasAnyProgress: Boolean,
    offlineDownloaded: Boolean,
    globalIndexById: Map<String, Int>,
    onToggleCollapse: () -> Unit,
    onLesson: (String) -> Unit,
    onGuide: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val unitCompleted = unit.lessons.count { it.status == CatalogLessonStatus.Done }
    val rawTitle = unit.title[s.lang].trim()
    val hasOwnUnitPrefix = (rawTitle.startsWith('\u7b2c') && "\u5355\u5143" in rawTitle.take(10)) ||
        rawTitle.lowercase().startsWith("unit ")
    val displayTitle = when {
        unit.isLoose -> s["learn.catalog.direct_lessons"]
        rawTitle.isBlank() -> s.format("learn.catalog.guide.unit", unit.order)
        hasOwnUnitPrefix -> rawTitle
        else -> s.format("learn.catalog.unit_title", unit.order, rawTitle)
    }

    LearnerSurfaceCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggleCollapse),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EText(
                text = displayTitle,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                style = TextStyles.H2.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = c.ink,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EText(
                    text = s.format("learn.catalog.progress", unitCompleted, unit.lessons.size),
                    style = TextStyles.Small.copy(fontSize = 12.sp),
                    color = c.muted,
                    maxLines = 1,
                )
                EIcon(
                    icon = if (collapsed) EIcons.ChevR else EIcons.ChevD,
                    tint = c.muted,
                    size = 18.dp,
                )
            }
        }

        if (!collapsed) {
            if (unit.hasGuide && !unit.isLoose) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Row(
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onGuide)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        EText(
                            text = s["learn.catalog.guide"],
                            style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = c.brand,
                        )
                        EIcon(EIcons.ChevR, c.brand, size = 14.dp)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                unit.lessons.forEach { lesson ->
                    WebLessonRow(
                        lesson = lesson,
                        globalIndex = globalIndexById[lesson.lessonId] ?: lesson.order,
                        isResume = lesson.lessonId == resumeLessonId,
                        hasAnyProgress = hasAnyProgress,
                        offlineReady = offlineDownloaded,
                        onClick = { onLesson(lesson.lessonId) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebLessonRow(
    lesson: CatalogLessonUi,
    globalIndex: Int,
    isResume: Boolean,
    hasAnyProgress: Boolean,
    offlineReady: Boolean,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    val s = LocalStrings.current
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val source = remember { MutableInteractionSource() }
    val highlighted = isResume || lesson.status == CatalogLessonStatus.InProgress
    val bg = if (highlighted) c.brandSoft else c.sunken
    val borderColor = if (highlighted) c.infoBorder else c.sunken
    val statusText = when (lesson.status) {
        CatalogLessonStatus.Done -> str("learn.catalog.status.done")
        CatalogLessonStatus.InProgress -> str("learn.catalog.status.in_progress")
        CatalogLessonStatus.None -> str("learn.catalog.not_started")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(source)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val (badgeBg, badgeFg) = when {
                lesson.status == CatalogLessonStatus.Done -> c.okBg to c.okDark
                highlighted -> c.brand to c.onBrand
                else -> c.card to c.muted
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(badgeBg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (lesson.status == CatalogLessonStatus.Done) {
                    EIcon(EIcons.Check, badgeFg, size = 15.dp)
                } else {
                    EText(
                        text = globalIndex.toString(),
                        style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = badgeFg,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                EText(
                    text = lesson.title[s.lang].ifBlank { s.format("learn.catalog.lesson", lesson.order) },
                    style = TextStyles.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EText(text = statusText, style = TextStyles.Small.copy(fontSize = 12.sp), color = c.muted)
                    if (offlineReady) {
                        LearnerSoftTag(text = str("learn.catalog.offline_badge"), tone = LearnerTagTone.Green)
                    }
                }
            }
        }

        when {
            isResume -> LearnerPillCta(
                text = if (hasAnyProgress) str("learn.catalog.resume") else str("learn.catalog.start"),
                style = LearnerPillStyle.Solid,
                onClick = onClick,
            )
            lesson.status == CatalogLessonStatus.Done -> Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(t.radii.pill))
                    .background(c.card, RoundedCornerShape(t.radii.pill))
                    .border(1.dp, c.line, RoundedCornerShape(t.radii.pill))
                    .defaultMinSize(minHeight = 32.dp)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                EText(text = statusText, style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = c.ink)
            }
            else -> EText(text = statusText, style = TextStyles.Small.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = c.brand)
        }
    }
}
