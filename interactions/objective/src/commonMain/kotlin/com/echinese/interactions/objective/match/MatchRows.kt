package com.echinese.interactions.objective.match

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

/** 行右侧的答案槽：空槽虚线，填上后实线；检查后按对错换色。 */
private val SlotMinWidth = 64.dp
private val SlotMaxWidth = 140.dp
private val SlotHeight = 36.dp

/**
 * 新版配对（layout = rows，原型 #s-l-match 的候选 + 行变体）：
 *
 * 上方候选区（候选可复用，右上角「·N」显示已用次数）；下方每行一个槽位。
 * 先点一行再点候选填入（同一候选可以填给多行），点已填的槽位清空；示例行预填答案、
 * 扁平无厚度、不可操作、不编号。作答只上报非示例行，编码 {rows:{rowId:candidateId}}，插件不判分。
 * 检查后按 per_row 结果的 detail.expected 给每行标对错；考试模式不显示对错（只看 host.mode）。
 */
@OptIn(ExperimentalLayoutApi::class)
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
    val used = remember(payload, response) { MatchRowsLogic.usedCounts(payload, response) }
    val numbers = remember(payload) { rowNumbers(payload) }
    var selected by remember(payload) { mutableStateOf<String?>(null) }
    val clearLabel = str("match.row.clear")

    fun submit(next: MatchResponse) {
        host.onResponse(MatchRowsLogic.reported(payload, next))
    }

    Column(Modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            payload.candidates.forEach { candidate ->
                CandidateCard(
                    candidate = candidate,
                    used = used[candidate.id] ?: 0,
                    enabled = answering,
                    host = host,
                    onClick = {
                        val rowId = selected
                        if (answering && rowId != null) {
                            selected = null
                            submit(MatchRowsLogic.assign(payload, response, rowId, candidate.id))
                        }
                    },
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            payload.rows.forEach { row ->
                val answerId = answers[row.id]
                val mark = if (showResult && !row.example) {
                    MatchRowsLogic.mark(row.id, answerId, expected)
                } else {
                    RowMark.None
                }
                RowCard(
                    row = row,
                    number = numbers[row.id],
                    answer = answerId?.let { id -> payload.candidates.firstOrNull { it.id == id } },
                    mark = mark,
                    selected = answering && !row.example && selected == row.id,
                    enabled = answering && !row.example,
                    clearLabel = clearLabel,
                    host = host,
                    onSelect = {
                        if (answering && !row.example) {
                            selected = if (selected == row.id) null else row.id
                        }
                    },
                    onClear = {
                        if (answering && !row.example) {
                            selected = row.id
                            submit(MatchRowsLogic.clear(payload, response, row.id))
                        }
                    },
                )
            }
        }
    }
}

/** 非示例行按顺序编号（1..n），示例行不编号。 */
private fun rowNumbers(payload: MatchPayload): Map<String, Int> {
    var number = 0
    val result = LinkedHashMap<String, Int>()
    payload.rows.forEach { row ->
        if (!row.example) {
            number += 1
            result[row.id] = number
        }
    }
    return result
}

/** 候选卡片：可复用，已用次数显示「·N」角标；点它把候选填进当前选中的行。 */
@Composable
private fun CandidateCard(
    candidate: MatchItem,
    used: Int,
    enabled: Boolean,
    host: StepHost,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    OptionCard(
        visual = if (enabled) OptionVisual.Normal else OptionVisual.Disabled,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MatchItemText(candidate, host)
            if (used > 0) {
                Spacer(Modifier.width(t.spacing.xs))
                Box(
                    Modifier
                        .background(c.bg, RoundedCornerShape(t.radii.sm))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    EText("·$used", style = TextStyles.Micro, color = c.muted, maxLines = 1)
                }
            }
        }
    }
}

/**
 * 一行：序号 + 行内容 + 答案槽。示例行用扁平卡片（无厚度、不可点、不编号）；
 * 其它行沿用 OptionCard 风格（学习态有厚度，考试态由 LocalOptionStyle 给平面卡）。
 */
@Composable
private fun RowCard(
    row: MatchRow,
    number: Int?,
    answer: MatchItem?,
    mark: RowMark,
    selected: Boolean,
    enabled: Boolean,
    clearLabel: String,
    host: StepHost,
    onSelect: () -> Unit,
    onClear: () -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (number != null) {
                Box(Modifier.size(24.dp).background(c.bg, CircleShape), contentAlignment = Alignment.Center) {
                    EText(number.toString(), style = TextStyles.Micro, color = c.muted)
                }
                Spacer(Modifier.width(t.spacing.md))
            }
            Box(Modifier.weight(1f)) { MatchItemText(row.item, host) }
            Spacer(Modifier.width(t.spacing.md))
            AnswerSlot(
                candidate = answer,
                mark = mark,
                example = row.example,
                enabled = enabled,
                clearLabel = clearLabel,
                onClear = onClear,
            )
        }
    }
    if (row.example) {
        val exam = LocalOptionStyle.current == OptionStyle.Exam
        ECard(
            modifier = Modifier.fillMaxWidth(),
            onClick = null,
            raised = false,
            borderColor = c.line,
            background = c.card,
            radius = if (exam) t.radii.lg else t.radii.xl,
            padding = PaddingValues(0.dp),
        ) { body() }
    } else {
        val visual = when {
            mark == RowMark.Right -> OptionVisual.Right
            mark == RowMark.Wrong -> OptionVisual.Wrong
            !enabled -> OptionVisual.Disabled
            selected -> OptionVisual.Selected
            else -> OptionVisual.Normal
        }
        OptionCard(visual = visual, modifier = Modifier.fillMaxWidth(), onClick = onSelect) { body() }
    }
}

/** 行右侧的答案槽：空槽虚线；填入候选后实线；检查后按对错换色；点已填的槽清空。 */
@Composable
private fun AnswerSlot(
    candidate: MatchItem?,
    mark: RowMark,
    example: Boolean,
    enabled: Boolean,
    clearLabel: String,
    onClear: () -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.md)
    val filled = candidate != null
    // 示例行是预填的样例答案，用中性色，不染成判分对错色。
    val border = when {
        example -> c.line
        mark == RowMark.Right -> c.ok
        mark == RowMark.Wrong -> c.bad
        filled -> c.brand
        else -> c.line
    }
    val background = when {
        example -> c.bg
        mark == RowMark.Right -> c.okBg
        mark == RowMark.Wrong -> c.badBg
        filled -> c.brandSoft
        else -> c.card
    }
    val textColor = when {
        example -> c.ink
        mark == RowMark.Right -> c.okDark
        mark == RowMark.Wrong -> c.badDark
        filled -> c.brandInk
        else -> c.muted
    }
    val clickable = enabled && filled
    Box(
        Modifier
            .widthIn(min = SlotMinWidth, max = SlotMaxWidth)
            .heightIn(min = SlotHeight)
            .clip(shape)
            .background(background, shape)
            .rowSlotBorder(filled, border, t.radii.md)
            .then(
                if (clickable) {
                    Modifier
                        .clickable(onClickLabel = clearLabel, onClick = onClear)
                        .semantics { contentDescription = clearLabel }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = t.spacing.sm, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (candidate != null) {
            EText(
                text = candidate.text ?: candidate.id,
                style = TextStyles.Title,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

/** 空槽用虚线描边（原型 border-style: dashed），填上或判定后用实线。 */
private fun Modifier.rowSlotBorder(filled: Boolean, color: Color, radius: Dp): Modifier =
    if (filled) {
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

/** 单元内容：优先交给选项渲染器（text / image / tone …），没有渲染器时显示文字（带拼音的汉字两行）。 */
@Composable
private fun MatchItemText(item: MatchItem, host: StepHost) {
    val c = LocalTokens.current.colors
    val renderer = if (item.render == "text") null else host.optionRenderer(item.render)
    if (renderer != null) {
        renderer.Render(item.raw, OptionVisual.Normal, host)
        return
    }
    val text = item.text ?: return
    val pinyin = item.pinyin
    if (pinyin != null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EText(text, style = TextStyles.HanziS, color = c.ink, maxLines = 1)
            if (host.pinyinDisplay != "off") {
                EText(pinyin, style = TextStyles.Micro, color = c.muted, maxLines = 1)
            }
        }
    } else {
        EText(text, style = TextStyles.Title, color = c.ink, maxLines = 2)
    }
}
