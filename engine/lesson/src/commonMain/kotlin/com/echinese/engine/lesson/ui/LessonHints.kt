package com.echinese.engine.lesson.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.api.StepMode

/** 提示按钮与展开面板的测试 tag（截图测试 / 交互测试用）。 */
internal object LessonHintTags {
    const val Button = "lesson_hint_button"
    const val Panel = "lesson_hint_panel"
}

/**
 * 课时页的题目提示（CC-6）：学习 / 复习模式下，题目下方有后端 Question.hints 时显示「提示」按钮，
 * 点一次展开下一条；考试模式不显示。展开时用 [onHintUsed] 回报序号（0 起），由页面记 hint_used 事件。
 * 提示文字跟随讲解语言，空文本不显示；换题时收起。
 */
@Composable
internal fun LessonHints(
    hints: List<LocalizedText>,
    explainLang: LangCode,
    mode: StepMode,
    onHintUsed: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 考试模式不给提示（正式考试不允许查看提示）。
    if (mode == StepMode.Exam) return
    val texts = remember(hints, explainLang) { hintTexts(hints, explainLang) }
    if (texts.isEmpty()) return
    var shown by remember(hints) { mutableIntStateOf(0) }
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        if (shown > 0) {
            ECard(
                modifier = Modifier.fillMaxWidth().testTag(LessonHintTags.Panel),
                borderColor = t.colors.gold,
                background = t.colors.goldSoft,
                radius = t.radii.xl,
                padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    EText(s["lesson.hint"], style = TextStyles.Label, color = t.colors.goldDark, maxLines = 1)
                    texts.take(shown).forEach { text ->
                        EText(text, style = TextStyles.Body, color = t.colors.ink2)
                    }
                }
            }
        }
        if (shown < texts.size) {
            Chip(
                text = s["lesson.hint"],
                modifier = Modifier.testTag(LessonHintTags.Button),
                tone = ChipTone.Brand,
                icon = EIcons.Spark,
                onClick = {
                    onHintUsed(shown)
                    shown += 1
                },
            )
        }
    }
}

/** 当前讲解语言下要显示的提示：去掉空文本，保持后端顺序。 */
internal fun hintTexts(hints: List<LocalizedText>, explainLang: LangCode): List<String> =
    hints.map { it[explainLang].trim() }.filter { it.isNotEmpty() }
