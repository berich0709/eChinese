package com.echinese.feature.exam.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.ExamButton
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.exam.api.ItemMark

private val CellHeight = 30.dp
private val CellGap = 6.dp
private val LockIconSize = 14.dp
private val LegendSwatchSize = 14.dp
private const val GRID_COLUMNS = 9
private const val LOCKED_ALPHA = 0.35f

/**
 * 答题卡面板（原型 #s-exam-card）：按分部分组的 9 列题号网格、图例、跳题和底部交卷。
 * 只读 [ExamSession] 的 state / sheet()，跳题直接调用引擎；交本部分 / 交卷只向宿主发请求（由宿主弹确认），
 * 面板显示由页面内的状态控制。
 */
@Composable
fun AnswerSheet(
    session: ExamSession,
    onDismiss: () -> Unit,
    onSubmitSection: () -> Unit = {},
    onSubmit: () -> Unit = {},
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val state by session.state.collectAsState()
    val paper = session.paper
    val sectionSubmit = session.sectionSubmit
    // 题号 / 标记只在作答或标记变化时重算，计时每秒刷新不触发网格重建。
    val cells = remember(state.responses, state.flagged) { session.sheet() }
    val bySection = remember(cells) { cells.groupBy { it.position.section } }
    val left = remember(cells, state.responses, state.position.section) {
        unansweredCount(cells, state.responses.keys, state.position.section)
    }

    BottomSheet(onDismiss = onDismiss) {
        EText(s["exam.sheet.title"], style = TextStyles.H2, color = t.colors.ink)
        SheetLegend(Modifier.padding(top = t.spacing.sm, bottom = t.spacing.md))
        paper.sections.forEachIndexed { index, section ->
            val sectionCells = bySection[index].orEmpty()
            if (sectionCells.isEmpty()) return@forEachIndexed
            val locked = sheetSectionLocked(
                section = index,
                currentSection = state.position.section,
                submittedSections = state.submittedSections,
                sectionSubmit = sectionSubmit,
            )
            SectionHeading(
                text = sheetSectionTitle(
                    title = section.title,
                    lang = s.lang,
                    first = sectionCells.first().number,
                    last = sectionCells.last().number,
                ),
                locked = locked,
            )
            AnswerGrid(
                cells = sectionCells.map { cell ->
                    sheetCellUi(
                        cell = cell,
                        current = state.position,
                        locked = locked,
                        enabled = sheetCellEnabled(
                            paper = paper,
                            position = cell.position,
                            current = state.position,
                            submittedSections = state.submittedSections,
                            locked = locked,
                        ),
                    )
                },
                onCell = { cell -> if (session.go(cell.position)) onDismiss() },
            )
        }
        if (left > 0) {
            EText(
                text = s.format("exam.sheet.left", left),
                modifier = Modifier.padding(top = t.spacing.md, bottom = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.muted,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = t.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            GhostButton(
                text = s["exam.sheet.back"],
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                color = t.colors.exam,
            )
            ExamButton(
                text = s[sheetSubmitLabelKey(sectionSubmit)],
                onClick = {
                    if (sectionSubmit) onSubmitSection() else onSubmit()
                },
                modifier = Modifier.weight(1f),
                primary = true,
            )
        }
    }
}

@Composable
private fun SheetLegend(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        LegendItem(s["exam.sheet.legend_answered"], LegendTone.Answered)
        LegendItem(s["exam.sheet.legend_unanswered"], LegendTone.Unanswered)
        LegendItem(s["exam.sheet.legend_flagged"], LegendTone.Flagged)
        LegendItem(s["exam.sheet.legend_current"], LegendTone.Current)
    }
}

private enum class LegendTone { Answered, Unanswered, Flagged, Current }

@Composable
private fun LegendItem(label: String, tone: LegendTone) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.xs)
    val container = when (tone) {
        LegendTone.Answered -> c.exam
        LegendTone.Flagged -> c.goldSoft
        LegendTone.Unanswered, LegendTone.Current -> c.card
    }
    val borderColor = when (tone) {
        LegendTone.Answered -> c.exam
        LegendTone.Unanswered -> c.line
        LegendTone.Flagged -> c.gold
        LegendTone.Current -> c.blue
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        Box(
            Modifier
                .size(LegendSwatchSize)
                .clip(shape)
                .background(container)
                .border(if (tone == LegendTone.Current) 2.dp else 1.dp, borderColor, shape),
        )
        EText(label, style = TextStyles.Micro, color = c.muted, maxLines = 1)
    }
}

@Composable
private fun SectionHeading(text: String, locked: Boolean) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().padding(top = t.spacing.md, bottom = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(
            text = text,
            style = TextStyles.Small,
            color = if (locked) t.colors.muted else t.colors.ink2,
            maxLines = 1,
        )
        if (locked) EIcon(EIcons.Lock, t.colors.muted, size = LockIconSize)
    }
}

@Composable
private fun AnswerGrid(cells: List<SheetCellUi>, onCell: (SheetCellUi) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(CellGap)) {
        cells.chunked(GRID_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                row.forEach { cell ->
                    AnswerCell(cell, Modifier.weight(1f), onClick = { onCell(cell) })
                }
                repeat(GRID_COLUMNS - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AnswerCell(cell: SheetCellUi, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.sm)
    val answered = cell.mark == ItemMark.Answered
    val flagged = cell.mark == ItemMark.Flagged
    val container = when {
        cell.locked -> c.card
        flagged -> c.goldSoft
        answered -> c.exam
        else -> c.card
    }
    val content = when {
        cell.locked -> c.muted
        flagged -> c.goldDark
        answered -> c.onBrand
        cell.current -> c.blueDark
        else -> c.muted
    }
    val borderColor = when {
        cell.locked -> c.line
        cell.current -> c.blue
        flagged -> c.gold
        answered -> c.exam
        else -> c.line
    }
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(CellHeight)
            .clip(shape)
            .background(container, shape)
            .border(if (cell.current && !cell.locked) 2.dp else 1.dp, borderColor, shape)
            .then(if (cell.locked) Modifier.alpha(LOCKED_ALPHA) else Modifier)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = cell.enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = cell.number.toString(),
            style = TextStyles.Micro,
            color = content,
            maxLines = 1,
        )
    }
}
