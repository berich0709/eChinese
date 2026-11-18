package com.echinese.interactions.objective.match

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState

/** 原型 .pa.used：已用掉的回答变淡，但仍可点击挪到别的问句。 */
private const val UsedAlpha = 0.4f

/** 原型 .pq .slot：40dp 方形；空槽虚线，填上后实线。 */
private val SlotSize = 40.dp

/**
 * 句库匹配（layout = pool，原型 #s-l-pool）：多道问句共用一组回答 A–E，每个回答只能用一次。
 *
 * 先点问句（默认选中第一道），再点回答；回答会填进问句右侧的槽，已用的回答变淡。
 * 再点已填的槽清空；同一个回答点到别的问句时自动从原问句移走，填完一道自动跳到下一道空问句。
 * 作答按问句顺序编码为 per_blank 的 {blanks:[…]}，插件不判分；检查后按 detail.expected 标对错。
 */
@Composable
internal fun MatchPoolContent(payload: MatchPayload, state: StepUiState<MatchResponse>, host: StepHost) {
    val t = LocalTokens.current
    val c = t.colors
    val answering = state.phase == StepPhase.Answering
    val showResult = !answering && host.mode != StepMode.Exam
    val response = state.response ?: MatchResponse()
    val expected = remember(state.result, showResult) {
        if (showResult) MatchPoolLogic.expectedBlanks(state.result) else emptyList()
    }
    val blanks = remember(payload, response) { MatchPoolLogic.blanks(payload, response) }
    val used = remember(blanks) { blanks.filterNotNull().toSet() }
    // 默认选中的问句：优先第一道空问句（恢复草稿时也合理），没有空问句时退回第一道。
    var selected by remember(payload) {
        mutableStateOf(MatchPoolLogic.nextEmptyQuestion(payload, response) ?: payload.left.firstOrNull()?.id)
    }
    val clearLabel = str("match.pool.clear_answer")

    Column(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            payload.left.forEachIndexed { index, question ->
                val answer = blanks.getOrNull(index)
                PoolQuestion(
                    number = index + 1,
                    question = question,
                    answer = answer,
                    mark = if (showResult) MatchPoolLogic.mark(answer, expected.getOrNull(index)) else PoolMark.None,
                    selected = answering && selected == question.id,
                    enabled = answering,
                    clearLabel = clearLabel,
                    onSelect = { if (answering) selected = question.id },
                    onClear = {
                        if (answering) {
                            selected = question.id
                            val next = MatchPoolLogic.clear(payload, response, question.id)
                            host.onResponse(MatchPoolLogic.reported(next))
                        }
                    },
                )
            }
        }
        EText(
            text = str("match.pool.answers").uppercase(),
            style = TextStyles.Label,
            color = c.muted,
            modifier = Modifier.padding(top = t.spacing.lg, bottom = t.spacing.sm),
        )
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            payload.right.forEach { option ->
                PoolOption(
                    option = option,
                    used = option.id in used,
                    enabled = answering,
                    onClick = {
                        val target = selected
                        if (target != null && answering) {
                            val next = MatchPoolLogic.assign(payload, response, target, option.id)
                            selected = MatchPoolLogic.nextEmptyQuestion(payload, next)
                            host.onResponse(MatchPoolLogic.reported(next))
                        }
                    },
                )
            }
        }
    }
}

/** 一道问句：序号 + 问句内容 + 右侧回答槽。 */
@Composable
private fun PoolQuestion(
    number: Int,
    question: MatchItem,
    answer: String?,
    mark: PoolMark,
    selected: Boolean,
    enabled: Boolean,
    clearLabel: String,
    onSelect: () -> Unit,
    onClear: () -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (enabled) onSelect else null,
        borderColor = if (selected) c.blue else c.line,
        background = if (selected) lerp(c.card, c.blue, 0.06f) else c.card,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp).background(c.bg, CircleShape), contentAlignment = Alignment.Center) {
                EText(number.toString(), style = TextStyles.Micro, color = c.muted)
            }
            Spacer(Modifier.width(t.spacing.md))
            EText(
                text = question.text ?: question.id,
                style = TextStyles.H2,
                color = c.ink,
                modifier = Modifier.weight(1f),
                maxLines = 3,
            )
            Spacer(Modifier.width(t.spacing.md))
            AnswerSlot(answer, mark, enabled, clearLabel, onClear)
        }
    }
}

/** 问句右侧的回答槽：空槽虚线，填入后实线；检查后按对错换色。点已填的槽清空。 */
@Composable
private fun AnswerSlot(answer: String?, mark: PoolMark, enabled: Boolean, clearLabel: String, onClear: () -> Unit) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.md)
    val filled = answer != null
    val border = when (mark) {
        PoolMark.Right -> c.ok
        PoolMark.Wrong -> c.bad
        PoolMark.None -> if (filled) c.brand else c.line
    }
    val background = when (mark) {
        PoolMark.Right -> c.okBg
        PoolMark.Wrong -> c.badBg
        PoolMark.None -> if (filled) c.brandSoft else c.card
    }
    val textColor = when (mark) {
        PoolMark.Right -> c.okDark
        PoolMark.Wrong -> c.badDark
        PoolMark.None -> c.brandInk
    }
    Box(
        Modifier
            .size(SlotSize)
            .clip(shape)
            .background(background, shape)
            .slotBorder(filled, mark, border, t.radii.md)
            .clickable(enabled = enabled && filled, onClickLabel = clearLabel, onClick = onClear)
            .then(if (filled) Modifier.semantics { contentDescription = clearLabel } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (answer != null) EText(answer, style = TextStyles.Title, color = textColor, maxLines = 1)
    }
}

/** 空槽用虚线描边（原型 border-style: dashed），填上或判定后用实线。 */
private fun Modifier.slotBorder(filled: Boolean, mark: PoolMark, color: Color, radius: androidx.compose.ui.unit.Dp): Modifier =
    if (filled || mark != PoolMark.None) {
        border(2.dp, color, RoundedCornerShape(radius))
    } else {
        drawBehind {
            val stroke = 2.dp.toPx()
            drawRoundRect(
                color = color,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(radius.toPx() - stroke / 2),
                style = Stroke(
                    width = stroke,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
                ),
            )
        }
    }

/** 一个共用回答：字母徽标 + 内容；已用时整体变淡（原型 .pa.used）。 */
@Composable
private fun PoolOption(option: MatchItem, used: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val t = LocalTokens.current
    val c = t.colors
    ECard(
        modifier = Modifier.fillMaxWidth().alpha(if (used) UsedAlpha else 1f),
        onClick = if (enabled) onClick else null,
        raised = true,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).background(c.bg, RoundedCornerShape(t.radii.sm)), contentAlignment = Alignment.Center) {
                EText(option.id, style = TextStyles.Label, color = c.muted, maxLines = 1)
            }
            Spacer(Modifier.width(t.spacing.md))
            EText(
                text = option.text ?: option.id,
                style = TextStyles.Title,
                color = c.ink,
                modifier = Modifier.weight(1f),
                maxLines = 2,
            )
        }
    }
}
