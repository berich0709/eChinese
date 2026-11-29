package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/** 继续学习卡：封面占位 + 单元名 + 课名 + 5 段环节进度；整卡去课页。 */
@Composable
internal fun ContinueCard(lesson: ContinueLessonUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        raised = true,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            CoverPlaceholder()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(
                    text = s.format("learn.study.continue.label", lesson.unitTitle[lang]),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                EText(
                    text = s.format("learn.study.continue.lesson", lesson.lessonOrder, lesson.lessonTitle[lang]),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                SectionSegments(lesson.segments)
            }
            EIcon(EIcons.ChevR, t.colors.muted, size = 20.dp)
        }
    }
}

/** 封面占位：品牌浅色圆角块 + 书本图标（内容暂无封面图，不用网络图）。 */
@Composable
private fun CoverPlaceholder() {
    val t = LocalTokens.current
    Box(
        Modifier.size(CoverSize).clip(RoundedCornerShape(t.radii.md)).background(t.colors.brandSoft),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(EIcons.Book, t.colors.brand, size = CoverIconSize)
    }
}

/** 5 段环节：完成绿、进行中金、未做灰（原型 .secs）。 */
@Composable
private fun SectionSegments(segments: List<SectionSegmentUi>) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().padding(top = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(SegmentGap),
    ) {
        segments.forEach { segment ->
            val color = when (segment.state) {
                SectionSegmentState.Done -> t.colors.ok
                SectionSegmentState.Current -> t.colors.gold
                SectionSegmentState.Todo -> t.colors.line
            }
            Box(Modifier.weight(1f).height(SegmentHeight).clip(RoundedCornerShape(t.radii.pill)).background(color))
        }
    }
}

/** 本单元卡：单元名 + 单元指南；各课一行（完成 ✓ / 进行中 / 空）→ 课页；底部查看全部课程。 */
@Composable
internal fun UnitCard(courseId: String, unit: UnitCardUi, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EText(
                    text = s.format("learn.study.unit.title", unit.unitOrder, unit.title[lang]),
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(
                    text = s["learn.study.unit.guide"],
                    modifier = Modifier
                        .clip(RoundedCornerShape(t.radii.sm))
                        .clickable(role = Role.Button) { nav.go(Route.UnitRoute(courseId, unit.unitId)) }
                        .padding(vertical = t.spacing.xs, horizontal = t.spacing.xs),
                    style = TextStyles.Small,
                    color = t.colors.brandInk,
                    maxLines = 1,
                )
            }
            unit.lessons.forEachIndexed { index, lesson ->
                if (index > 0) RowDivider()
                LessonRow(
                    lesson = lesson,
                    onClick = { nav.go(Route.CourseLessonRoute(courseId, lesson.lessonId)) },
                )
            }
            // 复习是单元路径的最后一个节点：到期 + 错题去重后 > 0 时才出现。
            if (showReviewNode(unit.reviewCount)) {
                RowDivider()
                ReviewRow(
                    count = unit.reviewCount,
                    onClick = { nav.go(Route.ReviewRoute(REVIEW_SOURCE_DUE)) },
                )
            }
            Box(Modifier.fillMaxWidth().padding(top = t.spacing.sm), contentAlignment = Alignment.Center) {
                EText(
                    text = s["learn.study.unit.all_courses"],
                    modifier = Modifier
                        .clip(RoundedCornerShape(t.radii.sm))
                        .clickable(role = Role.Button) { nav.go(Route.CourseRoute(courseId)) }
                        .padding(vertical = t.spacing.xs, horizontal = t.spacing.sm),
                    style = TextStyles.Small,
                    color = t.colors.brandInk,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 一课一行：左侧课号、中间课名 + 环节图标（已完成实心）、右侧箭头。 */
@Composable
private fun LessonRow(lesson: UnitLessonUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EText(
            text = s.format("learn.study.unit.lesson", lesson.order),
            modifier = Modifier.width(LessonOrderWidth),
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 1,
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            EText(
                text = lesson.title[s.lang],
                style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                color = t.colors.ink,
                maxLines = 1,
            )
            SectionIconRow(lesson.sections)
        }
        EIcon(EIcons.ChevR, t.colors.muted, size = ChevronSize)
    }
}

/**
 * 单元末尾的复习节点（第 n 题到期 + 错题去重）：左侧复习图标与课号同宽，文字与课名对齐，
 * 点进复习页（来源 due）。
 */
@Composable
private fun ReviewRow(count: Int, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        Box(Modifier.width(LessonOrderWidth), contentAlignment = Alignment.CenterStart) {
            Box(
                Modifier.size(ReviewBadgeSize).clip(CircleShape).background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Sync, t.colors.brand, size = ReviewGlyphSize)
            }
        }
        EText(
            text = s.format("learn.study.unit.review", count),
            modifier = Modifier.weight(1f),
            style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
            color = t.colors.ink,
            maxLines = 1,
        )
        EIcon(EIcons.ChevR, t.colors.muted, size = ChevronSize)
    }
}

/**
 * 课的环节图标（课文 / 生词 / 语法 / 练习 / 小测）：已完成的画实心（品牌色圆底 + 白图标），
 * 未完成的是浅灰线稿。图标与课页共用 [sectionIcon]，不各自写一套映射。
 */
@Composable
private fun SectionIconRow(sections: List<LessonSectionUi>) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(SectionIconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        sections.forEach { section ->
            val label = sectionLabel(section.kind, s)
            if (section.done) {
                Box(
                    Modifier.size(SectionIconSlot).clip(CircleShape).background(t.colors.brand),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(sectionIcon(section.kind), t.colors.onBrand, size = SectionGlyphSize, contentDescription = label)
                }
            } else {
                Box(Modifier.size(SectionIconSlot), contentAlignment = Alignment.Center) {
                    EIcon(sectionIcon(section.kind), t.colors.muted, size = SectionGlyphSize, contentDescription = label)
                }
            }
        }
    }
}

@Composable
private fun RowDivider() {
    val t = LocalTokens.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
}

private val CoverSize = 52.dp
private val CoverIconSize = 26.dp
private val SegmentHeight = 6.dp
private val SegmentGap = 6.dp
private val LessonOrderWidth = 84.dp
private val SectionIconSlot = 18.dp
private val SectionGlyphSize = 13.dp
private val SectionIconGap = 6.dp
private val ChevronSize = 18.dp
private val ReviewBadgeSize = 26.dp
private val ReviewGlyphSize = 14.dp
