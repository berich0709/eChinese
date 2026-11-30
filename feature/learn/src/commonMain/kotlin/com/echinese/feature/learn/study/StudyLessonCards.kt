package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.LessonStatus

/**
 * 「今天这一课」卡（原型 .lesson-next）：左侧墨绿竖条、眉标「今天这一课 · 12 分钟」、课名、场景 / 目标、
 * 环节进度条与「继续上课」。当前课取当前课程里第一节没学完的课（[StudyHomeModel] 计算）。
 */
@Composable
internal fun TodayLessonCard(lesson: TodayLessonUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.sm)
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.sm,
        padding = PaddingValues(0.dp),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(TodayRailWidth).fillMaxHeight().background(t.colors.brand))
            Column(
                Modifier.weight(1f).padding(horizontal = t.spacing.md, vertical = t.spacing.md),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = s.format("learn.study.today.kicker", lesson.estMinutes.coerceAtLeast(0)),
                    style = TextStyles.Micro,
                    color = t.colors.brand,
                    maxLines = 1,
                )
                EText(
                    text = s.format("learn.study.today.lesson", lesson.order, lesson.title[s.lang]),
                    style = TextStyles.SerifTitle,
                    color = t.colors.ink,
                    maxLines = 2,
                )
                val scene = lesson.scene[s.lang]
                if (scene.isNotBlank()) {
                    EText(
                        text = scene,
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 3,
                    )
                }
                if (lesson.sections.isNotEmpty()) {
                    SectionSteps(lesson.sections, Modifier.padding(top = t.spacing.xs))
                }
                PrimaryButton(
                    text = s["learn.study.today.continue"],
                    onClick = onClick,
                    modifier = Modifier.padding(top = t.spacing.xs),
                )
            }
        }
    }
}

/** 环节进度条（原型 .steps-mini）：已完成的环节墨绿，未完成浅色；只看大纲里实际存在的环节。 */
@Composable
private fun SectionSteps(sections: List<LessonSectionUi>, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(StepGap)) {
        sections.forEach { section ->
            Box(
                Modifier
                    .weight(1f)
                    .height(StepHeight)
                    .clip(RoundedCornerShape(t.radii.pill))
                    .background(if (section.done) t.colors.brand else t.colors.line),
            )
        }
    }
}

/**
 * 一个单元（原型 .unit）：单元头下面横线，课行之间细线。
 * 单元头右侧是「第 2 单元 · 2 / 3」；大纲没有单元测验（testOutPaperId 为空）时补「单元测验未开放」。
 */
@Composable
internal fun UnitSection(courseId: String, unit: UnitCardUi, unitCount: Int, nav: Navigator) {
    val t = LocalTokens.current
    Column(Modifier.fillMaxWidth()) {
        UnitHeader(unit = unit, unitCount = unitCount)
        unit.lessons.forEach { lesson ->
            LessonRow(courseId = courseId, lesson = lesson, nav = nav)
        }
    }
}

@Composable
private fun UnitHeader(unit: UnitCardUi, unitCount: Int) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = t.spacing.xs),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            EText(
                text = s.format("learn.study.unit.title", unit.order, unit.title[s.lang]),
                modifier = Modifier.weight(1f),
                style = TextStyles.SerifSmall,
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(
                text = unitMeta(unit = unit, unitCount = unitCount, strings = s),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
        Box(Modifier.fillMaxWidth().height(UnitHeaderLine).background(t.colors.ink))
    }
}

/** 单元头的右侧文字；单元测验没开放时显示原因，开放时只显示单元序号。 */
internal fun unitMeta(unit: UnitCardUi, unitCount: Int, strings: Strings): String = if (unit.unitTestOpen) {
    strings.format("learn.study.unit.number", unit.order, unitCount)
} else {
    strings.format(
        "learn.study.unit.meta",
        unit.order,
        unitCount,
        strings["learn.study.unit.test_closed"],
    )
}

/** 一课一行（原型 .ls）：左侧状态圆点（完成打勾 / 当前朱红 / 未解锁），中间课名与副行，当前课右侧「进行中」。 */
@Composable
private fun LessonRow(courseId: String, lesson: UnitLessonUi, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { nav.go(Route.CourseLessonRoute(courseId, lesson.lessonId)) }
            .padding(vertical = LessonRowVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LessonRowGap),
    ) {
        LessonBadge(lesson)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EText(
                text = lesson.title[s.lang],
                style = TextStyles.Body.copy(
                    fontWeight = if (lesson.current) FontWeight.Bold else FontWeight.Medium,
                ),
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(
                text = lessonSubline(lesson = lesson, strings = s),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
        if (lesson.current && lesson.state == LessonStatus.IN_PROGRESS) {
            EText(
                text = s["learn.study.unit.in_progress"],
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
    }
}

/** 课号圆点：完成式实心墨绿打勾，当前课朱红描边数字，未解锁显示锁。 */
@Composable
private fun LessonBadge(lesson: UnitLessonUi) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val done = lesson.state == LessonStatus.DONE
    val locked = lesson.state == LessonStatus.LOCKED
    val circle = Modifier.size(BadgeSize).clip(CircleShape)
    when {
        done -> Box(
            circle.background(t.colors.ok),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(
                icon = EIcons.Check,
                tint = t.colors.onBrand,
                size = BadgeGlyphSize,
                contentDescription = s["learn.study.unit.done"],
            )
        }
        locked -> Box(
            circle.border(BadgeBorder, t.colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(
                icon = EIcons.Lock,
                tint = t.colors.muted,
                size = BadgeGlyphSize,
                contentDescription = s["learn.study.unit.locked"],
            )
        }
        else -> Box(
            circle.border(BadgeBorder, if (lesson.current) t.colors.bad else t.colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            EText(
                text = lesson.order.toString(),
                style = TextStyles.Micro.copy(fontWeight = FontWeight.Bold),
                color = if (lesson.current) t.colors.bad else t.colors.muted,
                maxLines = 1,
            )
        }
    }
}

/**
 * 课行副行：完成显示学完日期，当前显示学到第几个环节，未解锁显示锁，其余显示预计时长。
 * 数据缺字段时退回一句状态，不画空行。
 */
internal fun lessonSubline(lesson: UnitLessonUi, strings: Strings): String = when {
    lesson.state == LessonStatus.DONE -> lesson.completedAtMs
        ?.let { strings.format("learn.study.unit.done_on", strings.formatDate(it)) }
        ?: strings["learn.study.unit.done"]
    lesson.state == LessonStatus.LOCKED -> strings["learn.study.unit.locked"]
    lesson.current && lesson.sectionsDone > 0 -> strings.format("learn.study.unit.progress", lesson.sectionsDone)
    lesson.current -> strings["learn.study.unit.not_started"]
    lesson.estMinutes > 0 -> strings.format("learn.study.unit.minutes", lesson.estMinutes)
    else -> ""
}

private val TodayRailWidth = 5.dp
private val StepHeight = 4.dp
private val StepGap = 4.dp
private val UnitHeaderLine = 1.5.dp
private val LessonRowVertical = 9.dp
private val LessonRowGap = 10.dp
private val BadgeSize = 26.dp
private val BadgeBorder = 1.5.dp
private val BadgeGlyphSize = 14.dp
