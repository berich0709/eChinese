package com.echinese.engine.lesson.ui.ai

import androidx.compose.runtime.Immutable
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.content.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.answerTextFor
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.encodeResponse
import kotlinx.serialization.json.JsonObject

/** 反馈条上「问 AI 为什么」入口的三种状态：不显示 / 可用 / 离线置灰。 */
internal enum class AskAiState { Hidden, Enabled, NeedsInternet }

/**
 * 入口状态只由「有没有 AI 服务」和「是否联网」决定：
 * 考试模式或没接入 AI 时 [LessonAi] 为 null（隐藏），离线时保留入口但置灰并提示。
 */
internal fun askAiState(available: Boolean, online: Boolean): AskAiState = when {
    !available -> AskAiState.Hidden
    !online -> AskAiState.NeedsInternet
    else -> AskAiState.Enabled
}

/** 课时讲解的对话线程 id（AiService 约定）：explain/<stepId>。 */
internal fun explainThreadId(stepId: String): String = "explain/$stepId"

/** 两个追问 chip 的文案 key；文案在 LessonStrings，由界面按当前语言取。 */
internal const val FollowUpExampleKey = "lesson.ai.chip.example"
internal const val FollowUpSimpleKey = "lesson.ai.chip.simple"

/** 流式失败的原因对应的界面文案 key（三语一致）。 */
internal fun aiFailureMessageKey(failure: AiFailure): String = when (failure) {
    AiFailure.Offline -> "lesson.ai.failure.offline"
    AiFailure.QuotaExceeded -> "lesson.ai.failure.quota"
    AiFailure.Unavailable -> "lesson.ai.failure.unavailable"
}

/** 打开面板时发给 AI 的快照：题目、作答、标准答案文字、讲解语言。 */
internal data class AiExplainRequest(
    val stepId: String,
    val step: Step,
    val response: JsonObject?,
    val answerText: String?,
    val lang: LangCode,
)

/**
 * 从课时状态组装 explain 参数。作答用插件自己的编码（和判分上报同一份 JSON），
 * 标准答案文字复用反馈条的转换规则（含判断题布尔答案）；插件抛异常时降级为 null，不阻断讲解。
 */
internal fun aiExplainRequest(state: LessonState, lang: LangCode, strings: Strings): AiExplainRequest {
    val playable = state.resolution as? Resolution.Playable
    val expected = (state.result as? ScoreResult.Graded)?.detail?.get("expected")
    return AiExplainRequest(
        stepId = state.step.id,
        step = state.step,
        response = state.response?.let { response ->
            playable?.let { p ->
                try {
                    encodeResponse(p.plugin, response)
                } catch (_: Exception) {
                    null
                }
            }
        },
        answerText = answerTextFor(playable, expected, strings),
        lang = lang,
    )
}

/** 空行分段；段内的单换行保留（纯文本，不解析 Markdown）。 */
private val ParagraphSeparator = Regex("\\n[ \\t]*\\n")

internal fun aiParagraphs(text: String): List<String> =
    text.split(ParagraphSeparator).map { it.trim() }.filter { it.isNotEmpty() }

/** 面板的不可变界面状态。消息是已完成的历史，[streamingText] 是正在流式接收的这一条。 */
@Immutable
internal data class AiExplainUiState(
    val messages: List<AiMessage> = emptyList(),
    val streamingText: String = "",
    val input: String = "",
    val busy: Boolean = false,
    val failure: AiFailure? = null,
) {
    val canSend: Boolean get() = !busy && input.isNotBlank()
}
