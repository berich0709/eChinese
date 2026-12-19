package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * 单元横幅（卡片 ①）：单元标题、课数、本单元生词数，颜色按单元序号轮换书封四色。
 * 右侧保留「单元要点」入口（[Route.UnitRoute]）；单元测验已删（后端没有单元测验）。
 */
@Composable
internal fun UnitBanner(unit: UnitRouteUi, courseId: String, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val color = when (bannerIndex(unit.order)) {
        0 -> t.colors.coverOchre
        1 -> t.colors.coverGreen
        2 -> t.colors.coverInk
        else -> t.colors.coverRed
    }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        background = color,
        borderColor = color,
        raised = true,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                EText(
                    text = unitKicker(unit, s),
                    style = TextStyles.Micro,
                    color = t.colors.onCover.copy(alpha = BannerKickerAlpha),
                    maxLines = 2,
                )
                EText(
                    text = unit.title[s.lang],
                    style = TextStyles.SerifTitle,
                    color = t.colors.onCover,
                    maxLines = 2,
                )
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(t.radii.sm))
                    .clickable(role = Role.Button) { nav.go(Route.UnitRoute(courseId, unit.unitId)) }
                    .padding(horizontal = t.spacing.xs, vertical = t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = s["learn.study.unit.guide"],
                    style = TextStyles.Small,
                    color = t.colors.onCover,
                    maxLines = 1,
                )
                EIcon(EIcons.ChevR, t.colors.onCover, size = BannerChevronSize)
            }
        }
    }
}

/**
 * 之字形路线上的一个圆钮（卡片 ②）：状态色（绿 / 琥珀金 / 灰）、本课第一个生词的字（没有生词取课名第一个字）、
 * 学完日期与课号课名。当前课只画圆钮，文字信息在紧跟其后的气泡里。
 */
@Composable
internal fun LessonRouteNode(node: LessonNodeUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val start = (maxWidth - RouteNodeWidth) * zigzagFraction(node.order)
        Column(
            Modifier
                .padding(start = start)
                .width(RouteNodeWidth)
                .clickable(role = Role.Button, onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LessonNodeButton(node)
            if (node.state == LessonRouteState.Done && node.completedAtMs != null) {
                EText(
                    text = s.format("learn.study.unit.done_on", s.formatDate(node.completedAtMs)),
                    modifier = Modifier.padding(top = t.spacing.xs),
                    style = TextStyles.Micro,
                    color = t.colors.ok,
                    maxLines = 2,
                    align = TextAlign.Center,
                )
            }
            if (node.state != LessonRouteState.Current) {
                EText(
                    text = s.format("learn.study.lesson.label", node.order),
                    modifier = Modifier.padding(top = if (node.state == LessonRouteState.Done) 2.dp else t.spacing.xs),
                    style = TextStyles.Micro,
                    color = t.colors.ink,
                    maxLines = 1,
                    align = TextAlign.Center,
                )
                EText(
                    text = node.title[s.lang],
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    maxLines = 2,
                    align = TextAlign.Center,
                )
            }
        }
    }
}

/** 圆钮：带 3dp 立体底边（规范第 2 节），宋体字。 */
@Composable
private fun LessonNodeButton(node: LessonNodeUi) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val face = when (node.state) {
        LessonRouteState.Done -> t.colors.ok
        LessonRouteState.Current -> t.colors.gold
        LessonRouteState.Todo -> t.colors.lock
    }
    val lip = when (node.state) {
        LessonRouteState.Done -> t.colors.okDark
        LessonRouteState.Current -> t.colors.goldDark
        LessonRouteState.Todo -> t.colors.lockDark
    }
    val content = when (node.state) {
        LessonRouteState.Done, LessonRouteState.Current -> t.colors.onBrand
        LessonRouteState.Todo -> t.colors.muted
    }
    Box(
        Modifier.width(NodeFaceSize).height(NodeFaceSize + NodeLipHeight),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier
                .size(NodeFaceSize)
                .offset(y = NodeLipHeight)
                .clip(CircleShape)
                .background(lip),
        )
        Box(
            Modifier.size(NodeFaceSize).clip(CircleShape).background(face),
            contentAlignment = Alignment.Center,
        ) {
            EText(
                text = lessonNodeChar(node, s.lang),
                style = TextStyles.HanziS,
                color = content,
                maxLines = 1,
            )
        }
    }
}

/**
 * 当前课气泡（卡片 ③，自动展开在当前钮下方）：眉标（第几课、学到哪一环 / 本课环节）、课名、
 * 学习目标（最多 2 条）、生词（前 4 个 + 「+N」）、环节进度、主按钮开始 / 继续。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LessonBubbleCard(bubble: LessonBubbleUi, courseId: String, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    val goals = bubble.goals.filter { it[lang].isNotBlank() }.take(BubbleGoalLimit)
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(
                text = bubbleKicker(bubble, s),
                style = TextStyles.Micro,
                color = t.colors.goldDark,
                maxLines = 2,
            )
            EText(
                text = bubble.title[lang],
                style = TextStyles.SerifTitle,
                color = t.colors.ink,
                maxLines = 2,
            )
            if (goals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    goals.forEach { goal ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                        ) {
                            Box(
                                Modifier
                                    .padding(top = BulletTop)
                                    .size(BulletSize)
                                    .clip(CircleShape)
                                    .background(t.colors.gold),
                            )
                            EText(
                                text = goal[lang],
                                style = TextStyles.Small,
                                color = t.colors.ink,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
            if (bubble.words.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    bubble.words.forEach { word -> BubbleWordChip(word) }
                    if (bubble.moreWords > 0) {
                        EText(
                            text = s.format("learn.study.bubble.more", bubble.moreWords),
                            modifier = Modifier.padding(top = BubbleMoreTop),
                            style = TextStyles.Small,
                            color = t.colors.muted,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (bubble.sections.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    bubble.sections.forEach { section ->
                        BubbleSectionPill(section, Modifier.weight(1f))
                    }
                }
            }
            PrimaryButton(
                text = bubbleActionLabel(bubble.action, s),
                onClick = { nav.go(Route.CourseLessonRoute(courseId, bubble.lessonId)) },
                modifier = Modifier.padding(top = t.spacing.xs),
            )
        }
    }
}

@Composable
private fun BubbleWordChip(text: String) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.xs)
    Box(
        Modifier
            .clip(shape)
            .background(t.colors.bg, shape)
            .border(1.dp, t.colors.line, shape)
            .padding(horizontal = t.spacing.sm, vertical = 1.dp),
    ) {
        EText(text = text, style = TextStyles.SerifSmall, color = t.colors.ink, maxLines = 1)
    }
}

@Composable
private fun BubbleSectionPill(section: LessonBubbleSectionUi, modifier: Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.xs)
    val background = when {
        section.done -> t.colors.okBg
        section.current -> t.colors.goldSoft
        else -> t.colors.bg
    }
    val content = when {
        section.done -> t.colors.okDark
        section.current -> t.colors.goldDark
        else -> t.colors.muted
    }
    Box(
        modifier
            .clip(shape)
            .background(background, shape)
            .border(1.dp, if (section.current) t.colors.gold else t.colors.line, shape)
            .padding(horizontal = 2.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = sectionTitle(section.title, s),
            style = TextStyles.Micro,
            color = content,
            align = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** 书封四色按单元序号轮换：第 1 单元赭、第 2 单元绿、第 3 单元墨、第 4 单元朱。 */
private fun bannerIndex(order: Int): Int = (((order - 1) % 4) + 4) % 4

/** 之字形偏移（0..1 的起始比例），按课序号轮换四个落点。 */
private fun zigzagFraction(order: Int): Float = when ((((order - 1) % 4) + 4) % 4) {
    0 -> 0.10f
    1 -> 0.48f
    2 -> 0.22f
    else -> 0.58f
}

private val NodeFaceSize = 58.dp
private val NodeLipHeight = 3.dp
private val RouteNodeWidth = 140.dp
private val BulletSize = 4.dp
private val BulletTop = 6.dp
private val BubbleMoreTop = 3.dp
private val BannerChevronSize = 16.dp
private const val BannerKickerAlpha = 0.85f
private const val BubbleGoalLimit = 2
