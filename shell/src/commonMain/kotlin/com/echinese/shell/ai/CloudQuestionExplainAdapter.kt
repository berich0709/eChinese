package com.echinese.shell.ai

import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.CloudAiExplainChips
import com.echinese.core.data.ai.CloudAiQuestionExplainRequest
import com.echinese.core.data.ai.CloudAiQuestionExplainResponseDto
import com.echinese.core.data.ai.CloudAiQuotaSnapshotDto
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.ai.CloudLearningAiApi
import com.echinese.core.data.ai.normalizeCloudLocale
import com.echinese.core.data.api.AiService
import com.echinese.core.data.net.ApiAuth
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.account.Session
import com.echinese.core.model.ai.AiCapabilities
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiSlots
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * 真实 C 端 AI 错题追问适配器（REQ-024）：
 *
 * - 识别 `step.after_answer` / `notebook.item` payload 中的后端题 ID（`lesson_question` 或 `exam_review`）；
 * - 已登录且带有效后端题元数据时优先调 `POST /v1/learning/ai/question-explain` 并附带剩余配额；
 * - 遇到未登录 / 游客 / 本地 Mock 题 / 404 / 422 / 离线时无缝回退既有 [AiService]；
 * - 遇到 429 配额耗尽时明确展示配额提示，不用本地 Mock 掩盖。
 */

private val SEMVER_REGEX = Regex("""^\d+\.\d+\.\d+$""")

private val BACKEND_EXPLAIN_CHIPS = listOf(
    CloudAiExplainChips.WHY_WRONG,
    CloudAiExplainChips.DAILY_EXAMPLES,
    CloudAiExplainChips.WORD_BREAKDOWN,
)

/** 尝试将插槽上下文构造成后端 `POST /v1/learning/ai/question-explain` 请求；不满足后端题条件返回 null。 */
internal fun buildCloudQuestionExplainRequest(
    slot: String,
    capability: String,
    payload: JsonObject,
    fallbackCourseId: String,
    explainLang: String,
): CloudAiQuestionExplainRequest? {
    if (slot != AiSlots.STEP_AFTER_ANSWER && slot != AiSlots.NOTEBOOK_ITEM) return null
    val chipId = mapCapabilityToChipId(capability) ?: return null
    val questionId = payload.stringField("questionId")
        ?: payload.stringField("stepId")
        ?: payload.stringField("lastWrongItemId")
        ?: return null
    val pointId = payload.stringField("pointId")
    val locale = normalizeCloudLocale(payload.stringField("lang") ?: explainLang)

    val attemptId = payload.stringField("attemptId")
    if (attemptId != null) {
        return CloudAiQuestionExplainRequest.ExamReview(
            attemptId = attemptId,
            questionId = questionId,
            pointId = pointId,
            locale = locale,
            chipId = chipId,
        )
    }

    val contentVersion = payload.stringField("contentVersion") ?: return null
    if (!SEMVER_REGEX.matches(contentVersion)) return null
    val lessonId = payload.stringField("lessonId") ?: return null
    val courseId = payload.stringField("courseId") ?: fallbackCourseId.trim().takeIf { it.isNotEmpty() } ?: return null
    val userResponse = payload["userResponse"]
        ?: payload["answer"]
        ?: JsonNull
    return CloudAiQuestionExplainRequest.LessonQuestion(
        courseId = courseId,
        contentVersion = contentVersion,
        lessonId = lessonId,
        questionId = questionId,
        pointId = pointId,
        userResponse = userResponse,
        locale = locale,
        chipId = chipId,
    )
}

internal fun mapCapabilityToChipId(capability: String): String? = when (capability) {
    CloudAiExplainChips.WHY_WRONG, AiCapabilities.EXPLAIN, AiCapabilities.REASON -> CloudAiExplainChips.WHY_WRONG
    CloudAiExplainChips.DAILY_EXAMPLES, AiCapabilities.EXAMPLES -> CloudAiExplainChips.DAILY_EXAMPLES
    CloudAiExplainChips.WORD_BREAKDOWN -> CloudAiExplainChips.WORD_BREAKDOWN
    else -> null
}

/** 当前芯片以外的另外 2 个云端追问芯片，直接放进 AiCard 底部动作栏。 */
internal fun alternativeExplainChips(currentChipId: String): List<String> =
    BACKEND_EXPLAIN_CHIPS.filter { it != currentChipId }

/** 将服务端结构化错题讲解拼成紧凑可读的多段正文。 */
internal fun formatCloudExplainText(
    response: CloudAiQuestionExplainResponseDto,
    strings: Strings,
): String = buildString {
    if (response.headline.isNotBlank()) {
        append(response.headline.trim())
    }
    if (response.explanation.isNotBlank()) {
        if (isNotEmpty()) append("\n\n")
        append(response.explanation.trim())
    }
    response.grammarWatchout?.trim()?.takeIf { it.isNotEmpty() }?.let { tip ->
        if (isNotEmpty()) append("\n\n")
        append(strings["ai.explain.watchout"])
        append(": ")
        append(tip)
    }
    if (response.examples.isNotEmpty()) {
        if (isNotEmpty()) append("\n\n")
        append(strings["ai.explain.examples"])
        response.examples.forEach { ex ->
            append("\n• ")
            append(ex.hanzi.trim())
            if (ex.pinyin.isNotBlank()) append(" (${ex.pinyin.trim()})")
            if (ex.translation.isNotBlank()) append(" — ${ex.translation.trim()}")
        }
    }
    if (response.wordBreakdown.isNotEmpty()) {
        if (isNotEmpty()) append("\n\n")
        append(strings["ai.explain.words"])
        response.wordBreakdown.forEach { w ->
            append("\n• ")
            append(w.word.trim())
            if (w.pinyin.isNotBlank()) append(" [${w.pinyin.trim()}]")
            if (w.meaning.isNotBlank()) append(" ${w.meaning.trim()}")
        }
    }
}

/** 融合执行：满足条件时先走真实云端错题追问，不满足或 404/未登录/失败时无缝回退既有 [AiService]。 */
internal suspend fun resolveAiSlotContent(
    slot: String,
    capability: String,
    payload: JsonObject,
    explainLang: String,
    courseId: String,
    strings: Strings,
    localAi: AiService,
    cloudLearningAi: CloudLearningAiApi?,
    session: Session?,
): SlotResultUi {
    val cloudRequest = if (cloudLearningAi != null && ApiAuth.bearerToken(session) != null) {
        buildCloudQuestionExplainRequest(
            slot = slot,
            capability = capability,
            payload = payload,
            fallbackCourseId = courseId,
            explainLang = explainLang,
        )
    } else {
        null
    }
    if (cloudLearningAi != null && cloudRequest != null) {
        when (val remote = cloudLearningAi.explainQuestion(session, cloudRequest)) {
            is CloudAiResult.Success -> {
                val formatted = formatCloudExplainText(remote.value, strings)
                if (formatted.isNotBlank()) {
                    return SlotResultUi.Done(
                        text = formatted,
                        quota = remote.value.quota,
                        actionsOverride = alternativeExplainChips(remote.value.chipId),
                    )
                }
            }
            is CloudAiResult.Failure -> {
                if (remote.error.kind == CloudAiErrorKind.QuotaExceeded ||
                    remote.error.kind == CloudAiErrorKind.RateLimited
                ) {
                    return SlotResultUi.Failed(AiFailure.QuotaExceeded)
                }
                // 404 / 未部署 / 非课内真题 / 401 / 403 / 离线：无缝回退既有 AiService。
            }
        }
    }

    val text = StringBuilder()
    var failure: AiFailure? = null
    val context = AiContext(lang = explainLang, courseId = courseId)
    val localCapability = when (capability) {
        CloudAiExplainChips.WHY_WRONG, CloudAiExplainChips.WORD_BREAKDOWN -> AiCapabilities.EXPLAIN
        CloudAiExplainChips.DAILY_EXAMPLES -> AiCapabilities.EXAMPLES
        else -> capability
    }
    try {
        localAi.slot(slot, localCapability, context, payload).collect { chunk ->
            when (chunk) {
                is AiChunk.Delta -> text.append(chunk.text)
                is AiChunk.Failed -> failure = chunk.reason
                AiChunk.Done -> Unit
                is AiChunk.Correction -> Unit
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        failure = AiFailure.Unavailable
    }
    val reason = failure
    return when {
        reason != null -> SlotResultUi.Failed(reason)
        text.isNotBlank() -> SlotResultUi.Done(text.toString())
        else -> SlotResultUi.Failed(AiFailure.Unavailable)
    }
}

private fun JsonObject.stringField(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }
