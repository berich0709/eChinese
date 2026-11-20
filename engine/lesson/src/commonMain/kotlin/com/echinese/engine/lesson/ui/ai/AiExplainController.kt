package com.echinese.engine.lesson.ui.ai

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.AiService
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 课时内 AI 讲解的状态持有者。由面板 `remember` 一份：
 * - 第一次打开时先读本机线程 `explain/<stepId>`；有历史就接着聊，没有就请老师讲一遍；
 * - 追问把用户消息写入线程，再用整段历史调 [AiService.reply]；
 * - 流式过程中每个 [AiChunk.Delta] 都更新 [state]，[AiChunk.Done] 后把完整回复写入线程。
 *
 * 不持有数据层以外的依赖；取消（离开组合）不会把半截回复写进线程。
 */
@Stable
internal class AiExplainController(
    private val ai: AiService,
    private val scope: CoroutineScope,
) {
    var state by mutableStateOf(AiExplainUiState())
        private set

    private val conversation = mutableListOf<AiMessage>()
    private var request: AiExplainRequest? = null
    private var job: Job? = null
    private var lastWasReply = false

    /** 打开面板：同一道题只初始化一次，之后关闭再打开沿用当前对话。 */
    fun open(request: AiExplainRequest) {
        if (this.request?.stepId == request.stepId) return
        this.request = request
        conversation.clear()
        state = AiExplainUiState(busy = true)
        job?.cancel()
        job = scope.launch {
            val history = loadHistory(request.stepId)
            conversation += history
            state = state.copy(messages = history)
            when {
                history.isEmpty() -> explain(request)
                history.last().role == AiRole.User -> reply(request, history)
                else -> state = state.copy(busy = false)
            }
        }
    }

    fun onInputChange(text: String) {
        if (state.busy) return
        state = state.copy(input = text)
    }

    /** 发送输入框里的内容；追问 chip 直接传自己的文案。 */
    fun send(text: String = state.input) {
        val req = request ?: return
        val question = text.trim()
        if (question.isEmpty() || state.busy) return
        val message = AiMessage(id = "", role = AiRole.User, text = question, atMs = 0)
        conversation += message
        state = state.copy(
            input = "",
            messages = conversation.toList(),
            busy = true,
            failure = null,
            streamingText = "",
        )
        job?.cancel()
        job = scope.launch {
            appendSafe(explainThreadId(req.stepId), message)
            reply(req, conversation.toList())
        }
    }

    /** 失败后重试：上一次是追问就重发回复，否则重新请求讲解。 */
    fun retry() {
        val req = request ?: return
        if (state.busy) return
        state = state.copy(busy = true, failure = null, streamingText = "")
        job?.cancel()
        job = scope.launch {
            if (lastWasReply && conversation.any { it.role == AiRole.User }) {
                reply(req, conversation.toList())
            } else {
                explain(req)
            }
        }
    }

    private suspend fun explain(req: AiExplainRequest) {
        lastWasReply = false
        state = state.copy(busy = true, failure = null, streamingText = "")
        stream(req, requestExplain(req))
    }

    private suspend fun reply(req: AiExplainRequest, history: List<AiMessage>) {
        lastWasReply = true
        state = state.copy(busy = true, failure = null, streamingText = "")
        stream(req, requestReply(req, history))
    }

    private suspend fun requestExplain(req: AiExplainRequest): Flow<AiChunk>? = try {
        ai.explain(req.step, req.response, req.answerText, AiContext(lang = req.lang))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun requestReply(req: AiExplainRequest, history: List<AiMessage>): Flow<AiChunk>? = try {
        ai.reply(history, AiContext(lang = req.lang))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private suspend fun loadHistory(stepId: String): List<AiMessage> = try {
        ai.thread(explainThreadId(stepId)).first()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    /**
     * 收集流式回复：Delta 累积到 [AiExplainUiState.streamingText]，Done 后整条写入线程。
     * 失败时保留已经收到的文字，并显示失败原因；空回复按 Unavailable 处理。
     */
    private suspend fun stream(req: AiExplainRequest, chunks: Flow<AiChunk>?) {
        if (chunks == null) {
            state = state.copy(busy = false, streamingText = "", failure = AiFailure.Unavailable)
            return
        }
        var text = ""
        var correction: AiCorrection? = null
        var failure: AiFailure? = null
        try {
            chunks.collect { chunk ->
                when (chunk) {
                    is AiChunk.Delta -> {
                        text += chunk.text
                        state = state.copy(streamingText = text, busy = true)
                    }
                    is AiChunk.Correction -> correction = chunk.correction
                    AiChunk.Done -> Unit
                    is AiChunk.Failed -> failure = chunk.reason
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failure = AiFailure.Unavailable
        }
        if (text.isNotBlank()) commit(req, text, correction)
        state = state.copy(
            streamingText = "",
            busy = false,
            failure = failure ?: if (text.isBlank()) AiFailure.Unavailable else null,
        )
    }

    private suspend fun commit(req: AiExplainRequest, text: String, correction: AiCorrection?) {
        val message = AiMessage(
            id = "",
            role = AiRole.Assistant,
            text = text.trim(),
            atMs = 0,
            correction = correction,
        )
        conversation += message
        state = state.copy(messages = conversation.toList(), streamingText = "")
        appendSafe(explainThreadId(req.stepId), message)
    }

    /** 本机线程写失败不影响这一轮对话，下次打开会重新请求。 */
    private suspend fun appendSafe(threadId: String, message: AiMessage) {
        try {
            ai.append(threadId, message)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Unit
        }
    }
}
