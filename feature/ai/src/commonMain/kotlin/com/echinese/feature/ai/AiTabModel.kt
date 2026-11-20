package com.echinese.feature.ai

import com.echinese.core.data.api.AiService
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 线程 id 约定（与 AiService 一致）：自由问答。 */
internal const val FREE_THREAD = "free"

/** 情景对话线程 id：`scenario/<scenarioId>`。 */
internal fun scenarioThread(scenarioId: String): String = "scenario/$scenarioId"

/**
 * 一条「最近对话」。[scenarioTitle] 是内容（跟随界面语言），自由问答没有标题，显示 [AiStrings] 的 ai.recent.free。
 * AI 服务没有「列出线程」的接口，最近对话由 AI 老师 Tab 订阅已知线程（free + 每个情景）拼出来。
 */
internal data class RecentChat(
    val threadId: String,
    val scenarioId: String?,
    val scenarioTitle: LocalizedText?,
    val preview: String,
    val messageCount: Int,
)

/** AI 老师 Tab 的不可变界面状态。 */
internal data class AiTabUiState(
    val online: Boolean = true,
    val quota: AiQuota = AiQuota(),
    val scenarios: List<AiScenario> = emptyList(),
    val recent: List<RecentChat> = emptyList(),
) {
    /** 离线或次数用完时快捷问题不可点、大输入框不可进入对话页。 */
    val canAsk: Boolean get() = online && !quota.exhausted
}

/**
 * AI 老师 Tab 的状态机：网络 / AI 次数、情景对话、最近对话。
 *
 * - 快捷问题不直接持有对话页：先把用户消息写进自由问答线程，再让页面跳转；
 *   对话页读到「最后一条是用户消息」时自动流式回复（见 AiChatModel），这样不需要全局单例传参。
 * - 最近对话订阅 free 与每个情景线程的 [AiService.thread]（线程记录在本机），
 *   只显示有消息的线程，按最后一条的时间倒序。
 */
internal class AiTabModel(
    private val ai: AiService,
    online: StateFlow<Boolean>,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(AiTabUiState(online = online.value, quota = ai.quota.value))
    val state: StateFlow<AiTabUiState> = _state

    private val threadMessages = mutableMapOf<String, List<AiMessage>>()
    private val jobs = mutableMapOf<String, Job>()

    init {
        scope.launch { online.collect { value -> _state.update { it.copy(online = value) } } }
        scope.launch { ai.quota.collect { value -> _state.update { it.copy(quota = value) } } }
        subscribe(listOf(FREE_THREAD))
    }

    /** 情景对话加载完成后调用；只新增 / 取消对应的线程订阅，不重建已有订阅。 */
    fun setScenarios(scenarios: List<AiScenario>) {
        if (scenarios == _state.value.scenarios) return
        _state.update { it.copy(scenarios = scenarios) }
        subscribe(listOf(FREE_THREAD) + scenarios.map { scenarioThread(it.id) })
        rebuildRecent()
    }

    /**
     * 快捷问题：把用户消息追加到自由问答线程，返回是否写入成功。
     * 离线 / 次数用完 / 追加失败时返回 false（不跳转、不显示假消息）。
     */
    suspend fun ask(text: String): Boolean {
        val question = text.trim()
        if (question.isEmpty() || !_state.value.canAsk) return false
        return try {
            ai.append(FREE_THREAD, AiMessage(id = "", role = AiRole.User, text = question, atMs = 0))
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private fun subscribe(threadIds: List<String>) {
        val wanted = threadIds.distinct()
        (jobs.keys - wanted.toSet()).forEach { id ->
            jobs.remove(id)?.cancel()
            threadMessages.remove(id)
        }
        wanted.forEach { id ->
            if (jobs[id] == null) {
                jobs[id] = scope.launch {
                    ai.thread(id).collect { messages ->
                        threadMessages[id] = messages
                        rebuildRecent()
                    }
                }
            }
        }
    }

    private fun rebuildRecent() {
        val scenarios = _state.value.scenarios.associateBy { scenarioThread(it.id) }
        val recent = threadMessages.entries
            .filter { it.value.isNotEmpty() }
            .sortedByDescending { it.value.lastOrNull()?.atMs ?: 0L }
            .take(RECENT_LIMIT)
            .map { (threadId, messages) ->
                val scenario = scenarios[threadId]
                RecentChat(
                    threadId = threadId,
                    scenarioId = scenario?.id,
                    scenarioTitle = scenario?.title,
                    preview = messages.last().text,
                    messageCount = messages.size,
                )
            }
        _state.update { it.copy(recent = recent) }
    }

    private companion object {
        const val RECENT_LIMIT = 5
    }
}
