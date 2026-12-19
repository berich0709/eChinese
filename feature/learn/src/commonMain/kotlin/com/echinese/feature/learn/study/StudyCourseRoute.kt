package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * 学习目的标签（卡片 ⑤b / ⓪C）：一行「学习目的：主目的 ▾」，点开现有的学习目的面板（[Route.PurposeRoute]）。
 * 保存后 Goal.purposes 变化，学习页按新目的换课；面板本身在 feature:profile 的 ScreenEntry 里。
 */
@Composable
internal fun PurposeRow(state: StudyHomeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.pill)
    Row(
        Modifier
            .clip(shape)
            .background(t.colors.brandSoft, shape)
            .clickable(
                role = Role.Button,
                onClickLabel = s["learn.study.purpose.switch"],
            ) { nav.go(Route.PurposeRoute) }
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(
            text = s.format(
                "learn.study.purpose.selected",
                s["learn.study.purpose.title"],
                purposeLabel(state.primaryPurpose, s),
            ),
            style = TextStyles.Small,
            color = t.colors.brandInk,
            maxLines = 1,
        )
        EIcon(EIcons.ChevD, t.colors.brandInk, size = PurposeChevronSize, contentDescription = null)
    }
}

/**
 * ⓪E：主目的下没有课程时，在考级路线上方放一行提示 + 唯一的按钮「换学习目的」。
 * 不改 Goal，课程内容按考级课显示（模型已经解析成考级课程）。
 */
@Composable
internal fun PurposeFallbackHint(primaryPurpose: String, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.md,
        padding = PaddingValues(t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(
                text = s.format("learn.study.purpose.fallback", purposeLabel(primaryPurpose, s)),
                style = TextStyles.Small,
                color = t.colors.ink,
            )
            SmallButton(
                text = s["learn.study.purpose.switch"],
                onClick = { nav.go(Route.PurposeRoute) },
                primary = true,
            )
        }
    }
}

/** 该目的下的全部课程按级别排成一条横向路线（卡片 ⑤b）。 */
@Composable
internal fun CourseRouteRow(route: List<CourseRouteUi>, onSelectCourse: (String) -> Unit) {
    val t = LocalTokens.current
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        items(route, key = { it.courseId }) { node ->
            CourseRouteChip(node = node, onClick = { onSelectCourse(node.courseId) })
        }
    }
}

/** 一门课的小节点「HSK 1」：学完绿、当前琥珀金、没开始灰（tokens 的 lock）。 */
@Composable
private fun CourseRouteChip(node: CourseRouteUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.pill)
    val face = when (node.state) {
        CourseRouteState.Done -> t.colors.ok
        CourseRouteState.Current -> t.colors.gold
        CourseRouteState.Todo -> t.colors.lock
    }
    val label = when (node.state) {
        CourseRouteState.Done, CourseRouteState.Current -> t.colors.onBrand
        CourseRouteState.Todo -> t.colors.muted
    }
    Box(
        Modifier
            .clip(shape)
            .background(face, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.xs),
    ) {
        EText(
            text = s.format("learn.study.goal.level", node.level),
            style = TextStyles.Small,
            color = label,
            maxLines = 1,
        )
    }
}

private val PurposeChevronSize = 14.dp
