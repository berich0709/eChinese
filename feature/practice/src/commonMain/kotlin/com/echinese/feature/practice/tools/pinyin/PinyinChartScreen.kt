package com.echinese.feature.practice.tools.pinyin

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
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
 * 拼音表页（原型 #s-practice 的「工具」入口，参考多邻国 Huruf）：返回、标题、三个分段 Chip、
 * 网格格子（拼音大字 + 扬声器，点读）。点中的格子按 [MotionLevel] 高亮一下。
 *
 * 页面只读 [state]，事件通过回调向上传；不在这里碰播放器和业务规则。
 */
@Composable
internal fun PinyinChartScreen(
    state: PinyinChartUiState,
    onSection: (PinyinSection) -> Unit,
    onPlay: (PinyinCell) -> Unit,
    onHighlightEnd: (String) -> Unit,
    onBack: () -> Unit,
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
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                icon = EIcons.ChevL,
                contentDescription = s["practice.tools.back"],
                onClick = onBack,
            )
            EText(
                text = s["practice.tools.pinyin"],
                modifier = Modifier.weight(1f),
                style = TextStyles.Title,
                align = TextAlign.Center,
                maxLines = 1,
            )
            // 与左侧 40dp 图标按钮等宽，标题保持视觉居中。
            Spacer(Modifier.size(40.dp))
        }
        EText(
            text = s["practice.tools.pinyin.sub"],
            modifier = Modifier.padding(horizontal = t.spacing.page),
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 1,
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            SectionChip(PinyinSection.Tone, state.section, s["practice.tools.tab.tone"], onSection)
            SectionChip(PinyinSection.Initial, state.section, s["practice.tools.tab.initial"], onSection)
            SectionChip(PinyinSection.Final, state.section, s["practice.tools.tab.final"], onSection)
        }
        val modifier = Modifier.weight(1f).fillMaxWidth()
        when (state.section) {
            PinyinSection.Tone -> PinyinGrid(modifier, PinyinData.tones, columns = 2, activeId = state.activeId, onPlay = onPlay)
            PinyinSection.Initial -> PinyinGrid(modifier, PinyinData.initials, columns = 4, activeId = state.activeId, onPlay = onPlay)
            PinyinSection.Final -> FinalGrid(modifier, state.activeId, onPlay)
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
        modifier = Modifier.clickable(role = Role.Tab) { onSection(section) },
        tone = if (section == selected) ChipTone.Brand else ChipTone.Grey,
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
                        text = LocalStrings.current.format("practice.tools.tone.label", cell.tone),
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
        FinalGroup.Simple -> "practice.tools.group.simple"
        FinalGroup.Compound -> "practice.tools.group.compound"
        FinalGroup.Nasal -> "practice.tools.group.nasal"
    }
