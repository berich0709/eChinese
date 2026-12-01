package com.echinese.feature.exam.prep

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.course.PlayIds

/**
 * P22 分项练习：头部说明、听 / 读 / 写三组题型（名称、题数、正确率）、每组底部的「整套练习」。
 *
 * 整页只读 [DrillsUiState]；点击只调 [Navigator]：题型 → LessonRoute(courseId, PlayIds.NODE,
 * PlayIds.items("drill:<qtypeId>", 该题型分项卷的题))，整套 → LessonRoute(courseId, PlayIds.NODE,
 * PlayIds.items("drill:<part>", 该部分所有分项卷的题))。
 */
@Composable
internal fun DrillsScreen(state: DrillsUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        PrepTopBar(title = s["exam.prep.drills_title"], backLabel = s["exam.prep.back"], onBack = nav::back)
        when {
            !state.loaded -> Unit
            !state.hasContent -> DrillsEmpty(Modifier.weight(1f))
            else -> DrillsList(state, nav, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DrillsList(state: DrillsUiState, nav: Navigator, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.xs,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
    ) {
        items(state.parts, key = { it.part }) { part ->
            DrillPartSection(part, state.courseId, nav)
        }
        item(key = "tip") {
            EText(
                text = s.format("exam.prep.drill_tip", state.level),
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.muted,
            )
        }
    }
}

/** 一个部分：图标 + 名称 + 可练题数，下面每行一个题型，最后是整套练习。 */
@Composable
private fun DrillPartSection(part: DrillPartUi, courseId: String, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            IconBlock(partIcon(part.part), partTint(part.part), partBackground(part.part))
            Column(Modifier.weight(1f)) {
                EText(
                    text = partLabel(part.part, s),
                    style = TextStyles.H2,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(
                    text = s.format("exam.prep.drill_part_meta", part.questionCount),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
        part.qtypes.forEachIndexed { index, qtype ->
            DrillQtypeRow(
                number = index + 1,
                qtype = qtype,
                onClick = {
                    val playId = drillPlayId(courseId, qtype) ?: return@DrillQtypeRow
                    nav.go(Route.LessonRoute(courseId, PlayIds.NODE, playId))
                },
            )
        }
        if (part.wholeSetEnabled) {
            LineButton(
                text = s["exam.prep.drill_whole"],
                onClick = {
                    val playId = drillWholePlayId(courseId, part) ?: return@LineButton
                    nav.go(Route.LessonRoute(courseId, PlayIds.NODE, playId))
                },
            )
        }
    }
}

/** 一行题型：序号、名称、题数与正确率、右侧状态胶囊（练 / 最弱 / 未练）。 */
@Composable
private fun DrillQtypeRow(number: Int, qtype: DrillQtypeUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (qtype.enabled) onClick else null,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            DrillIndex(number)
            Column(Modifier.weight(1f)) {
                EText(
                    text = qtype.name[s.lang].ifBlank { qtype.qtypeId },
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 2,
                )
                EText(
                    text = drillQtypeMeta(qtype, s),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
            DrillQtypeBadge(qtype, s)
        }
    }
}

@Composable
private fun DrillQtypeBadge(qtype: DrillQtypeUi, strings: Strings) {
    when {
        !qtype.enabled -> Chip(text = strings["exam.prep.drill_unavailable"], tone = ChipTone.Grey)
        qtype.weakest -> Chip(text = strings["exam.prep.drill_weakest"], tone = ChipTone.Prem)
        else -> Chip(text = strings["exam.prep.drill_action"], tone = ChipTone.Brand)
    }
}

/** 序号圆牌（原型 P22 每行左侧的 1 / 2 / 3）。 */
@Composable
private fun DrillIndex(number: Int) {
    val t = LocalTokens.current
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(t.colors.bg),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = number.toString(),
            style = TextStyles.Title,
            color = t.colors.ink2,
            maxLines = 1,
        )
    }
}

@Composable
private fun DrillsEmpty(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(modifier.fillMaxWidth().padding(horizontal = t.spacing.page), contentAlignment = Alignment.Center) {
        EText(
            text = s["exam.prep.drill_empty"],
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    }
}

/** 一行题型的说明：「6 题 · 41%」；没有正确率时「6 题 · 未练」。题数取该题型分项卷里的题。 */
internal fun drillQtypeMeta(qtype: DrillQtypeUi, strings: Strings): String {
    val count = qtype.itemCount
    val percent = qtype.ratePercent
    return when {
        // 题数为 0 时没有可练的题，正确率再高也没有意义：只显示题数（Z-1）。
        count <= 0 -> strings.format("exam.prep.drill_qtype_count", count)
        percent == null -> strings.format("exam.prep.drill_qtype_untrained", count)
        else -> strings.format("exam.prep.drill_qtype_meta", count, percent)
    }
}
