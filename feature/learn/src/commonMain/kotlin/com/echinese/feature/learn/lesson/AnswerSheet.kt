package com.echinese.feature.learn.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.play.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.api.Recording
import com.echinese.engine.lesson.ui.GroupSharedMaterial
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.StemColumn
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

private const val GRID_COLUMNS = 6
private val CellHeight = 44.dp
private val CellGap = 6.dp
private val MarkSize = 12.dp

/** 答题纸格子的测试 tag（截图测试按题号点格子）。 */
internal object AnswerSheetTags {
    fun cell(number: Int): String = "answer_sheet_cell_$number"
}

/**
 * 完成页「学会了」下方的答题纸：一格一题，墨绿勾 / 朱红圈 / 灰色未作答。
 * 卡片只负责网格；点格子由宿主打开 [AnswerSheetPanel]（面板必须放在本卡片之外，避免被 LazyColumn 裁掉）。
 */
@Composable
internal fun AnswerSheetCard(
    cells: List<AnswerSheetCell>,
    onOpen: (AnswerSheetCell) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val summary = remember(cells) { answerSheetSummary(cells) }
    ECard(
        modifier = modifier.fillMaxWidth(),
        padding = PaddingValues(t.spacing.md),
        radius = t.radii.sm,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(s["learn.answer_sheet.title"], style = TextStyles.Micro, color = t.colors.muted)
                val summaryText = if (summary.submitted > 0) {
                    s.format(
                        "learn.answer_sheet.summary_submitted",
                        summary.correct,
                        summary.wrong,
                        summary.submitted,
                        summary.unanswered,
                    )
                } else {
                    s.format(
                        "learn.answer_sheet.summary",
                        summary.correct,
                        summary.wrong,
                        summary.unanswered,
                    )
                }
                EText(
                    text = summaryText,
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
            cells.chunked(GRID_COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                    row.forEach { cell ->
                        AnswerCell(cell = cell, modifier = Modifier.weight(1f), onOpen = onOpen)
                    }
                    repeat(GRID_COLUMNS - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            EText(
                text = s["learn.answer_sheet.hint"],
                style = TextStyles.Micro,
                color = t.colors.muted,
            )
        }
    }
}

@Composable
private fun AnswerCell(
    cell: AnswerSheetCell,
    modifier: Modifier,
    onOpen: (AnswerSheetCell) -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.xs)
    val background = when (cell.mark) {
        AnswerMark.Correct -> c.brandSoft
        AnswerMark.Wrong -> c.badBg
        AnswerMark.Submitted -> c.goldSoft
        AnswerMark.Unanswered -> c.card
    }
    val border = when (cell.mark) {
        AnswerMark.Correct -> c.brand
        AnswerMark.Wrong -> c.bad
        AnswerMark.Submitted -> c.goldDark
        AnswerMark.Unanswered -> c.line
    }
    val content = when (cell.mark) {
        AnswerMark.Correct -> c.brandInk
        AnswerMark.Wrong -> c.bad
        AnswerMark.Submitted -> c.goldDark
        AnswerMark.Unanswered -> c.muted
    }
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(CellHeight)
            .clip(shape)
            .background(background, shape)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = { onOpen(cell) },
            )
            .testTag(AnswerSheetTags.cell(cell.number)),
        contentAlignment = Alignment.Center,
    ) {
        EText(cell.number.toString(), style = TextStyles.Title, color = content, maxLines = 1)
        when (cell.mark) {
            AnswerMark.Correct -> EIcon(
                icon = EIcons.Check,
                tint = c.brand,
                modifier = Modifier.align(Alignment.TopEnd).padding(3.dp),
                size = MarkSize,
            )
            AnswerMark.Wrong -> Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(MarkSize)
                    .border(1.5.dp, c.bad, CircleShape),
            )
            AnswerMark.Submitted -> EIcon(
                icon = EIcons.Pen,
                tint = c.goldDark,
                modifier = Modifier.align(Alignment.TopEnd).padding(3.dp),
                size = MarkSize,
            )
            AnswerMark.Unanswered -> Unit
        }
    }
}

/**
 * 答题纸的底部面板：题干、你的答案、正确答案、听力重听（题干里的音频块）和「去错题本」。
 * [catalog] 用来渲染题干块（听力音频等）；[audio] 为空时音频块仍显示，但不会真的播放。
 */
@Composable
internal fun AnswerSheetPanel(
    cell: AnswerSheetCell,
    catalog: StepCatalog,
    audio: AudioPlayer?,
    onDismiss: () -> Unit,
    onGoMistakes: () -> Unit,
    pinyinDisplay: String = "new_words",
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val motion = LocalMotion.current
    val player = audio ?: AnswerSheetSilentAudio
    val host = remember(cell.step, catalog, player, pinyinDisplay, explainLang, motion) {
        AnswerSheetStepHost(
            explainLang = explainLang,
            motion = motion,
            audio = player,
            pinyinDisplay = pinyinDisplay,
            catalog = catalog,
        )
    }
    val yourAnswer = answerTextFor(cell.step, cell.answer?.response, null, catalog, s)
    val correctAnswer = answerTextFor(cell.step, null, expectedAnswerOf(cell), catalog, s)

    BottomSheet(onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EText(s.format("learn.answer_sheet.question", cell.number), style = TextStyles.H2, color = t.colors.ink)
            MarkLabel(cell.mark)
        }
        cell.step.instruction?.let { instruction ->
            EText(
                text = instruction[s.lang].ifBlank { instruction[explainLang] },
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Body,
                color = t.colors.ink2,
            )
        }
        // 题组小题：回看时在题干上方显示共享材料（面板一次只显示一题，不会重复）。
        cell.step.group?.let { group ->
            GroupSharedMaterial(
                group = group,
                catalog = catalog,
                host = host,
                modifier = Modifier.padding(top = t.spacing.md),
            )
        }
        if (cell.step.stem.isNotEmpty()) {
            StemColumn(
                blocks = cell.step.stem,
                catalog = catalog,
                host = host,
                modifier = Modifier.padding(top = t.spacing.md),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = t.spacing.md)
                .height(1.dp)
                .background(t.colors.line),
        )
        AnswerLine(
            label = s["learn.answer_sheet.your_answer"],
            value = yourAnswer ?: s["learn.answer_sheet.unanswered"],
        )
        correctAnswer?.let { text ->
            AnswerLine(
                label = s["learn.answer_sheet.correct_answer"],
                value = text,
                modifier = Modifier.padding(top = t.spacing.md),
            )
        }
        PrimaryButton(
            text = s["learn.answer_sheet.go_mistakes"],
            onClick = onGoMistakes,
            modifier = Modifier.padding(top = t.spacing.xl),
        )
    }
}

@Composable
private fun MarkLabel(mark: AnswerMark) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val (text, color) = when (mark) {
        AnswerMark.Correct -> s["learn.answer_sheet.correct"] to t.colors.brandInk
        AnswerMark.Wrong -> s["learn.answer_sheet.wrong"] to t.colors.bad
        AnswerMark.Submitted -> s["learn.answer_sheet.submitted"] to t.colors.goldDark
        AnswerMark.Unanswered -> s["learn.answer_sheet.unanswered"] to t.colors.muted
    }
    EText(text, style = TextStyles.Label, color = color, maxLines = 1)
}

@Composable
private fun AnswerLine(label: String, value: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        EText(label, style = TextStyles.Micro, color = t.colors.muted)
        EText(value, style = TextStyles.Body, color = t.colors.ink)
    }
}

/** 答题纸面板用的宿主：只渲染题干块，不接收作答；没有录音能力。 */
private class AnswerSheetStepHost(
    override val explainLang: LangCode,
    override val motion: MotionLevel,
    override val audio: AudioPlayer,
    override val pinyinDisplay: String,
    private val catalog: StepCatalog,
) : StepHost {
    override val mode: StepMode = StepMode.Learn
    override val recorder: Recorder = AnswerSheetSilentRecorder

    override fun onResponse(response: Any?) = Unit

    override fun requestSubmit() = Unit

    override fun optionRenderer(type: String): OptionRenderer? = catalog.options[type]
}

private object AnswerSheetSilentAudio : AudioPlayer {
    override val state: StateFlow<AudioState> = MutableStateFlow(AudioState.Idle)

    override fun play(ref: MediaRef, speed: Float) = Unit

    override fun pause() = Unit

    override fun stop() = Unit
}

private object AnswerSheetSilentRecorder : Recorder {
    override val level: Flow<Float> = emptyFlow()

    override suspend fun hasPermission(): Boolean = false

    override suspend fun requestPermission(): Boolean = false

    override suspend fun start(): Boolean = false

    override suspend fun stop(): Recording? = null
}
