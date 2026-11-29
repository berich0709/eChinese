package com.echinese.feature.practice.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.basic.RingProgress
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 词汇子页。主题组列表（每组已掌握 / 总数）→ 某个主题的词列表 → 点词进词条。
 * 组标题和释义是内容，按讲解语言取；「其他」是界面文案，按界面语言取。
 */
@Composable
internal fun WordGroupList(
    groups: List<ExploreWordGroupUi>,
    onGroup: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    if (groups.isEmpty()) {
        ExploreEmpty(text = s["explore.words.empty"], modifier = modifier)
        return
    }
    val t = LocalTokens.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.md,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        items(groups, key = { group -> group.id }) { group ->
            WordGroupCard(group = group, onClick = { onGroup(group.id) })
        }
    }
}

/** 一个主题组：图标、标题、掌握 x / y、进度条、右箭头。 */
@Composable
private fun WordGroupCard(group: ExploreWordGroupUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val title = if (group.other) s["explore.words.other"] else group.title[LocalExplainLang.current]
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        raised = true,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(t.radii.md))
                    .background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Cards, t.colors.brand, size = 22.dp)
            }
            Column(Modifier.weight(1f)) {
                EText(text = title, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                Row(
                    Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EText(
                        text = s.format("explore.progress", group.mastered, group.total),
                        modifier = Modifier.weight(1f),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                    EText(
                        text = s.format("explore.percent", group.percent),
                        style = TextStyles.Micro,
                        color = t.colors.brandInk,
                        maxLines = 1,
                    )
                }
                MiniBar(
                    progress = group.fraction,
                    modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                    color = t.colors.gold,
                )
            }
            EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
        }
    }
}

/** 某个主题组里的词列表：顶栏返回、组名与进度，下面是可滚动的词行。 */
@Composable
internal fun WordList(
    group: ExploreWordGroupUi,
    onBack: () -> Unit,
    onPoint: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val title = if (group.other) s["explore.words.other"] else group.title[LocalExplainLang.current]
    Column(modifier.padding(horizontal = t.spacing.page, vertical = t.spacing.xs)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            IconButton(
                icon = EIcons.ChevL,
                contentDescription = s["explore.words.back"],
                onClick = onBack,
            )
            Column(Modifier.weight(1f)) {
                EText(text = title, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                EText(
                    text = s.format("explore.progress", group.mastered, group.total),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
        if (group.rows.isEmpty()) {
            ExploreEmpty(text = s["explore.words.empty"], modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(top = t.spacing.sm, bottom = t.spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                items(group.rows, key = { row -> row.id }) { row ->
                    WordCard(row = row, onClick = { onPoint(row.id) })
                }
            }
        }
    }
}

/** 一张词卡：拼音、汉字、释义、右侧掌握度圆环；点整卡进词条。 */
@Composable
private fun WordCard(row: ExploreWordRowUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val meaning = row.meaning[LocalExplainLang.current]
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        raised = true,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(text = row.pinyin, style = TextStyles.Pinyin, color = t.colors.brandInk, maxLines = 1)
                EText(text = row.hanzi, style = TextStyles.HanziM, color = t.colors.ink, maxLines = 1)
                if (meaning.isNotBlank()) {
                    EText(text = meaning, style = TextStyles.Small, color = t.colors.muted, maxLines = 2)
                }
            }
            RingProgress(
                progress = row.mastery.toFloat(),
                size = 40.dp,
                strokeWidth = 4.dp,
                color = t.colors.gold,
            ) {
                EText(
                    text = LocalStrings.current.format("explore.percent", row.percent),
                    style = TextStyles.Micro,
                    color = t.colors.ink,
                    maxLines = 1,
                )
            }
        }
    }
}
