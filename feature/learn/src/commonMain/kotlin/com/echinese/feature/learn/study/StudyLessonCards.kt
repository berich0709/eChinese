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
import com.echinese.core.model.study.LessonStatus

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

/** 一课一行：左侧课号、中间课名、右侧状态（完成打勾 / 进行中 / 什么都不显示）。 */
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
        EText(
            text = lesson.title[s.lang],
            modifier = Modifier.weight(1f),
            style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
            color = t.colors.ink,
            maxLines = 1,
        )
        when (lesson.state) {
            LessonStatus.DONE -> EIcon(EIcons.Check, t.colors.ok, size = 18.dp, contentDescription = s["learn.study.unit.done"])
            LessonStatus.IN_PROGRESS -> EText(
                text = s["learn.study.unit.in_progress"],
                style = TextStyles.Micro,
                color = t.colors.goldDark,
                maxLines = 1,
            )
            else -> Unit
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
