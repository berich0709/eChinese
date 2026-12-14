package com.echinese.engine.lesson.ui

import com.echinese.core.designsystem.components.ai.AI_SLOT_PAYLOAD_EXPAND
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.encodeResponse
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 「报错」的本地学习事件（还没有服务端工单，先记下来）。 */
internal const val EVENT_REPORT_ERROR = "report_error"

/**
 * step.after_answer 插槽的 payload：题目、用户作答文字、标准答案文字、是否正确、讲解语言。
 * 用户作答文字优先用插件的 answerText（单选把 id 换成「菜单 càidān」），失败时留空，不让卡片崩溃。
 * [expand] 是「这题不懂」：要求宿主跳过入口直接请求。
 */
internal fun feedbackAiPayload(
    state: LessonState,
    host: StepHost,
    strings: Strings,
    expand: Boolean,
): JsonObject? {
    val playable = state.resolution as? Resolution.Playable ?: return null
    val graded = state.result as? ScoreResult.Graded ?: return null
    val answerJson = try {
        state.response?.let { encodeResponse(playable.plugin, it) }
    } catch (_: Exception) {
        null
    }
    val answer = answerTextFor(playable, answerJson?.get("answer"), strings)
    val expected = answerTextFor(playable, graded.detail?.get("expected"), strings)
    return buildJsonObject {
        put("stepId", playable.step.id)
        put("stepType", playable.step.type)
        put("kind", playable.step.kind.orEmpty())
        put("correct", graded.correct)
        put("answer", answer.orEmpty())
        put("expected", expected.orEmpty())
        put("instruction", playable.step.instruction?.get(host.explainLang).orEmpty())
        put("lang", host.explainLang)
        if (expand) put(AI_SLOT_PAYLOAD_EXPAND, true)
    }
}
