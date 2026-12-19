package com.echinese.engine.step.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.OptionVisual

/*
 * 选择题（single_choice / multi_choice）共用的界面件：A/B/C 字母徽章与提交后的答案标签。
 * 两个插件都依赖 engine:step 的 kit，不互相引用。
 */

/** 选项字母序号：0 → A、1 → B …… 超过 26 个选项按表格列名继续 AA / AB（正常题目用不到）。 */
fun optionLetter(index: Int): String {
    if (index < 0) return ""
    var n = index
    val letters = StringBuilder()
    while (n >= 0) {
        letters.append(('A' + n % 26))
        n = n / 26 - 1
    }
    return letters.toString().reversed()
}

/** 提交后的可见文字标签（对齐网页 answer-marks：不靠颜色也能读出哪项是自己的 / 正确的）。 */
enum class AnswerMarkKind { YourAnswer, CorrectAnswer }

/** 标签语义色调：绿 = 对、红 = 错、中性 = 考试模式只标「你的答案」不透露对错。 */
enum class AnswerMarkTone { Success, Danger, Neutral }

@Immutable
data class AnswerMarkSpec(val kind: AnswerMarkKind, val tone: AnswerMarkTone)

/**
 * 一个选项提交后的标签（对齐网页 choice.tsx 的 optionMark / answerMarkMode）：
 * - 整题答对：只给选中项标「你的答案」（绿）；
 * - 答错 / 部分分：正确项标「正确答案」（绿），选中的正确项标「你的答案」（绿），选中的错误项标「你的答案」（红）；
 * - 考试模式：只给选中项标「你的答案」（中性），不显示对错；
 * - 尚未判分（[graded] 为 false）或不知道是否正确（[correct] 为 null 且非全对）时不标。
 */
fun choiceAnswerMark(
    selected: Boolean,
    correct: Boolean?,
    allCorrect: Boolean,
    graded: Boolean,
    exam: Boolean,
): AnswerMarkSpec? {
    if (exam) return if (selected) AnswerMarkSpec(AnswerMarkKind.YourAnswer, AnswerMarkTone.Neutral) else null
    if (!graded) return null
    if (allCorrect) return if (selected) AnswerMarkSpec(AnswerMarkKind.YourAnswer, AnswerMarkTone.Success) else null
    return when (correct) {
        true -> if (selected) {
            AnswerMarkSpec(AnswerMarkKind.YourAnswer, AnswerMarkTone.Success)
        } else {
            AnswerMarkSpec(AnswerMarkKind.CorrectAnswer, AnswerMarkTone.Success)
        }
        false -> if (selected) AnswerMarkSpec(AnswerMarkKind.YourAnswer, AnswerMarkTone.Danger) else null
        null -> null
    }
}

/** 选项行左侧的字母徽章 A/B/C…：选中态画在徽章上（选中品牌色，判后按对错绿 / 红）。 */
@Composable
fun OptionLetterBadge(
    index: Int,
    visual: OptionVisual,
    modifier: Modifier = Modifier,
    stateText: String? = null,
) {
    val t = LocalTokens.current
    val exam = LocalOptionStyle.current == OptionStyle.Exam
    val highlighted = visual == OptionVisual.Selected || visual == OptionVisual.Right || visual == OptionVisual.Wrong
    val fill = when {
        exam && visual == OptionVisual.Selected -> t.colors.exam
        visual == OptionVisual.Selected -> t.colors.brand
        visual == OptionVisual.Right -> t.colors.ok
        visual == OptionVisual.Wrong -> t.colors.bad
        exam -> t.colors.card
        else -> t.colors.bg
    }
    val ink = when {
        highlighted -> t.colors.onBrand
        exam -> t.colors.exam
        else -> t.colors.muted
    }
    val shape = CircleShape
    val ring = if (exam && !highlighted) Modifier.border(1.5.dp, t.colors.line, shape) else Modifier
    val stateModifier = if (stateText != null) Modifier.semantics { stateDescription = stateText } else Modifier
    Box(
        modifier
            .size(30.dp)
            .then(stateModifier)
            .background(fill, shape)
            .then(ring),
        contentAlignment = Alignment.Center,
    ) {
        EText(optionLetter(index), style = TextStyles.Small, color = ink, maxLines = 1)
    }
}

/**
 * 答案标签（小号胶囊，11sp）：绿 = 对 / 红 = 错 / 中性 = 考试模式的「你的答案」。
 * 文案键由 multi_choice 的文案表提供（它已在 shell 注册，单选 / 多选共用同一份三语文案）。
 */
@Composable
fun ChoiceAnswerMark(spec: AnswerMarkSpec?, modifier: Modifier = Modifier) {
    if (spec == null) return
    val label = when (spec.kind) {
        AnswerMarkKind.YourAnswer -> str("multichoice.your_answer")
        AnswerMarkKind.CorrectAnswer -> str("multichoice.correct_answer")
    }
    val tone = spec.tone
    val t = LocalTokens.current
    val (container, content) = when (tone) {
        AnswerMarkTone.Success -> t.colors.okBg to t.colors.okDark
        AnswerMarkTone.Danger -> t.colors.badBg to t.colors.badDark
        AnswerMarkTone.Neutral -> t.colors.brandSoft to t.colors.brandInk
    }
    val shape = RoundedCornerShape(t.radii.sm)
    Box(
        modifier
            .clip(shape)
            .background(container, shape)
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        EText(label, style = TextStyles.Micro, color = content, maxLines = 1)
    }
}
