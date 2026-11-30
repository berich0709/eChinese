package com.echinese.feature.practice.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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

/** 汉字格子：字、拼音、掌握度。 */
internal data class ExploreCharUi(
    val id: String,
    val char: String,
    val pinyin: String,
    val mastery: Double = 0.0,
    val mastered: Boolean = false,
) {
    val fraction: Float get() = mastery.coerceIn(0.0, 1.0).toFloat()
}

/**
 * 汉字字表：按级别的 3 列格子，每格是字 + 拼音 + 掌握度；点字进字详情（笔顺卡在详情里）。
 * 探索页下线后由书房的「汉字表」复用（B-2），文案键在 StudyRoomStrings；没有字时显示空态。
 */
@Composable
internal fun HanziGrid(
    chars: List<ExploreCharUi>,
    onPoint: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (chars.isEmpty()) {
        val muted = LocalTokens.current.colors.muted
        Box(modifier.fillMaxWidth().padding(LocalTokens.current.spacing.xxl), contentAlignment = Alignment.Center) {
            EText(
                text = LocalStrings.current["studyroom.hanzi.empty"],
                style = TextStyles.Body,
                color = muted,
            )
        }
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
