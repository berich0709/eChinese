package com.echinese.feature.practice.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.ai.AiTextQuestion
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.kit.OptionCard

/**
 * 读后练习：进度条 + 题干 + 单选选项 + 判分反馈；底部「下一题 / 看结果」。
 * 选项样式复用引擎的选择卡片（[OptionCard]），答对绿、答错红，其余置灰。
 */
@Composable
internal fun AiTextQuizBody(
    state: AiTextUiState,
    text: AiText,
    onSelectAnswer: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val quiz = state.quiz ?: return
    val question = text.questions.getOrNull(quiz.index) ?: return
    val last = quiz.index + 1 >= text.questions.size
    Column(modifier.fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.sm,
                bottom = t.spacing.md,
            ),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            item(key = "progress") {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    EText(
                        text = s.format("discover.text.quiz.progress", quiz.index + 1, text.questions.size),
                        style = TextStyles.Micro,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                    MiniBar(
                        progress = (quiz.index + 1).toFloat() / text.questions.size,
                        modifier = Modifier.weight(1f),
                        color = t.colors.ai,
                    )
                }
            }
            item(key = "prompt") {
                EText(
                    text = question.prompt,
                    style = TextStyles.SerifTitle.copy(fontSize = 22.sp, lineHeight = 32.sp),
                    color = t.colors.ink,
                    maxLines = 4,
                )
            }
            itemsIndexed(
                items = question.options,
                key = { index, _ -> "option-$index" },
            ) { index, option ->
                OptionCard(
                    visual = optionVisual(quiz, question, index),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectAnswer(index) },
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OptionLetter(index = index, visual = optionVisual(quiz, question, index))
                        Spacer(Modifier.width(12.dp))
                        EText(
                            text = option,
                            modifier = Modifier.weight(1f),
                            style = TextStyles.Title,
                            color = t.colors.ink,
                            maxLines = 3,
                        )
                    }
                }
            }
            if (quiz.revealed) {
                item(key = "feedback") { QuizFeedback(quiz = quiz, question = question) }
            } else {
                item(key = "hint") {
                    EText(
                        text = s["discover.text.quiz.choose"],
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        ) {
            PrimaryButton(
                text = s[if (last) "discover.text.quiz.result" else "discover.text.quiz.next"],
                onClick = onNextQuestion,
                enabled = quiz.revealed,
            )
        }
    }
}

/** 选项状态：作答前只区分选中；判分后正确答案绿、错选红、其余灰。 */
private fun optionVisual(quiz: AiTextQuizState, question: AiTextQuestion, index: Int): OptionVisual = when {
    !quiz.revealed -> if (index == quiz.selected) OptionVisual.Selected else OptionVisual.Normal
    index == question.answerIndex -> OptionVisual.Right
    index == quiz.selected -> OptionVisual.Wrong
    else -> OptionVisual.Disabled
}

@Composable
private fun OptionLetter(index: Int, visual: OptionVisual) {
    val t = LocalTokens.current
    val background = when (visual) {
        OptionVisual.Right -> t.colors.ok
        OptionVisual.Wrong -> t.colors.bad
        OptionVisual.Selected -> t.colors.ai
        else -> t.colors.bg
    }
    val content = when (visual) {
        OptionVisual.Right, OptionVisual.Wrong, OptionVisual.Selected -> t.colors.onBrand
        else -> t.colors.muted
    }
    Box(
        Modifier.size(28.dp).background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        EText(text = ('A' + index).toString(), style = TextStyles.Small, color = content, maxLines = 1)
    }
}

/** 判分反馈：答对绿底，答错红底并给出正确选项文字。 */
@Composable
private fun QuizFeedback(quiz: AiTextQuizState, question: AiTextQuestion) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val correct = quiz.selected == question.answerIndex
    val color = if (correct) t.colors.ok else t.colors.bad
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.md,
        borderColor = color,
        background = if (correct) t.colors.okBg else t.colors.badBg,
        padding = PaddingValues(t.spacing.md),
    ) {
        EText(
            text = if (correct) {
                s["discover.text.quiz.correct"]
            } else {
                s.format("discover.text.quiz.wrong", aiTextAnswerText(question))
            },
            style = TextStyles.Body,
            color = color,
            maxLines = 3,
        )
    }
}
