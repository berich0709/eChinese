package com.echinese.interactions.objective.match

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.LocalOptionStyle
import com.echinese.engine.step.kit.OptionCard
import com.echinese.engine.step.kit.OptionStyle

/**
 * 新版配对（layout = rows，对齐网页 match.tsx 的课程端呈现）：
 *
 * 左右两列：左列是行、右列是候选。先点左行、再点右候选建立配对（同一候选可填给多行），
 * 点已配对的行解绑；没有待配对行时点已用的候选，解除所有用它的行。示例行只读展示
 * 「行 → 正确候选」并标「例」，不计分、不编号、不进入作答。
 *
 * 已配对的行和候选显示同色编号徽章（6 色循环取自 tokens），明确归属；做题只上报计分行，
 * 编码 {rows:{rowId:candidateId}}，插件不判分。检查后按 per_row 结果的 detail.expected
 * 给每行标对错；考试模式不显示对错（只看 host.mode）。
 */
@Composable
internal fun MatchRowsContent(payload: MatchPayload, state: StepUiState<MatchResponse>, host: StepHost) {
    val t = LocalTokens.current
    val answering = state.phase == StepPhase.Answering
    val showResult = !answering && host.mode != StepMode.Exam
    val response = state.response ?: MatchResponse()
    val expected = remember(state.result, showResult) {
        if (showResult) MatchRowsLogic.expectedRows(state.result) else emptyMap()
    }
    val answers = remember(payload, response) { MatchRowsLogic.answers(payload, response) }
    val ordinals = remember(payload) { MatchRowsLogic.rowOrdinals(payload) }
    val badges = remember(payload, response, ordinals) {
        MatchRowsLogic.candidateBadges(payload, response, ordinals)
    }
    var selected by remember(payload) { mutableStateOf<String?>(null) }
    val pendingRow = selected?.takeIf { rowId ->
        val row = payload.rows.firstOrNull { it.id == rowId }
        row != null && !row.example && answers[rowId] == null
    }
    val selectLabel = str("match.select")
    val clearLabel = str("match.row.clear")
    val unpairLabel = str("match.unpair")
    val exampleLabel = str("match.example")

    fun submit(next: MatchResponse) {
        host.onResponse(MatchRowsLogic.reported(payload, next))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            payload.rows.forEach { row ->
                val exampleCandidate = if (row.example) {
                    row.correctCandidateId?.let { id -> payload.candidates.firstOrNull { it.id == id } }
                } else {
                    null
                }
                val answerId = answers[row.id]
                val paired = !row.example && answerId != null
                MatchRowCard(
                    row = row,
                    exampleCandidate = exampleCandidate,
                    exampleLabel = exampleLabel,
                    pairedOrdinal = if (paired) ordinals[row.id] else null,
                    mark = if (showResult && !row.example) {
                        MatchRowsLogic.mark(row.id, answerId, expected)
                    } else {
                        RowMark.None
                    },
                    selected = answering && pendingRow == row.id,
                    enabled = answering && !row.example,
                    selectLabel = if (paired) clearLabel else selectLabel,
                    host = host,
                    onSelect = {
                        if (answering && !row.example) {
                            if (answers[row.id] != null) {
                                // 点已配对的行 = 解绑这一行（网页 selectRow）。
                                selected = null
                                submit(MatchRowsLogic.clear(payload, response, row.id))
                            } else {
                                selected = if (selected == row.id) null else row.id
                            }
                        }
                    },
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            payload.candidates.forEach { candidate ->
                val numbers = badges[candidate.id].orEmpty()
                CandidateCard(
                    candidate = candidate,
                    numbers = numbers,
                    clickLabel = if (pendingRow != null) selectLabel else unpairLabel,
                    clickable = answering && (pendingRow != null || numbers.isNotEmpty()),
                    host = host,
                    onClick = {
                        if (answering) {
                            if (pendingRow != null) {
                                selected = null
                                submit(MatchRowsLogic.assign(payload, response, pendingRow, candidate.id))
                            } else if (numbers.isNotEmpty()) {
                                // 没有待配对行时点已用候选：解除所有用它配的行（网页 selectCandidate）。
                                selected = null
                                submit(MatchRowsLogic.clearByCandidate(payload, response, candidate.id))
                            }
                        }
                    },
                )
            }
        }
    }
}

/**
 * 一行：示例行用扁平只读卡展示「例 + 行 → 候选」；计分行用选项卡，配对后右侧显示编号徽章。
 * 点已配对的行解绑，点未配对的行选中它等待候选。
 */
@Composable
private fun MatchRowCard(
    row: MatchRow,
    exampleCandidate: MatchItem?,
    exampleLabel: String,
    pairedOrdinal: Int?,
    mark: RowMark,
    selected: Boolean,
    enabled: Boolean,
    selectLabel: String,
    host: StepHost,
    onSelect: () -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    if (row.example) {
        val exam = LocalOptionStyle.current == OptionStyle.Exam
        ECard(
            modifier = Modifier.fillMaxWidth(),
            onClick = null,
            raised = false,
            borderColor = c.line,
            background = c.card,
            radius = if (exam) t.radii.lg else t.radii.xl,
            padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.sm),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Chip(exampleLabel, tone = ChipTone.Grey)
                    Spacer(Modifier.width(t.spacing.sm))
                    Box(Modifier.weight(1f)) { MatchItemText(row.item, host) }
                }
                if (exampleCandidate != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EText("→", style = TextStyles.Title, color = c.muted)
                        Spacer(Modifier.width(t.spacing.xs))
                        Box(Modifier.weight(1f)) { MatchItemText(exampleCandidate, host) }
                    }
                }
            }
        }
        return
    }
    val visual = when {
        mark == RowMark.Right -> OptionVisual.Right
        mark == RowMark.Wrong -> OptionVisual.Wrong
        !enabled -> OptionVisual.Disabled
        selected -> OptionVisual.Selected
        else -> OptionVisual.Normal
    }
    OptionCard(
        visual = visual,
        modifier = Modifier.fillMaxWidth(),
        onClick = onSelect,
        onClickLabel = selectLabel,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { MatchItemText(row.item, host) }
            if (pairedOrdinal != null) {
                Spacer(Modifier.width(t.spacing.sm))
                PairBadge(pairedOrdinal)
            }
        }
    }
}

/** 候选卡片：可复用；已用时显示配对编号徽章，和行上的编号同色。 */
@Composable
private fun CandidateCard(
    candidate: MatchItem,
    numbers: List<Int>,
    clickLabel: String,
    clickable: Boolean,
    host: StepHost,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    OptionCard(
        visual = if (clickable) OptionVisual.Normal else OptionVisual.Disabled,
        onClick = onClick,
        onClickLabel = clickLabel,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { MatchItemText(candidate, host) }
            if (numbers.isNotEmpty()) {
                Spacer(Modifier.width(t.spacing.xs))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    numbers.forEach { PairBadge(it) }
                }
            }
        }
    }
}

/** 编号徽章：6 色循环取自当前皮肤 tokens，白字编号。 */
@Composable
private fun PairBadge(ordinal: Int) {
    val t = LocalTokens.current
    val color = matchPairColor(t.colors, ordinal)
    Box(
        modifier = Modifier.size(24.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = ordinal.toString(),
            style = TextStyles.Micro,
            color = t.colors.onBrand,
            maxLines = 1,
        )
    }
}

/** 单元内容：多模态内容项（文字 / 图片 / 音频）走共用组件；声调等特殊类型交给选项渲染器。 */
@Composable
private fun MatchItemText(item: MatchItem, host: StepHost) {
    MatchItemContent(item, OptionVisual.Normal, host)
}
