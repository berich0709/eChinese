package com.echinese.feature.learn.lessonpage

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.feature.learn.lesson.CourseLoadingReveal
import com.echinese.feature.learn.study.sectionIcon

/**
 * P08 课页：头图（场景 + 课名 + 预计时长）、「本课学什么」（新词 / 语法标签）、本课的环节卡、
 * 「掌握 x / y」与底部主按钮。整页只读 [CourseLessonUiState]；点击只回调，导航与播放都在 [CourseLessonEntry]。
 */
@Composable
internal fun CourseLessonScreen(
    state: CourseLessonUiState,
    onBack: () -> Unit,
    onSection: (String) -> Unit,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    onPoint: (String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        CourseLessonTopBar(
            title = courseLessonTitle(state, s),
            backLabel = s["learn.lessonpage.back"],
            onBack = onBack,
        )
        // 数据没回来时先画本地骨架（PF-1 ①）；超过 400ms 才叠加写字（PF-3 ⑤）。
        CourseLoadingReveal(
            loaded = state.loaded,
            modifier = Modifier.weight(1f),
            skeleton = { CourseLessonLoadingSkeleton(Modifier.fillMaxSize()) },
        ) {
            if (state.missing) {
                CourseLessonEmpty(s["learn.lessonpage.missing"], Modifier.fillMaxSize())
            } else {
                Column(Modifier.fillMaxSize()) {
                    CourseLessonBody(state, Modifier.weight(1f), onSection, onPoint)
                    CourseLessonBottom(state.action, onPrimary, onSecondary)
                }
            }
        }
    }
}

/** 顶栏标题：优先「第 4 课」，没有 order 时用课名。 */
internal fun courseLessonTitle(state: CourseLessonUiState, strings: Strings): String =
    if (state.order > 0) {
        strings.format("learn.lessonpage.lesson", state.order)
    } else {
        state.title[strings.lang].ifBlank { strings["learn.lessonpage.learn"] }
    }

@Composable
private fun CourseLessonTopBar(title: String, backLabel: String, onBack: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = t.spacing.sm, end = t.spacing.page, top = t.spacing.xs, bottom = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = backLabel, onClick = onBack)
        EText(
            text = title,
            modifier = Modifier.weight(1f).padding(start = t.spacing.xs),
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun CourseLessonBody(
    state: CourseLessonUiState,
    modifier: Modifier,
    onSection: (String) -> Unit,
    onPoint: (String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.sm,
            bottom = t.spacing.lg,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        item(key = "hero") { CourseHero(state) }
        item(key = "learn_title") {
            EText(
                text = s["learn.lessonpage.learn"],
                modifier = Modifier.padding(top = t.spacing.md),
                style = TextStyles.H2,
                color = t.colors.ink,
                maxLines = 1,
            )
        }
        item(key = "learn_card") { CourseLearnCard(state, onPoint) }
        item(key = "sections") { CourseSectionList(state.sections, onSection) }
    }
}

/** 头图：品牌绿底、课名、场景、预计时长与「掌握 x / y」。 */
@Composable
private fun CourseHero(state: CourseLessonUiState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    val scene = state.scene[lang]
    ECard(
        modifier = Modifier.fillMaxWidth(),
        background = t.colors.brand,
        borderColor = t.colors.brand,
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column {
            EText(
                text = state.title[lang].ifBlank { s["learn.lessonpage.learn"] },
                style = TextStyles.H1,
                color = t.colors.onBrand,
                maxLines = 2,
            )
            if (scene.isNotBlank()) {
                EText(
                    text = scene,
                    modifier = Modifier.padding(top = t.spacing.xs),
                    style = TextStyles.Body,
                    color = t.colors.onBrand.copy(alpha = 0.85f),
                    maxLines = 3,
                )
            }
            val meta = heroMeta(state, s)
            if (meta.isNotBlank()) {
                EText(
                    text = meta,
                    modifier = Modifier.padding(top = t.spacing.sm),
                    style = TextStyles.Small,
                    color = t.colors.onBrand.copy(alpha = 0.9f),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 头图第二行：「约 25 分钟 · 掌握 3 / 8」；有考点但一条掌握状态都查不到时显示「本课 N 个生词」，
 * 没有考点时不显示掌握数字；只有预计时长就只显示时长，都没有时返回空串（不画这一行）。
 */
internal fun heroMeta(state: CourseLessonUiState, strings: Strings): String = when {
    state.estMinutes > 0 && state.pointCount > 0 && state.masteryKnown ->
        strings.format("learn.lessonpage.meta", state.estMinutes, state.mastered, state.pointCount)
    state.estMinutes > 0 && state.pointCount > 0 ->
        strings.format("learn.lessonpage.meta_words", state.estMinutes, state.pointCount)
    state.estMinutes > 0 -> strings.format("learn.lessonpage.minutes", state.estMinutes)
    state.pointCount > 0 && state.masteryKnown ->
        strings.format("learn.lessonpage.mastery", state.mastered, state.pointCount)
    state.pointCount > 0 -> strings.format("learn.lessonpage.words", state.pointCount)
    else -> ""
}

/** 「本课学什么」：词标签（汉字 + 拼音，可点去词条）、汉字标签（不是本课单字词的字）与语法标签。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseLearnCard(state: CourseLessonUiState, onPoint: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column {
            if (state.words.isEmpty() && state.chars.isEmpty() && state.grammar.isEmpty()) {
                EText(
                    text = s["learn.lessonpage.no_points"],
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
                return@Column
            }
            if (state.words.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    state.words.forEach { point ->
                        Chip(
                            text = pointLabel(point, s.lang),
                            tone = ChipTone.Brand,
                            onClick = { onPoint(point.id) },
                        )
                    }
                }
            }
            if (state.chars.isNotEmpty()) {
                EText(
                    text = s["learn.lessonpage.hanzi"],
                    modifier = Modifier.padding(top = t.spacing.md),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    state.chars.forEach { point ->
                        Chip(
                            text = pointLabel(point, s.lang),
                            tone = ChipTone.Grey,
                            onClick = { onPoint(point.id) },
                        )
                    }
                }
            }
            if (state.grammar.isNotEmpty()) {
                EText(
                    text = s["learn.lessonpage.grammar"],
                    modifier = Modifier.padding(top = t.spacing.md),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    state.grammar.forEach { point ->
                        Chip(text = pointLabel(point, s.lang), tone = ChipTone.Prem)
                    }
                }
            }
        }
    }
}

/** 环节卡：图标、名称、summary、题数 / 分钟、完成 ✓ / 进行中；整行点击进入该环节。 */
@Composable
private fun CourseSectionList(sections: List<CourseSectionUi>, onSection: (String) -> Unit) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.xs),
    ) {
        Column {
            sections.forEachIndexed { index, section ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
                }
                SectionRow(section, onSection)
            }
        }
    }
}

@Composable
private fun SectionRow(section: CourseSectionUi, onSection: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.sm))
            .clickable(role = Role.Button) { onSection(section.kind) }
            .padding(vertical = t.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(t.radii.md))
                .background(t.colors.bg),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(sectionIcon(section.kind), t.colors.brand, size = 22.dp)
        }
        Column(Modifier.weight(1f)) {
            EText(
                text = sectionLabel(section, s),
                style = TextStyles.Title,
                color = t.colors.ink,
                maxLines = 1,
            )
            // 后端课程的环节标题已经是上面那行标签，不再重复显示 summary；本地演示课的环节才有副标题。
            val summary = section.summary[s.lang]
            if (summary.isNotBlank() && hasSectionLabel(section.kind, s)) {
                EText(
                    text = summary,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
            val meta = sectionMeta(section, s)
            if (meta.isNotBlank()) {
                EText(
                    text = meta,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
        when {
            section.done -> EIcon(
                EIcons.Check,
                t.colors.ok,
                size = 18.dp,
                contentDescription = s["learn.lessonpage.done"],
            )
            section.current -> EText(
                text = s["learn.lessonpage.in_progress"],
                style = TextStyles.Micro,
                color = t.colors.goldDark,
                maxLines = 1,
            )
        }
    }
}

/** 环节名：已知的固定五种用文案表；后端课程的 se_ id 用大纲里的环节标题，标题缺失时用通用「环节」。 */
internal fun sectionLabel(kind: String, summary: LocalizedText, strings: Strings): String {
    if (hasSectionLabel(kind, strings)) return strings["learn.lessonpage.section.$kind"]
    return summary[strings.lang].ifBlank { strings["learn.lessonpage.section.other"] }
}

/** kind 是否有固定的界面文案（本地演示课的五个环节）；后端 se_ id 返回 false。 */
internal fun hasSectionLabel(kind: String, strings: Strings): Boolean {
    val key = "learn.lessonpage.section.$kind"
    return strings[key] != key
}

internal fun sectionLabel(section: CourseSectionUi, strings: Strings): String =
    sectionLabel(section.kind, section.summary, strings)

/** 环节第二行的「N 题 · 约 M 分钟」；都缺时返回空串（不显示这一行）。 */
internal fun sectionMeta(section: CourseSectionUi, strings: Strings): String = when {
    section.itemCount > 0 && section.estMinutes > 0 ->
        strings.format("learn.lessonpage.items_minutes", section.itemCount, section.estMinutes)
    section.itemCount > 0 -> strings.format("learn.lessonpage.items", section.itemCount)
    section.estMinutes > 0 -> strings.format("learn.lessonpage.minutes", section.estMinutes)
    else -> ""
}

/** 词标签「菜单 càidān」；语法标签显示标题（缺失时用 pattern）；内容全空时退回 id。 */
internal fun pointLabel(point: CoursePointUi, lang: LangCode): String = if (point.grammar) {
    point.title[lang].ifBlank { point.pattern }.ifBlank { point.id }
} else {
    val word = point.hanzi.ifBlank { point.title[lang] }.ifBlank { point.id }
    if (point.pinyin.isBlank()) word else "$word ${point.pinyin}"
}
