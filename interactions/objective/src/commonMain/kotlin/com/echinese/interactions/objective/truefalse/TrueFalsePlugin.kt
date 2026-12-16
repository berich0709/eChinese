package com.echinese.interactions.objective.truefalse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.EJson
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.LocalOptionStyle
import com.echinese.engine.step.kit.OptionCard
import com.echinese.engine.step.kit.OptionStyle
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * 判断题 payload：后端 choice（mode=binary）两个选项的 feedback（CC-6）。
 * 旧数据 / 演示内容为空对象；坏数据按没有 feedback 处理。
 */
data class TrueFalsePayload(
    val feedbackTrue: LocalizedText? = null,
    val feedbackFalse: LocalizedText? = null,
)

/**
 * 判断题 true_false（HSK 听力第二部分）：两个并排的大按钮，对 ✓ / 错 ✗。
 *
 * payload 可带两个选项的 feedback；题干（音频 + 汉字）和判分规则（exact，spec.answer 为布尔）都来自步骤数据。
 * 作答编码为 {"answer": true|false}；未选时插件不上报，由引擎禁用「检查」。
 * 插件只负责两个按钮的界面和选中态，判分、计时、反馈、按钮都由引擎负责。
 */
object TrueFalsePlugin : StepPlugin<TrueFalsePayload, Boolean> {
    override val type = "true_false"
    override val answerable = true

    /** 对 / 错只有一个选择，学习 / 复习模式点选后立即判分。 */
    override val submitOnSelect = true

    override fun decode(payload: JsonObject): TrueFalsePayload = TrueFalsePayload(
        feedbackTrue = feedbackOf(payload["feedbackTrue"]),
        feedbackFalse = feedbackOf(payload["feedbackFalse"]),
    )

    override fun encodeResponse(response: Boolean): JsonObject =
        JsonObject(mapOf("answer" to JsonPrimitive(response)))

    /** 恢复草稿 / 考试回看：只认 answer 布尔；缺失或坏数据按未选处理，不崩溃。 */
    override fun decodeResponse(json: JsonObject): Boolean =
        (json["answer"] as? JsonPrimitive)?.booleanOrNull ?: false

    @Composable
    override fun Content(payload: TrueFalsePayload, state: StepUiState<Boolean>, host: StepHost) {
        val t = LocalTokens.current
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            AnswerButton(
                answer = true,
                payload = payload,
                state = state,
                host = host,
                modifier = Modifier.weight(1f),
            )
            AnswerButton(
                answer = false,
                payload = payload,
                state = state,
                host = host,
                modifier = Modifier.weight(1f),
            )
        }
    }

    /** 对 / 错按钮：沿用单选题的选项卡片（考试页由页面切换为考试风格），图标 + 文案。 */
    @Composable
    private fun AnswerButton(
        answer: Boolean,
        payload: TrueFalsePayload,
        state: StepUiState<Boolean>,
        host: StepHost,
        modifier: Modifier,
    ) {
        val t = LocalTokens.current
        val visual = TrueFalseLogic.visualOf(answer, state.response, state.phase, host.mode, state.result)
        val exam = LocalOptionStyle.current == OptionStyle.Exam
        val tint = when (visual) {
            OptionVisual.Selected -> if (exam) t.colors.exam else t.colors.brand
            OptionVisual.Right -> t.colors.ok
            OptionVisual.Wrong -> t.colors.bad
            OptionVisual.Normal, OptionVisual.Disabled -> t.colors.ink2
        }
        val label = str(if (answer) "objective.tf.true" else "objective.tf.false")
        // 已检查后，被选中的按钮下方显示它的选项 feedback（CC-6）；考试模式不显示。
        val feedback = (if (answer) payload.feedbackTrue else payload.feedbackFalse)
            ?.get(host.explainLang)
            ?.trim()
            .orEmpty()
        val showFeedback = state.phase != StepPhase.Answering &&
            host.mode != StepMode.Exam &&
            state.response == answer &&
            feedback.isNotEmpty()
        OptionCard(
            visual = visual,
            modifier = modifier,
            onClick = { if (state.phase == StepPhase.Answering) host.onResponse(answer) },
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = t.spacing.sm, vertical = t.spacing.xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                EIcon(
                    icon = if (answer) EIcons.Check else EIcons.X,
                    tint = tint,
                    size = 40.dp,
                )
                EText(label, style = TextStyles.H2, color = tint, maxLines = 1)
                if (showFeedback) {
                    EText(feedback, style = TextStyles.Small, color = t.colors.ink2)
                }
            }
        }
    }

    /** 选项 feedback（LocalizedText 对象）：空对象 / 坏数据 / 全空文本都按没有处理。 */
    private fun feedbackOf(element: JsonElement?): LocalizedText? {
        val json = element as? JsonObject ?: return null
        val text = runCatching { EJson.decodeFromJsonElement(LocalizedText.serializer(), json) }.getOrNull()
            ?: return null
        return text.takeIf { candidate -> candidate.values.any { (_, value) -> value.isNotBlank() } }
    }
}
