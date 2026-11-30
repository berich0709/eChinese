package com.echinese.feature.practice.explore.pinyin

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.platform.api.AudioPlayer
import kotlinx.coroutines.delay

/** 高亮停留时长：完整动效最久，关闭动效只留一个极短的状态闪一下。 */
private fun highlightHoldMillis(level: MotionLevel): Long = when (level) {
    MotionLevel.Full -> 340L
    MotionLevel.Reduced -> 220L
    MotionLevel.Off -> 160L
}

/** 高亮颜色过渡：按 [MotionLevel] 分级，关闭动效直接切到终态。 */
private fun highlightSpec(level: MotionLevel): AnimationSpec<Float> = when (level) {
    MotionLevel.Full -> tween(220)
    MotionLevel.Reduced -> tween(90)
    MotionLevel.Off -> snap()
}

/**
 * 拼音子页：分段 Chip（声调 / 声母 / 韵母）+ 网格格子（拼音大字 + 扬声器，点读）。
 * 点中的格子按 [MotionLevel] 高亮一下；页面只读 [PinyinChartUiState]，播放交给平台 [AudioPlayer]。
 */
@Composable
internal fun PinyinChartPage(audio: AudioPlayer, modifier: Modifier = Modifier) {
    val model = remember(audio) { PinyinChartModel(audio) }
    val state by model.state.collectAsState()
    PinyinChartScreen(
        state = state,
        onSection = model::select,
        onPlay = model::play,
        onHighlightEnd = model::clearHighlight,
        modifier = modifier,
    )
}

@Composable
internal fun PinyinChartScreen(
    state: PinyinChartUiState,
    onSection: (PinyinSection) -> Unit,
    onPlay: (PinyinCell) -> Unit,
    onHighlightEnd: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val level = LocalMotion.current
    LaunchedEffect(state.activeId, level) {
        val id = state.activeId ?: return@LaunchedEffect
        delay(highlightHoldMillis(level))
        onHighlightEnd(id)
    }

    Column(
        modifier
            .fillMaxSize()
            .background(t.colors.bg),
    ) {
        EText(
            text = s["studyroom.pinyin.sub"],
            modifier = Modifier.padding(start = t.spacing.page, end = t.spacing.page, top = t.spacing.md),
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 1,
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            SectionChip(PinyinSection.Tone, state.section, s["studyroom.pinyin.tab.tone"], onSection)
            SectionChip(PinyinSection.Initial, state.section, s["studyroom.pinyin.tab.initial"], onSection)
            SectionChip(PinyinSection.Final, state.section, s["studyroom.pinyin.tab.final"], onSection)
        }
        val gridModifier = Modifier.weight(1f).fillMaxWidth()
        when (state.section) {
            PinyinSection.Tone -> PinyinGrid(
                gridModifier,
                PinyinData.tones,
                columns = 2,
                activeId = state.activeId,
                onPlay = onPlay,
            )

            PinyinSection.Initial -> PinyinGrid(
                gridModifier,
                PinyinData.initials,
                columns = 4,
                activeId = state.activeId,
                onPlay = onPlay,
            )

            PinyinSection.Final -> FinalGrid(gridModifier, state.activeId, onPlay)
        }
    }
}

@Composable
private fun SectionChip(
    section: PinyinSection,
    selected: PinyinSection,
    text: String,
    onSection: (PinyinSection) -> Unit,
) {
    Chip(
        text = text,
        tone = if (section == selected) ChipTone.Brand else ChipTone.Grey,
        onClick = { onSection(section) },
    )
}

/** 声调 / 声母：一行一种格子，不分小组。 */
@Composable
private fun PinyinGrid(
    modifier: Modifier,
    cells: List<PinyinCell>,
    columns: Int,
    activeId: String?,
    onPlay: (PinyinCell) -> Unit,
) {
    val t = LocalTokens.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            bottom = t.spacing.xxl,
        ),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        items(cells, key = { it.id }) { cell ->
            PinyinCellCard(cell, cell.id == activeId, onPlay = { onPlay(cell) })
        }
    }
}

/** 韵母：按 单 → 复 → 鼻 分组，组标题横跨整行。 */
@Composable
private fun FinalGrid(
    modifier: Modifier,
    activeId: String?,
    onPlay: (PinyinCell) -> Unit,
) {
    val t = LocalTokens.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier,
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            bottom = t.spacing.xxl,
        ),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        FinalGroup.entries.forEach { group ->
            item(key = "header-${group.name}", span = { GridItemSpan(maxLineSpan) }) {
                FinalGroupHeader(group)
            }
            items(PinyinData.finalsOf(group), key = { it.id }) { cell ->
                PinyinCellCard(cell, cell.id == activeId, onPlay = { onPlay(cell) })
            }
        }
    }
}

@Composable
private fun FinalGroupHeader(group: FinalGroup) {
    val t = LocalTokens.current
    EText(
        text = LocalStrings.current[group.labelKey],
        modifier = Modifier.padding(top = t.spacing.sm),
        style = TextStyles.Label,
        color = t.colors.muted,
        maxLines = 1,
    )
}

/** 一格：拼音大字 + 扬声器；点按整格播放。高亮颜色随 [MotionLevel] 渐变或直切。 */
@Composable
private fun PinyinCellCard(cell: PinyinCell, active: Boolean, onPlay: () -> Unit) {
    val t = LocalTokens.current
    val level = LocalMotion.current
    val target = if (active) 1f else 0f
    val highlight by animateFloatAsState(
        targetValue = target,
        animationSpec = highlightSpec(level),
        label = "pinyin.cell.highlight",
    )
    val isTone = cell.section == PinyinSection.Tone
    ECard(
        onClick = onPlay,
        borderColor = lerp(t.colors.line, t.colors.brand, highlight),
        background = lerp(t.colors.card, t.colors.brandSoft, highlight),
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.xs, vertical = t.spacing.sm),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            EText(
                text = cell.display,
                style = if (isTone) TextStyles.HanziM else TextStyles.H1,
                color = lerp(t.colors.ink, t.colors.brandInk, highlight),
                maxLines = 1,
            )
            Row(
                Modifier.padding(top = t.spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EIcon(
                    icon = EIcons.Speaker,
                    tint = lerp(t.colors.muted, t.colors.brand, highlight),
                    size = 14.dp,
                )
                if (isTone) {
                    EText(
                        text = LocalStrings.current.format("studyroom.pinyin.tone.label", cell.tone),
                        style = TextStyles.Micro,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 韵母分组的文案键。 */
private val FinalGroup.labelKey: String
    get() = when (this) {
        FinalGroup.Simple -> "studyroom.pinyin.group.simple"
        FinalGroup.Compound -> "studyroom.pinyin.group.compound"
        FinalGroup.Nasal -> "studyroom.pinyin.group.nasal"
    }
