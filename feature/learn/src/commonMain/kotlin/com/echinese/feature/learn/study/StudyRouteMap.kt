package com.echinese.feature.learn.study

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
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
 * 单元章节卡（Figma v6 温瓷重构版）：
 * 柔和瓷白抬升卡 + 语义徽标（已完成绿 / 进行中金）+ 宋体单元名 + 右侧「要点 ›」导学入口。
 */
@Composable
internal fun UnitBanner(unit: UnitRouteUi, courseId: String, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        raised = true,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    StatusBadge(
                        text = unitKicker(unit, s),
                        tone = if (unit.done) BadgeTone.Ok else BadgeTone.Gold,
                    )
                }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(t.radii.pill))
                        .background(t.colors.brandSoft)
                        .clickable(role = Role.Button) { nav.go(Route.UnitRoute(courseId, unit.unitId)) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    EText(
                        text = s["learn.study.unit.guide"],
                        style = TextStyles.Micro,
                        color = t.colors.brandInk,
                        maxLines = 1,
                    )
                    EIcon(EIcons.ChevR, t.colors.brandInk, size = BannerChevronSize)
                }
            }
            EText(
                text = unit.title[s.lang],
                style = TextStyles.SerifTitle,
                color = t.colors.ink,
                maxLines = 2,
            )
        }
    }
}

/**
 * 温瓷 S 形学习路径节点：
 * 底层绘制虚线连接轨道，上方呈现圆钮（已完成玉绿 / 当前主色光环 + 3dp 立体底边 / 待学温瓷白）与课号课名。
 */
@Composable
internal fun LessonRouteNode(node: LessonNodeUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val trackColor = if (node.state == LessonRouteState.Done) t.colors.ok.copy(alpha = 0.55f) else t.colors.line
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val currentFrac = zigzagFraction(node.order)
        val nextFrac = zigzagFraction(node.order + 1)
        val start = (maxWidth - RouteNodeWidth) * currentFrac
        // 背景路径连接虚线（把离散圆钮串联为连续的 S 形学习路径）
        Canvas(Modifier.fillMaxWidth().height(PathTrackHeight)) {
            val nodeWidthPx = RouteNodeWidth.toPx()
            val usable = (size.width - nodeWidthPx).coerceAtLeast(0f)
            val x1 = usable * currentFrac + nodeWidthPx / 2f
            val x2 = usable * nextFrac + nodeWidthPx / 2f
            drawLine(
                color = trackColor,
                start = Offset(x1, NodeFaceSize.toPx() / 2f),
                end = Offset(x2, size.height),
                strokeWidth = 2.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
            )
        }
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
                    color = t.colors.okDark,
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

/** 圆钮：已完成玉绿 + 右下勾徽；当前课青花主色 + 柔光环 + 3dp 立体底边；待解锁温瓷白描边。 */
@Composable
private fun LessonNodeButton(node: LessonNodeUi) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val face = when (node.state) {
        LessonRouteState.Done -> t.colors.ok
        LessonRouteState.Current -> t.colors.brand
        LessonRouteState.Todo -> t.colors.card
    }
    val lip = when (node.state) {
        LessonRouteState.Done -> t.colors.okDark
        LessonRouteState.Current -> t.colors.brandDark
        LessonRouteState.Todo -> t.colors.line
    }
    val content = when (node.state) {
        LessonRouteState.Done, LessonRouteState.Current -> t.colors.onBrand
        LessonRouteState.Todo -> t.colors.muted
    }
    val haloModifier = if (node.state == LessonRouteState.Current) {
        Modifier
            .clip(CircleShape)
            .background(t.colors.brandSoft)
            .padding(6.dp)
    } else {
        Modifier
    }
    Box(haloModifier, contentAlignment = Alignment.Center) {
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
                Modifier
                    .size(NodeFaceSize)
                    .clip(CircleShape)
                    .background(face)
                    .then(
                        if (node.state == LessonRouteState.Todo) {
                            Modifier.border(1.5.dp, t.colors.line, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                EText(
                    text = lessonNodeChar(node, s.lang),
                    style = TextStyles.HanziS,
                    color = content,
                    maxLines = 1,
                )
            }
            if (node.state == LessonRouteState.Done) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(t.colors.card)
                        .border(1.5.dp, t.colors.ok, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(EIcons.Check, t.colors.okDark, size = 12.dp)
                }
            }
        }
    }
}

/**
 * 当前课悬浮行动卡（紧跟在当前节点下方）：
 * 温瓷抬升白卡 + 主色细描边 + 语义徽标眉标 + 课名 + 核心生词胶囊 + 环节条 + 3D 主按钮。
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
        raised = true,
        borderColor = t.colors.brand.copy(alpha = 0.45f),
        radius = t.radii.xl,
        padding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusBadge(text = bubbleKicker(bubble, s), tone = BadgeTone.Brand)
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
                                color = t.colors.ink2,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
            if (bubble.words.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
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
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun BubbleWordChip(text: String) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.sm)
    Box(
        Modifier
            .clip(shape)
            .background(t.colors.bg, shape)
            .border(1.dp, t.colors.line, shape)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        EText(text = text, style = TextStyles.SerifSmall, color = t.colors.ink, maxLines = 1)
    }
}

@Composable
private fun BubbleSectionPill(section: LessonBubbleSectionUi, modifier: Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.sm)
    val background = when {
        section.done -> t.colors.okBg
        section.current -> t.colors.brandSoft
        else -> t.colors.bg
    }
    val content = when {
        section.done -> t.colors.okDark
        section.current -> t.colors.brandInk
        else -> t.colors.muted
    }
    Box(
        modifier
            .clip(shape)
            .background(background, shape)
            .border(1.dp, if (section.current) t.colors.brand else t.colors.line, shape)
            .padding(horizontal = 4.dp, vertical = 3.dp),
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

/** 之字形偏移（0..1 的起始比例），按课序号轮换四个落点。 */
private fun zigzagFraction(order: Int): Float = when ((((order - 1) % 4) + 4) % 4) {
    0 -> 0.14f
    1 -> 0.56f
    2 -> 0.24f
    else -> 0.50f
}

private val NodeFaceSize = 58.dp
private val NodeLipHeight = 3.dp
private val RouteNodeWidth = 140.dp
private val PathTrackHeight = 96.dp
private val BulletSize = 5.dp
private val BulletTop = 6.dp
private val BubbleMoreTop = 4.dp
private val BannerChevronSize = 14.dp
private const val BubbleGoalLimit = 2
