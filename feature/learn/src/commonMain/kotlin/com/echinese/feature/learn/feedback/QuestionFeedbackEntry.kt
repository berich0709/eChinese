package com.echinese.feature.learn.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlin.reflect.KClass

private val FeedbackReasonKeys = listOf(
    "learn.feedback.tag.audio",
    "learn.feedback.tag.pinyin",
    "learn.feedback.tag.translation",
    "learn.feedback.tag.answer",
    "learn.feedback.tag.other",
)

/** Figma R-19 课内一键题目纠错抽屉（[Route.QuestionFeedbackRoute]，底部弹窗面板）。 */
class QuestionFeedbackEntry : ScreenEntry {
    override val route: KClass<out Route> = Route.QuestionFeedbackRoute::class
    override val sheet: Boolean = true

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val target = route as Route.QuestionFeedbackRoute
        val t = LocalTokens.current
        val s = LocalStrings.current
        var selectedKey by remember(target.stepId) { mutableStateOf(FeedbackReasonKeys.first()) }
        var note by remember(target.stepId) { mutableStateOf("") }
        var submitted by remember(target.stepId) { mutableStateOf(false) }

        BottomSheet(onDismiss = nav::back) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EText(s["learn.feedback.title"], style = TextStyles.H2, color = t.colors.ink)
                if (target.title.isNotBlank()) {
                    EText(target.title, style = TextStyles.Micro, color = t.colors.brandInk, maxLines = 1)
                }
                if (submitted) {
                    EText(s["learn.feedback.done"], style = TextStyles.Body, color = t.colors.okDark)
                    PrimaryButton(
                        text = s["learn.lesson.today_done.continue"],
                        onClick = nav::back,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    EText(s["learn.feedback.subtitle"], style = TextStyles.Small, color = t.colors.muted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FeedbackReasonKeys.forEach { key ->
                            Chip(
                                text = s[key],
                                tone = if (key == selectedKey) ChipTone.Brand else ChipTone.Grey,
                                onClick = { selectedKey = key },
                            )
                        }
                    }
                    ETextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = s["learn.feedback.note_hint"],
                    )
                    PrimaryButton(
                        text = s["learn.feedback.submit"],
                        onClick = { submitted = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
