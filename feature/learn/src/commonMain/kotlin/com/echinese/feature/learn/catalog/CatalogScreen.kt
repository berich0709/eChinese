package com.echinese.feature.learn.catalog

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
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * P06 课程目录：级别标题与总进度，按单元分组的课列表（LazyColumn）。
 * 整页只读 [CatalogUiState]；点击课 / 指南只回调，导航与仓库写入都在 [CatalogEntry]。
 */
@Composable
internal fun CatalogScreen(
    state: CatalogUiState,
    onBack: () -> Unit,
    onLesson: (String) -> Unit,
    onGuide: (String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        CatalogTopBar(title = catalogTitle(state, s), backLabel = s["learn.catalog.back"], onBack = onBack)
        when {
            !state.loaded -> Unit
            state.missing -> CatalogEmpty(s["learn.catalog.missing"], Modifier.weight(1f))
            else -> CatalogList(state, Modifier.weight(1f), onLesson, onGuide)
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
private fun CatalogList(
    state: CatalogUiState,
    modifier: Modifier,
    onLesson: (String) -> Unit,
    onGuide: (String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.sm,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        item(key = "summary") { CatalogSummary(state) }
        state.units.forEach { unit ->
            item(key = "unit:${unit.unitId}") { CatalogUnitCard(unit, onLesson, onGuide) }
        }
        item(key = "hint") {
            EText(
                text = s["learn.catalog.segments_hint"],
                style = TextStyles.Micro,
                color = t.colors.muted,
            )
        }
    }
}

/** 级别 chip + 完成课数 / 总课数 + 总进度条。 */
@Composable
private fun CatalogSummary(state: CatalogUiState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (state.level > 0) {
                Chip(text = s.format("learn.catalog.level", state.level), tone = ChipTone.Brand)
            }
            EText(
                text = s.format("learn.catalog.progress", state.doneLessons, state.totalLessons),
                modifier = Modifier.weight(1f).padding(start = t.spacing.sm),
                style = TextStyles.Small,
                color = t.colors.muted,
                align = TextAlign.End,
                maxLines = 1,
            )
        }
        MiniBar(
            progress = completionFraction(state.doneLessons, state.totalLessons),
            modifier = Modifier.padding(top = t.spacing.sm),
            height = 10.dp,
        )
    }
}

/** 单元分组：标题行右侧「指南」；下面是本单元各课。 */
@Composable
private fun CatalogUnitCard(
    unit: CatalogUnitUi,
    onLesson: (String) -> Unit,
    onGuide: (String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.sm),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(
                    text = s.format("learn.catalog.unit_title", unit.order, unit.title[lang]),
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 2,
                )
                Row(
                    Modifier
                        .clip(RoundedCornerShape(t.radii.sm))
                        .clickable(role = Role.Button) { onGuide(unit.unitId) }
                        .padding(horizontal = t.spacing.xs, vertical = t.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EText(
                        text = s["learn.catalog.guide"],
                        style = TextStyles.Small,
                        color = t.colors.brandInk,
                        maxLines = 1,
                    )
                    EIcon(EIcons.ChevR, t.colors.brandInk, size = 16.dp)
                }
            }
            unit.lessons.forEach { lesson -> CatalogLessonRow(lesson, onLesson) }
        }
    }
}

/** 一课一行：序号、课名、场景、5 个环节点、掌握 x / y、完成 / 进行中。 */
@Composable
private fun CatalogLessonRow(lesson: CatalogLessonUi, onLesson: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.sm))
            .clickable(role = Role.Button) { onLesson(lesson.lessonId) }
            .padding(vertical = t.spacing.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EText(
                text = s.format("learn.catalog.lesson", lesson.order),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
            EText(
                text = lesson.title[lang],
                modifier = Modifier.weight(1f).padding(start = t.spacing.sm),
                style = TextStyles.Title,
                color = t.colors.ink,
                maxLines = 1,
            )
            CatalogStatusLabel(lesson.status)
        }
        val scene = lesson.scene[lang]
        if (scene.isNotBlank()) {
            EText(
                text = scene,
                modifier = Modifier.padding(top = 2.dp),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
        Row(Modifier.padding(top = t.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            CatalogLessonDots(lesson.segments)
            if (lesson.pointCount > 0) {
                EText(
                    text = s.format("learn.catalog.mastery", lesson.mastered, lesson.pointCount),
                    modifier = Modifier.padding(start = t.spacing.md),
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 完成 ✓ / 进行中；没开始时什么都不显示。 */
@Composable
private fun CatalogStatusLabel(status: CatalogLessonStatus) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    when (status) {
        CatalogLessonStatus.Done -> Row(verticalAlignment = Alignment.CenterVertically) {
            EIcon(EIcons.Check, t.colors.ok, size = 14.dp)
            EText(
                text = s["learn.catalog.status.done"],
                modifier = Modifier.padding(start = 2.dp),
                style = TextStyles.Micro,
                color = t.colors.okDark,
                maxLines = 1,
            )
        }

        CatalogLessonStatus.InProgress -> EText(
            text = s["learn.catalog.status.in_progress"],
            style = TextStyles.Micro,
            color = t.colors.goldDark,
            maxLines = 1,
        )

        CatalogLessonStatus.None -> Unit
    }
}

/** 5 个环节小圆点：完成品牌绿、进行中金色、未做灰色（原型 .secs）。 */
@Composable
private fun CatalogLessonDots(segments: List<CatalogSegmentState>) {
    val t = LocalTokens.current
    Row(horizontalArrangement = Arrangement.spacedBy(DotGap)) {
        segments.forEach { segment ->
            val color = when (segment) {
                CatalogSegmentState.Done -> t.colors.brand
                CatalogSegmentState.Current -> t.colors.gold
                CatalogSegmentState.Todo -> t.colors.line
            }
            Box(Modifier.size(DotSize).clip(CircleShape).background(color))
        }
    }
}

private val DotSize = 8.dp
private val DotGap = 4.dp
