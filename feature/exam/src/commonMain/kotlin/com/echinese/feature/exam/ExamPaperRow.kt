package com.echinese.feature.exam

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator

/** 整卷模考行：等级方块 + 标题 / 成绩或题数 + 右侧免费 / Premium 胶囊。 */
@Composable
internal fun ExamPaperRow(
    paper: ExamPaperUi,
    totalMax: Int,
    lang: LangCode,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LevelBadge(paper.summary.level)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(paper.summary.title[lang], style = TextStyles.Title, maxLines = 1)
                EText(
                    text = paperSubtitle(paper, totalMax, strings),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
            PaperChip(paper.state)
        }
    }
}

/** 等级方块（原型 .ei）：42dp、examSoft 底、exam2 字，HSK / 4 分两行。 */
@Composable
private fun LevelBadge(level: String?) {
    val t = LocalTokens.current
    Column(
        Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(t.radii.md))
            .background(t.colors.examSoft),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        levelLines(level).forEach { line ->
            EText(
                line,
                style = TextStyles.Small.copy(fontWeight = FontWeight.ExtraBold),
                color = t.colors.exam2,
                maxLines = 1,
            )
        }
    }
}

/** 右侧胶囊：免费 / 已拥有 / Premium（带锁）。 */
@Composable
private fun PaperChip(state: PaperRowState) {
    val strings = LocalStrings.current
    when (state) {
        PaperRowState.Completed, PaperRowState.Free -> Chip(strings["exam.free"], tone = ChipTone.Free)
        PaperRowState.Owned -> Chip(strings["exam.owned"], tone = ChipTone.Brand)
        is PaperRowState.Locked -> Chip(strings["exam.premium"], tone = ChipTone.Prem, icon = EIcons.Lock)
    }
}

/** 分部练三格：中文大字 + 当前语言名 + 练习模式。 */
@Composable
internal fun SectionTiles(papers: List<ExamPaperUi>, lang: LangCode, nav: Navigator) {
    if (papers.isEmpty()) return
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        papers.take(3).forEach { paper ->
            Box(Modifier.weight(1f)) {
                SectionTile(paper, lang, onClick = { nav.go(paper.route()) })
            }
        }
    }
}

@Composable
private fun SectionTile(paper: ExamPaperUi, lang: LangCode, onClick: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.sm, vertical = t.spacing.md),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val hanzi = paper.summary.title[Langs.ZH]
            if (hanzi.isNotBlank()) {
                EText(hanzi, style = TextStyles.HanziS, color = t.colors.exam2, maxLines = 1)
            }
            EText(
                text = paper.summary.title[lang],
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Small.copy(fontWeight = FontWeight.ExtraBold),
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(
                text = strings["exam.practice_mode"],
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Micro,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
    }
}

/** 定级测试入口卡。作答页由 K-04 实现，本卡只负责跳转。 */
@Composable
internal fun PlacementCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(t.radii.md))
                    .background(t.colors.examSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Target, t.colors.exam2)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(strings["exam.placement"], style = TextStyles.Title)
                EText(strings["exam.placement_meta"], style = TextStyles.Small, color = t.colors.muted)
            }
            EIcon(EIcons.ChevR, t.colors.muted)
        }
    }
}

/**
 * 错题本入口行（内容从练习 Tab 归位到考试 Tab）：红色错误图标 + 「错题本」+ 题数 → 复习页（source = wrong）。
 * 样式与定级测试入口卡一致（42dp 图标方块 + 标题 / 副标题 + 右侧箭头）。
 */
@Composable
internal fun WrongBookRow(count: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(t.radii.md))
                    .background(t.colors.badBg),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.X, t.colors.bad)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(strings["exam.wrongbook"], style = TextStyles.Title)
                EText(
                    text = strings.format("exam.wrongbook_count", count),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
            }
            EIcon(EIcons.ChevR, t.colors.muted)
        }
    }
}

/**
 * 最近成绩行：成绩方块 + 等级 · 试卷名 + 距今天数。
 * 成绩报告需要 attemptId，当前 [com.echinese.core.model.exam.PaperSummary] 没有这个字段，所以本行只展示不可点。
 */
@Composable
internal fun RecentResultRow(paper: ExamPaperUi, nowMs: Long, lang: LangCode, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val summary = paper.summary
    val score = summary.lastScore ?: 0
    ECard(
        modifier = modifier.fillMaxWidth(),
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScoreBadge(score, summary.lastPassed)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                val title = listOfNotNull(summary.level, summary.title[lang])
                    .filter { it.isNotBlank() }
                    .joinToString(TITLE_SEPARATOR)
                EText(title, style = TextStyles.Title, maxLines = 1)
                val relative = summary.lastAtMs?.let { formatDaysAgo(daysAgo(it, nowMs), strings) }
                if (relative != null) {
                    EText(relative, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
                }
            }
        }
    }
}

/** 成绩方块：通过绿、未通过红、没有结论时用考试蓝。 */
@Composable
private fun ScoreBadge(score: Int, passed: Boolean?) {
    val t = LocalTokens.current
    val background = when (passed) {
        true -> t.colors.okBg
        false -> t.colors.badBg
        null -> t.colors.examSoft
    }
    val content = when (passed) {
        true -> t.colors.okDark
        false -> t.colors.badDark
        null -> t.colors.exam2
    }
    Box(
        Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(t.radii.md))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        EText(score.toString(), style = TextStyles.Title, color = content, maxLines = 1)
    }
}

private const val TITLE_SEPARATOR = " · "
