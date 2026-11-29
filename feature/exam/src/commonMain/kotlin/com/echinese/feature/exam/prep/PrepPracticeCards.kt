package com.echinese.feature.exam.prep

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
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * 备考首页（P20）的分项练习入口、模考列表与模考提示。
 * 颜色、圆角、字号只从 LocalTokens / TextStyles 取；文案只从 LocalStrings 取。
 */

/** 分项练习三张卡：图标、分项名、该部分 0–100 分；点任意一张去 P22（DrillsRoute）。 */
@Composable
internal fun DrillCards(parts: List<PartUi>, onOpen: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
        parts.forEach { part ->
            ECard(
                modifier = Modifier.weight(1f),
                onClick = onOpen,
                radius = t.radii.xl,
                padding = PaddingValues(horizontal = t.spacing.xs, vertical = t.spacing.md),
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    IconBlock(partIcon(part.part), partTint(part.part), partBackground(part.part))
                    EText(
                        text = partLabel(part.part, s),
                        modifier = Modifier.padding(top = t.spacing.xs),
                        style = TextStyles.Title,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    EText(
                        text = s.format("exam.prep.score_of", formatScore(part.score), 100),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 模考标题行：右边显示最近一次成绩，或「还没做过」（原型 .h3 行）。 */
@Composable
internal fun MockHeader(mocks: List<MockPaperUi>, strings: Strings) {
    val t = LocalTokens.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        EText(
            text = strings["exam.prep.mock_title"],
            modifier = Modifier.weight(1f),
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        if (mocks.isNotEmpty()) {
            val latest = mocks.filter { it.taken }.maxByOrNull { it.lastAtMs ?: 0L }
            val text = latest?.lastScore?.let { score ->
                strings.format("exam.prep.mock_last_short", formatScore(score))
            } ?: strings["exam.prep.mock_not_taken"]
            EText(text = text, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
        }
    }
}

/** 做过的卷才有「看报告」入口（要有上次分数和交卷时间）；没做过的卷只能整行点进去开考。 */
internal fun showReport(mock: MockPaperUi): Boolean = mock.taken

/** 模考列表卡：每行标题 + 上次成绩 / 题数与时长；点一行去对应模考卷，做过的卷可点「看报告」。 */
@Composable
internal fun MockListCard(mocks: List<MockPaperUi>, onOpen: (String) -> Unit, onReport: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.xs),
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (mocks.isEmpty()) {
                EText(
                    text = s["exam.prep.mock_not_taken"],
                    modifier = Modifier.padding(vertical = t.spacing.md),
                    style = TextStyles.Body,
                    color = t.colors.muted,
                )
            } else {
                mocks.forEachIndexed { index, mock ->
                    if (index > 0) Divider()
                    MockRow(mock, onOpen, onReport)
                }
            }
        }
    }
}

@Composable
private fun MockRow(mock: MockPaperUi, onOpen: (String) -> Unit, onReport: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.md))
            .clickable(role = Role.Button) { onOpen(mock.id) }
            .padding(vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        IconBlock(EIcons.Exam, t.colors.brandInk, t.colors.brandSoft)
        Column(Modifier.weight(1f)) {
            EText(
                text = mock.title[s.lang].ifBlank { mock.id },
                style = TextStyles.Title,
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(
                text = mockSubtitle(mock, s),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 2,
            )
        }
        if (showReport(mock)) {
            Chip(
                text = s["exam.prep.mock_report"],
                tone = ChipTone.Brand,
                onClick = { onReport(mock.id) },
            )
        }
        EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
    }
}

@Composable
private fun Divider() {
    val t = LocalTokens.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
}

/** 考前 4 周内的模考节奏提示（原型 .tip：浅底、小字）。 */
@Composable
internal fun MockTip(text: String) {
    val t = LocalTokens.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.sm))
            .background(t.colors.bg)
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.sm),
    ) {
        EText(text = text, style = TextStyles.Small, color = t.colors.muted)
    }
}

