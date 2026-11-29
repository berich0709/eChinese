package com.echinese.feature.practice.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 汉字子页：按级别的字表（3 列格子），每格是字 + 拼音 + 掌握度；点字进字详情（笔顺卡在详情里）。
 * 字与拼音是内容，来自考纲；没有字时显示空态。
 */
@Composable
internal fun HanziGrid(
    chars: List<ExploreCharUi>,
    onPoint: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    if (chars.isEmpty()) {
        ExploreEmpty(text = s["explore.hanzi.empty"], modifier = modifier)
        return
    }
    val t = LocalTokens.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier,
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.md,
            bottom = t.spacing.xxl,
        ),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        items(chars, key = { char -> char.id }) { char ->
            HanziCard(char = char, onClick = { onPoint(char.id) })
        }
    }
}

/** 一格字：大字、拼音、掌握度条；已掌握时右上角显示对勾。 */
@Composable
private fun HanziCard(char: ExploreCharUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        raised = true,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.xs, vertical = t.spacing.md),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            EText(text = char.char, style = TextStyles.HanziL, color = t.colors.ink, maxLines = 1)
            EText(text = char.pinyin, style = TextStyles.Pinyin, color = t.colors.muted, maxLines = 1)
            MiniBar(
                progress = char.fraction,
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                color = t.colors.gold,
            )
            if (char.mastered) {
                EIcon(EIcons.Check, t.colors.ok, size = 14.dp)
            }
        }
    }
}
