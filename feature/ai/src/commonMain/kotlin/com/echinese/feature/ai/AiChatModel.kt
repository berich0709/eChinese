package com.echinese.feature.ai

import com.echinese.core.data.api.AiService
import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 对话页的不可变界面状态。 */
internal data class AiChatUiState(
    val threadId: String = FREE_THREAD,
    val scenarioId: String? = null,
    val messages: List<AiMessage> = emptyList(),
    /** 正在流式到达的老师回复（Done 后清空并入库为 [messages] 的最后一条）。 */
    val streamingText: String = "",
    /** 流式期间收到的纠正；入库时附在老师消息上。 */
    val pendingCorrection: AiCorrection? = null,
    val sending: Boolean = false,
    val online: Boolean = true,
    val quota: AiQuota = AiQuota(),
    /** 最近一次失败（离线 / 次数 / 服务不可用），用于顶部提示条。 */
    val failure: AiFailure? = null,
) {
    /** 离线或次数用完：输入框禁用、不可发送。 */
    val blocked: Boolean get() = !online || quota.exhausted

    /** 可以发新消息（流式回复过程中不允许重复发送）。 */
    val canSend: Boolean get() = !blocked && !sending
}

/**
 * 对话页状态机：订阅本机线程 → 显示历史；发送 = append 用户消息 → 收集 reply 的流式块 →
 * Done 后把老师消息（含纠正）append 回线程。界面只读 [state]，事件只调 [send]。
 *
 * 打开页面时如果线程最后一条是用户消息（例如在 AI 老师 Tab 点了快捷问题、刚把问题写进线程），
 * 会自动开始流式回复；同一线程的每条用户消息只自动回复一次，失败后不会无限重试。
 *
 * @param lang 讲解语言（设置里的 explainLang），决定 Mock 回复用哪种语言
 * @param courseId 当前课程，作为 [AiContext.courseId] 下发（情景对话另有 scenarioId）
 */
internal class AiChatModel(
    private val ai: AiService,
    online: StateFlow<Boolean>,
    private val scope: CoroutineScope,
    private val threadId: String,
    private val scenarioId: String?,
    private val lang: LangCode,
    private val courseId: String?,
) {
    private val _state = MutableStateFlow(
        AiChatUiState(
            threadId = threadId,
            scenarioId = scenarioId,
            online = online.value,
            quota = ai.quota.value,
        ),
    )
    val state: StateFlow<AiChatUiState> = _state

    /** 已经发起过回复的用户消息 id：避免线程重新发射时重复请求。 */
    private val replied = mutableSetOf<String>()
    private var seq = 0

    init {
        scope.launch {
            online.collect { value ->
                _state.update { it.copy(online = value) }
                if (value) replyToPending(_state.value.messages)
            }
        }
        scope.launch { ai.quota.collect { value -> _state.update { it.copy(quota = value) } } }
        scope.launch {
            ai.thread(threadId).collect { messages ->
                _state.update { it.copy(messages = messages) }
                replyToPending(messages)
            }
        }
    }

    /**
     * 发送一条消息。返回是否被接受：空消息、离线、次数用完、正在回复时返回 false，界面据此清空输入框。
     */
    fun send(text: String): Boolean {
        val message = text.trim()
        if (message.isEmpty() || !_state.value.canSend) return false
        val user = AiMessage(id = nextId(), role = AiRole.User, text = message, atMs = 0)
        replied += user.id
        _state.update {
            it.copy(sending = true, streamingText = "", pendingCorrection = null, failure = null)
        }
        scope.launch {
            val appended = try {
                ai.append(threadId, user)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (!appended) {
                _state.update { it.copy(sending = false, failure = AiFailure.Unavailable) }
                return@launch
            }
            startReply(historyWith(user))
        }
        return true
    }

    /** 线程里最后一条是用户消息且还没回复过：自动回复（Tab 快捷问题、上次中断的对话）。 */
    private fun replyToPending(messages: List<AiMessage>) {
        if (_state.value.sending) return
        val last = messages.lastOrNull() ?: return
        if (last.role != AiRole.User || last.id.isBlank()) return
        if (_state.value.blocked) return
        if (!replied.add(last.id)) return
        startReply(messages)
    }

    private fun startReply(history: List<AiMessage>) {
        _state.update {
            it.copy(sending = true, streamingText = "", pendingCorrection = null, failure = null)
        }
        scope.launch {
            val text = StringBuilder()
            var correction: AiCorrection? = null
            var done = false
            try {
                ai.reply(history, context()).collect { chunk ->
                    when (chunk) {
                        is AiChunk.Delta -> {
                            text.append(chunk.text)
                            _state.update { it.copy(streamingText = text.toString()) }
                        }

                        is AiChunk.Correction -> {
                            correction = chunk.correction
                            _state.update { it.copy(pendingCorrection = chunk.correction) }
                        }

                        AiChunk.Done -> done = true

                        is AiChunk.Failed -> _state.update {
                            it.copy(
                                failure = chunk.reason,
                                sending = false,
                                streamingText = "",
                                pendingCorrection = null,
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        failure = AiFailure.Unavailable,
                        sending = false,
                        streamingText = "",
                        pendingCorrection = null,
                    )
                }
                return@launch
            }
            if (!done) {
                // Failed 已经清过状态；流在没发 Done 的情况下结束也回到可发送状态。
                _state.update { it.copy(sending = false) }
                return@launch
            }
            val reply = AiMessage(
                id = nextId(),
                role = AiRole.Assistant,
                text = text.toString(),
                atMs = 0,
                correction = correction,
            )
            try {
                ai.append(threadId, reply)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(failure = AiFailure.Unavailable) }
            }
            _state.update { it.copy(sending = false, streamingText = "", pendingCorrection = null) }
        }
    }

    /** 当前消息 + 本条用户消息，按时间顺序（线程里的历史在前，本条在最后）。 */
    private fun historyWith(user: AiMessage): List<AiMessage> =
        _state.value.messages.filterNot { it.id == user.id } + user

    private fun context(): AiContext = AiContext(
        lang = lang,
        courseId = courseId,
        scenarioId = scenarioId?.takeIf { it.isNotBlank() },
    )

    /** 本机会话内的消息 id：带上当前条数，重新进入同一线程时不会和已有 id 撞车。 */
    private fun nextId(): String = "ai-${_state.value.messages.size}-${seq++}"
}
