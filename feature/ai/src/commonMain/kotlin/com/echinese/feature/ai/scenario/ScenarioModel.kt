package com.echinese.feature.ai.scenario

import com.echinese.core.data.api.AiService
import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 情景对话的线程 id（与 AiService 的约定一致）：`scenario/<scenarioId>`。 */
internal fun scenarioThreadId(scenarioId: String): String = "scenario/$scenarioId"

/**
 * 情景对话状态机：订阅本机线程 → 第一次进入时把 [AiScenario.opening] 写成老师的第一条消息；
 * 发送 = append 用户消息 → 收集 reply 的流式块 → Done 后把老师消息（含纠正、[goal:N] 标记）append 回线程。
 * 目标勾选、完成判定、完成卡数字全部从线程消息推导（见 [ScenarioUiState]）。
 *
 * 「再来一次」= clearThread 后重新写入开场白，再从头开始。
 * 与 AI 老师对话页共用线程存储和 [AiService]，不持有全局状态。
 */
internal class ScenarioModel(
    private val scenario: AiScenario,
    private val ai: AiService,
    online: StateFlow<Boolean>,
    private val scope: CoroutineScope,
    private val lang: LangCode,
    private val courseId: String?,
) {
    val threadId: String = scenarioThreadId(scenario.id)

    private val _state = MutableStateFlow(
        ScenarioUiState(
            scenario = scenario,
            online = online.value,
            quota = ai.quota.value,
        ),
    )
    val state: StateFlow<ScenarioUiState> = _state

    /** 已经发起过回复的用户消息 id：线程重新发射时不会重复请求。 */
    private val replied = mutableSetOf<String>()
    private var seq = 0
    private var openingRequested = false
    private var replyJob: Job? = null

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
                seedOpening(messages)
                replyToPending(messages)
            }
        }
    }

    /**
     * 发送一句。返回是否被接受：空消息、离线、次数用完、正在回复、已完成时返回 false，界面据此保留 / 清空输入框。
     */
    fun send(raw: String): Boolean {
        val text = raw.trim()
        if (text.isEmpty() || !_state.value.canSend) return false
        val user = AiMessage(id = nextId(), role = AiRole.User, text = text, atMs = 0)
        replied += user.id
        _state.update { it.copy(sending = true, streamingText = "", pendingCorrection = null, failure = null) }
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

    /** 再来一次：清空线程、回到开场白。离线也能清空本机记录。 */
    fun restart() {
        replyJob?.cancel()
        replyJob = null
        _state.value = ScenarioUiState(
            scenario = scenario,
            online = _state.value.online,
            quota = ai.quota.value,
        )
        scope.launch {
            try {
                ai.clearThread(threadId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(failure = AiFailure.Unavailable) }
                return@launch
            }
            replied.clear()
            openingRequested = false
            // 清空后线程的 empty 发射可能已经跑过（当时 openingRequested 还是 true），这里补一次开场白。
            seedOpening(emptyList())
        }
    }

    /** 线程为空时写入开场白；开场白是内容，来自 [AiScenario.opening]，不消耗 AI 次数。 */
    private fun seedOpening(messages: List<AiMessage>) {
        if (messages.isNotEmpty() || openingRequested) return
        openingRequested = true
        scope.launch {
            try {
                ai.append(
                    threadId,
                    AiMessage(
                        id = "opening-${scenario.id}",
                        role = AiRole.Assistant,
                        text = scenario.opening,
                        atMs = 0,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                openingRequested = false
            }
        }
    }

    /** 线程里最后一条是用户消息且还没回复过：自动回复（上次退出时中断的回合）。 */
    private fun replyToPending(messages: List<AiMessage>) {
        if (_state.value.sending || _state.value.complete) return
        val last = messages.lastOrNull() ?: return
        if (last.role != AiRole.User || last.id.isBlank()) return
        if (_state.value.blocked) return
        if (!replied.add(last.id)) return
        startReply(messages)
    }

    private fun startReply(history: List<AiMessage>) {
        _state.update { it.copy(sending = true, streamingText = "", pendingCorrection = null, failure = null) }
        replyJob = scope.launch {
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

    /** 当前消息 + 本条用户消息，按时间顺序（线程历史在前，本条在最后）。 */
    private fun historyWith(user: AiMessage): List<AiMessage> =
        _state.value.messages.filterNot { it.id == user.id } + user

    private fun context(): AiContext = AiContext(
        lang = lang,
        hskLevel = scenario.hskLevel,
        courseId = courseId?.takeIf { it.isNotBlank() },
        scenarioId = scenario.id,
    )

    private fun nextId(): String = "scenario-${_state.value.messages.size}-${seq++}"
}
